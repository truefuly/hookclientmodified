'use strict';
// HookVisuals Phone relay (runs inside the HookVisuals key gateway).
//
// Privacy / security model
//  - Messages, photos and calls are end-to-end encrypted on the clients (X25519 key agreement, HKDF-SHA256,
//    AES-256-GCM). This server only ever sees ciphertext, public keys and who is friends with whom.
//  - Accounts are proven with the official Minecraft session server ("hasJoined", the same check every
//    Minecraft server does): the client's access token only ever goes to Mojang, never to this server.
//  - Messages can only be sent between accepted friends. Undelivered mail is kept at most 30 days and is
//    deleted as soon as the recipient confirms it.
//  - Session tokens are random 256-bit values; only their SHA-256 is kept in memory.
//  - Everything stored on disk is AES-256-GCM encrypted with a key derived from the gateway secret.
//  - Calls are relayed frame by frame between the two sockets of an accepted call; frames are opaque.
const fs = require('node:fs'), path = require('node:path'), crypto = require('node:crypto'), https = require('node:https');

const UUID_RE = /^[0-9a-f]{32}$/, NAME_RE = /^[A-Za-z0-9_]{1,16}$/, PUB_RE = /^[A-Za-z0-9+/]{42}[AEIMQUYcgkosw048]=$/;
const CT_RE = /^[A-Za-z0-9+/]+={0,2}$/, CALL_RE = /^[0-9a-f]{32}$/;
const MAIL_KEEP = 30 * 86400e3, MAIL_MAX = 400, CT_MAX = 700000, FRIENDS_MAX = 300, ONLINE_MS = 75e3, HELD_MS = 7e3;
const SESSION_MS = 7 * 86400e3;
const now = () => Date.now();
const sha = v => crypto.createHash('sha256').update(v).digest('hex');
const uid = v => typeof v === 'string' ? v.toLowerCase().replace(/-/g, '') : '';

function hasJoined(name, serverId) {
  return new Promise(resolve => {
    const url = 'https://sessionserver.mojang.com/session/minecraft/hasJoined?username=' + encodeURIComponent(name) + '&serverId=' + encodeURIComponent(serverId);
    const req = https.get(url, { timeout: 8000 }, res => {
      let body = '';
      res.setEncoding('utf8');
      res.on('data', c => { if (body.length < 20000) body += c; });
      res.on('end', () => {
        if (res.statusCode !== 200) return resolve(null);
        try { const j = JSON.parse(body); resolve(UUID_RE.test(j.id) && NAME_RE.test(j.name) ? { uuid: j.id, name: j.name } : null); } catch { resolve(null); }
      });
    });
    req.on('timeout', () => req.destroy());
    req.on('error', () => resolve(null));
  });
}

class PhoneStore {
  constructor(file, master) {
    this.file = file;
    this.key = Buffer.from(crypto.hkdfSync('sha256', master, Buffer.alloc(0), 'hookvisuals phone store v1', 32));
    this.data = { users: {}, friends: {}, requests: {}, mail: {} };
    try {
      if (fs.existsSync(file)) {
        const raw = fs.readFileSync(file);
        if (raw.subarray(0, 4).toString() !== 'HPH1') throw Error('format');
        const d = crypto.createDecipheriv('aes-256-gcm', this.key, raw.subarray(4, 16));
        d.setAAD(Buffer.from('HPH1')); d.setAuthTag(raw.subarray(16, 32));
        this.data = JSON.parse(Buffer.concat([d.update(raw.subarray(32)), d.final()]).toString('utf8'));
      }
    } catch (e) { console.error('Phone store could not be read:', e.message); }
    for (const k of ['users', 'friends', 'requests', 'mail']) this.data[k] ||= {};
  }
  save() { clearTimeout(this.timer); this.timer = setTimeout(() => this.flush(), 1500); this.timer.unref?.(); }
  flush() {
    clearTimeout(this.timer); this.timer = null;
    const iv = crypto.randomBytes(12), c = crypto.createCipheriv('aes-256-gcm', this.key, iv);
    c.setAAD(Buffer.from('HPH1'));
    const body = Buffer.concat([c.update(JSON.stringify(this.data), 'utf8'), c.final()]);
    const tmp = this.file + '.tmp';
    fs.writeFileSync(tmp, Buffer.concat([Buffer.from('HPH1'), iv, c.getAuthTag(), body]), { mode: 0o600 });
    fs.renameSync(tmp, this.file);
  }
}

module.exports = function hookPhone(app, opt) {
  const { throttled, ipOf } = opt;
  const store = new PhoneStore(opt.file, opt.master), D = store.data;
  const sessions = new Map(), challenges = new Map(), seen = new Map(), held = new Map(), sockets = new Map(), calls = new Map();
  const byName = new Map();
  for (const [u, x] of Object.entries(D.users)) byName.set(x.name.toLowerCase(), u);

  const sweep = setInterval(() => {
    const t = now();
    for (const [k, s] of sessions) if (s.exp < t) sessions.delete(k);
    for (const [k, c] of challenges) if (c.exp < t) challenges.delete(k);
    for (const [k, at] of held) if (t - at > HELD_MS) held.delete(k);
    let changed = false;
    for (const [u, box] of Object.entries(D.mail)) {
      const keep = box.filter(m => t - m.at < MAIL_KEEP);
      if (keep.length !== box.length) { changed = true; if (keep.length) D.mail[u] = keep; else delete D.mail[u]; }
    }
    if (changed) store.save();
  }, 60e3); sweep.unref?.();

  const friendsOf = u => D.friends[u] || (D.friends[u] = []);
  const areFriends = (a, b) => (D.friends[a] || []).includes(b);
  const online = u => sockets.has(u) || (seen.get(u) || 0) > now() - ONLINE_MS;
  const push = (u, msg) => { const ws = sockets.get(u); if (ws && ws.readyState === 1) try { ws.send(JSON.stringify(msg)); } catch {} };
  const card = u => { const x = D.users[u] || {}; return { uuid: u, name: x.name || '?', pub: x.pub || '', keyAt: x.keyAt || 0 }; };

  const auth = (req, res, next) => {
    const h = String(req.headers.authorization || '');
    const s = h.startsWith('Bearer ') ? sessions.get(sha(h.slice(7))) : null;
    if (!s || s.exp < now()) return res.status(401).json({ ok: false, error: 'login' });
    req.phone = s.uuid; seen.set(s.uuid, now()); next();
  };

  app.post('/v1/ph/challenge', (req, res) => {
    if (throttled('phch:' + ipOf(req), 4)) return res.status(429).json({ ok: false, error: 'slow down' });
    const name = String(req.body?.name || '');
    if (!NAME_RE.test(name)) return res.status(400).json({ ok: false, error: 'bad name' });
    if (challenges.size > 50000) return res.status(503).json({ ok: false, error: 'busy' });
    const serverId = crypto.randomBytes(16).toString('hex');
    challenges.set(serverId, { name, exp: now() + 60e3 });
    res.json({ ok: true, serverId });
  });

  app.post('/v1/ph/auth', async (req, res) => {
    if (throttled('phau:' + ipOf(req), 4)) return res.status(429).json({ ok: false, error: 'slow down' });
    const { name, serverId, pub } = req.body || {};
    if (typeof pub !== 'string' || !PUB_RE.test(pub)) return res.status(400).json({ ok: false, error: 'bad key' });
    let who = null;
    if (opt.testAuth && req.body?.test === true && NAME_RE.test(String(name))) {
      who = { uuid: sha('test:' + name).slice(0, 32), name: String(name) };
    } else {
      const c = challenges.get(String(serverId || ''));
      if (!c || c.name !== name) return res.status(400).json({ ok: false, error: 'challenge' });
      challenges.delete(serverId);
      who = await hasJoined(name, serverId);
      if (!who) return res.status(403).json({ ok: false, error: 'Minecraft did not confirm this account.' });
    }
    const old = D.users[who.uuid];
    if (old && old.name.toLowerCase() !== who.name.toLowerCase()) byName.delete(old.name.toLowerCase());
    const prev = byName.get(who.name.toLowerCase());
    if (prev && prev !== who.uuid) { const p = D.users[prev]; if (p) p.name = '~' + p.name; byName.delete(who.name.toLowerCase()); }
    const keyChanged = !old || old.pub !== pub;
    D.users[who.uuid] = { name: who.name, pub, keyAt: keyChanged ? now() : old.keyAt, open: old ? old.open !== false : true };
    byName.set(who.name.toLowerCase(), who.uuid);
    store.save();
    const token = crypto.randomBytes(32).toString('base64url');
    sessions.set(sha(token), { uuid: who.uuid, exp: now() + SESSION_MS });
    if (keyChanged) for (const f of friendsOf(who.uuid)) push(f, { t: 'friends' });
    res.json({ ok: true, token, uuid: who.uuid, name: who.name });
  });

  app.post('/v1/ph/sync', auth, (req, res) => {
    const me = req.phone, b = req.body || {};
    if (b.held === true) held.set(me, now()); else if (b.held === false) held.delete(me);
    if (typeof b.open === 'boolean' && D.users[me] && D.users[me].open !== b.open) { D.users[me].open = b.open; store.save(); }
    if (Array.isArray(b.ack) && D.mail[me]) {
      const ack = new Set(b.ack.slice(0, 500).map(String));
      const keep = D.mail[me].filter(m => !ack.has(m.id));
      if (keep.length !== D.mail[me].length) { if (keep.length) D.mail[me] = keep; else delete D.mail[me]; store.save(); }
    }
    const t = now();
    const friends = friendsOf(me).filter(u => D.users[u]).map(u => ({ ...card(u), online: online(u), held: (held.get(u) || 0) > t - HELD_MS }));
    const incoming = Object.entries(D.requests[me] || {}).filter(([u]) => D.users[u]).map(([u, at]) => ({ ...card(u), at }));
    const outgoing = [];
    for (const [to, from] of Object.entries(D.requests)) if (from[me] && D.users[to]) outgoing.push({ uuid: to, name: D.users[to].name, at: from[me] });
    res.json({ ok: true, me: card(me), open: D.users[me]?.open !== false, friends, incoming, outgoing, mail: (D.mail[me] || []).slice(0, 60), now: t });
  });

  app.post('/v1/ph/request', auth, (req, res) => {
    const me = req.phone;
    if (throttled('phrq:' + me, 6)) return res.status(429).json({ ok: false, error: 'Slow down a little.' });
    const raw = String(req.body?.name || '').trim();
    const to = UUID_RE.test(uid(raw)) ? uid(raw) : byName.get(raw.toLowerCase());
    if (!to || !D.users[to]) return res.status(404).json({ ok: false, error: 'Nobody with that name has a Hook Phone yet.' });
    if (to === me) return res.status(400).json({ ok: false, error: 'That is you.' });
    if (areFriends(me, to)) return res.json({ ok: true, state: 'friends' });
    if (D.requests[me]?.[to]) return accept(me, to, res);
    if (D.users[to].open === false) return res.status(403).json({ ok: false, error: 'That player does not accept friend requests.' });
    const box = D.requests[to] ||= {};
    if (Object.keys(box).length >= 200) return res.status(429).json({ ok: false, error: 'That player has too many open requests.' });
    box[me] = now(); store.save();
    push(to, { t: 'friends' });
    res.json({ ok: true, state: 'sent', uuid: to, name: D.users[to].name });
  });

  function accept(me, from, res) {
    if (friendsOf(me).length >= FRIENDS_MAX || friendsOf(from).length >= FRIENDS_MAX) return res.status(400).json({ ok: false, error: 'Friend list is full.' });
    delete D.requests[me]?.[from]; delete D.requests[from]?.[me];
    if (!areFriends(me, from)) friendsOf(me).push(from);
    if (!areFriends(from, me)) friendsOf(from).push(me);
    store.save(); push(from, { t: 'friends' }); push(me, { t: 'friends' });
    return res.json({ ok: true, state: 'friends' });
  }

  app.post('/v1/ph/respond', auth, (req, res) => {
    const me = req.phone, from = uid(req.body?.uuid);
    if (!UUID_RE.test(from) || !D.requests[me]?.[from]) return res.status(404).json({ ok: false, error: 'No such request.' });
    if (req.body?.accept === true) return accept(me, from, res);
    delete D.requests[me][from]; store.save();
    res.json({ ok: true, state: 'declined' });
  });

  app.post('/v1/ph/remove', auth, (req, res) => {
    const me = req.phone, other = uid(req.body?.uuid);
    if (!UUID_RE.test(other)) return res.status(400).json({ ok: false });
    D.friends[me] = friendsOf(me).filter(u => u !== other);
    D.friends[other] = friendsOf(other).filter(u => u !== me);
    delete D.requests[me]?.[other]; delete D.requests[other]?.[me];
    store.save(); push(other, { t: 'friends' });
    res.json({ ok: true });
  });

  app.post('/v1/ph/send', auth, (req, res) => {
    const me = req.phone, to = uid(req.body?.to), ct = req.body?.ct;
    if (throttled('phsd:' + me, 25)) return res.status(429).json({ ok: false, error: 'Slow down a little.' });
    if (!UUID_RE.test(to) || !areFriends(me, to)) return res.status(403).json({ ok: false, error: 'You can only message friends.' });
    if (typeof ct !== 'string' || ct.length > CT_MAX || ct.length < 40 || !CT_RE.test(ct)) return res.status(400).json({ ok: false, error: 'Message too big.' });
    const box = D.mail[to] ||= [];
    if (box.length >= MAIL_MAX) box.shift();
    const id = crypto.randomBytes(9).toString('hex'), at = now();
    box.push({ id, from: me, at, ct }); store.save();
    push(to, { t: 'mail' });
    res.json({ ok: true, id, at });
  });

  // Which of these players hold their phone right now (to draw it in their hand). Public, like the HK badge.
  app.post('/v1/ph/held', (req, res) => {
    if (throttled('phhd:' + ipOf(req), 12)) return res.status(429).json({ ok: false });
    const list = Array.isArray(req.body?.uuids) ? req.body.uuids.slice(0, 300) : [];
    const t = now(), out = [];
    for (const v of list) { const u = uid(v); if ((held.get(u) || 0) > t - HELD_MS) out.push(u); }
    res.json({ ok: true, held: out });
  });

  // ---- live socket: instant notifications + call relay -------------------------------------
  function attach(server) {
    const { WebSocketServer } = require('ws');
    const wss = new WebSocketServer({ noServer: true, maxPayload: 70000, perMessageDeflate: false });
    server.on('upgrade', (req, socket, head) => {
      if (!String(req.url || '').startsWith('/v1/ph/ws')) return;
      if (throttled('phws:' + (socket.remoteAddress || ''), 6)) { socket.destroy(); return; }
      wss.handleUpgrade(req, socket, head, ws => wss.emit('connection', ws));
    });
    wss.on('connection', ws => {
      let me = null, budget = 0, budgetAt = now();
      const hello = setTimeout(() => ws.close(4001, 'login'), 6000);
      const alive = setInterval(() => { if (ws.readyState === 1) ws.ping(); }, 25e3);
      const end = (callId, why) => {
        const c = calls.get(callId); if (!c) return;
        calls.delete(callId);
        const other = c.a === me ? c.b : c.a;
        push(other, { t: 'end', callId, why: why || 'ended' });
      };
      ws.on('message', (data, binary) => {
        if (binary) {
          if (!me || !ws.call) return;
          const t = now(); if (t - budgetAt > 1000) { budget = 0; budgetAt = t; }
          budget += data.length; if (budget > 260000) return; // ~2 Mbit/s cap per socket
          const c = calls.get(ws.call); if (!c || !c.live) return;
          const peer = sockets.get(c.a === me ? c.b : c.a);
          if (peer && peer.readyState === 1 && peer.call === ws.call && peer.bufferedAmount < 400000) peer.send(data, { binary: true });
          return;
        }
        let m; try { m = JSON.parse(String(data)); } catch { return; }
        if (!m || typeof m.t !== 'string') return;
        if (!me) {
          if (m.t !== 'hello') return ws.close(4001, 'login');
          const s = sessions.get(sha(String(m.token || '')));
          if (!s || s.exp < now()) return ws.close(4001, 'login');
          me = s.uuid; clearTimeout(hello);
          const old = sockets.get(me); if (old && old !== ws) try { old.close(4002, 'replaced'); } catch {}
          sockets.set(me, ws); seen.set(me, now());
          ws.send(JSON.stringify({ t: 'ready' }));
          return;
        }
        if (throttled('phwm:' + me, 40)) return;
        const callId = String(m.callId || '');
        if (m.t === 'ring') {
          const to = uid(m.to);
          if (!CALL_RE.test(callId) || !UUID_RE.test(to) || !areFriends(me, to) || calls.has(callId)) return;
          const salt = String(m.salt || ''); if (!/^[A-Za-z0-9+/=]{24}$/.test(salt)) return;
          const peer = sockets.get(to);
          if (!peer || peer.readyState !== 1) return ws.send(JSON.stringify({ t: 'end', callId, why: 'unavailable' }));
          if (ws.call) end(ws.call, 'ended');
          calls.set(callId, { a: me, b: to, live: false, at: now() });
          ws.call = callId;
          peer.send(JSON.stringify({ t: 'ring', callId, from: me, video: m.video === true, salt }));
          setTimeout(() => { const c = calls.get(callId); if (c && !c.live) { calls.delete(callId); push(me, { t: 'end', callId, why: 'no answer' }); push(to, { t: 'end', callId, why: 'missed' }); } }, 40e3).unref?.();
        } else if (m.t === 'answer') {
          const c = calls.get(callId); if (!c || c.b !== me || c.live) return;
          if (ws.call && ws.call !== callId) end(ws.call, 'ended');
          c.live = true; ws.call = callId;
          push(c.a, { t: 'answer', callId });
        } else if (m.t === 'decline' || m.t === 'end') {
          const c = calls.get(callId); if (!c || (c.a !== me && c.b !== me)) return;
          end(callId, m.t === 'decline' ? 'declined' : 'ended');
          if (ws.call === callId) ws.call = null;
        } else if (m.t === 'state') {
          const c = calls.get(callId); if (!c || !c.live || (c.a !== me && c.b !== me)) return;
          push(c.a === me ? c.b : c.a, { t: 'state', callId, mic: m.mic === true, video: m.video === true });
        } else if (m.t === 'p2p') {
          // the two phones' own network addresses, sealed with the call key: after this, sound and picture go straight
          // from PC to PC and this server only carries the ring / answer / end
          const c = calls.get(callId); if (!c || !c.live || (c.a !== me && c.b !== me)) return;
          const d = String(m.d || ''); if (!/^[A-Za-z0-9+/=]{1,2000}$/.test(d)) return;
          push(c.a === me ? c.b : c.a, { t: 'p2p', callId, d });
        }
      });
      ws.on('close', () => {
        clearTimeout(hello); clearInterval(alive);
        if (!me) return;
        if (sockets.get(me) === ws) sockets.delete(me);
        if (ws.call) end(ws.call, 'ended');
      });
      ws.on('error', () => {});
    });
    return wss;
  }

  return { attach, flush: () => store.timer && store.flush() };
};
