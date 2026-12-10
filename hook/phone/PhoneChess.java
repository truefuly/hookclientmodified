package hook.phone;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Chess for the Hook Phone: a complete rules engine (castling, en passant, promotion, check, mate, stalemate and
 * the usual draws), games against friends over the end-to-end encrypted phone relay, and a practice computer.
 *
 * Every move message carries the whole move list, so a lost message is repaired by the next one, and every list is
 * replayed and checked for legality before it is accepted.
 */
final class PhoneChess {
    private PhoneChess() {
    }

    static final String BOT = "bot";

    // =================================================================== rules

    /** A position. Squares are 0..63 (a1 = 0, h8 = 63); pieces 1..6 = P N B R Q K, white positive, black negative. */
    static final class Pos {
        final int[] b = new int[64];
        boolean white = true;
        int castle = 15; // 1 white short, 2 white long, 4 black short, 8 black long
        int ep = -1;
        int half;

        static Pos start() {
            Pos p = new Pos();
            int[] back = {4, 2, 3, 5, 6, 3, 2, 4};
            for (int f = 0; f < 8; f++) {
                p.b[f] = back[f];
                p.b[8 + f] = 1;
                p.b[48 + f] = -1;
                p.b[56 + f] = -back[f];
            }
            return p;
        }

        Pos copy() {
            Pos p = new Pos();
            System.arraycopy(this.b, 0, p.b, 0, 64);
            p.white = this.white;
            p.castle = this.castle;
            p.ep = this.ep;
            p.half = this.half;
            return p;
        }

        static int from(int mv) {
            return mv & 63;
        }

        static int to(int mv) {
            return (mv >> 6) & 63;
        }

        static int promo(int mv) {
            return mv >> 12;
        }

        private static int mv(int from, int to, int promo) {
            return from | to << 6 | promo << 12;
        }

        private static final int[][] KNIGHT = {{1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}};
        private static final int[][] KING = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};
        private static final int[][] DIAG = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        private static final int[][] LINE = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

        private static int at(int f, int r) {
            return f < 0 || f > 7 || r < 0 || r > 7 ? -1 : r * 8 + f;
        }

        /** Is {@code sq} attacked by the given side? */
        boolean attacked(int sq, boolean byWhite) {
            int s = byWhite ? 1 : -1, f = sq & 7, r = sq >> 3;
            int pr = r - s; // a pawn of that side attacks from one rank behind (from its point of view)
            for (int df = -1; df <= 1; df += 2) {
                int q = at(f + df, pr);
                if (q >= 0 && this.b[q] == s) return true;
            }
            for (int[] d : KNIGHT) {
                int q = at(f + d[0], r + d[1]);
                if (q >= 0 && this.b[q] == 2 * s) return true;
            }
            for (int[] d : KING) {
                int q = at(f + d[0], r + d[1]);
                if (q >= 0 && this.b[q] == 6 * s) return true;
            }
            for (int[] d : DIAG) {
                for (int k = 1; ; k++) {
                    int q = at(f + d[0] * k, r + d[1] * k);
                    if (q < 0) break;
                    int p = this.b[q];
                    if (p == 0) continue;
                    if (p == 3 * s || p == 5 * s) return true;
                    break;
                }
            }
            for (int[] d : LINE) {
                for (int k = 1; ; k++) {
                    int q = at(f + d[0] * k, r + d[1] * k);
                    if (q < 0) break;
                    int p = this.b[q];
                    if (p == 0) continue;
                    if (p == 4 * s || p == 5 * s) return true;
                    break;
                }
            }
            return false;
        }

        int king(boolean white) {
            int k = white ? 6 : -6;
            for (int i = 0; i < 64; i++) if (this.b[i] == k) return i;
            return -1;
        }

        boolean inCheck(boolean white) {
            int k = king(white);
            return k >= 0 && attacked(k, !white);
        }

        private void pseudo(List<Integer> out) {
            int s = this.white ? 1 : -1;
            for (int sq = 0; sq < 64; sq++) {
                int p = this.b[sq] * s;
                if (p <= 0) continue;
                int f = sq & 7, r = sq >> 3;
                switch (p) {
                    case 1 -> {
                        int last = this.white ? 7 : 0, home = this.white ? 1 : 6;
                        int one = at(f, r + s);
                        if (one >= 0 && this.b[one] == 0) {
                            pawn(out, sq, one, (one >> 3) == last);
                            int two = at(f, r + 2 * s);
                            if (r == home && this.b[two] == 0) out.add(mv(sq, two, 0));
                        }
                        for (int df = -1; df <= 1; df += 2) {
                            int q = at(f + df, r + s);
                            if (q < 0) continue;
                            if (this.b[q] * s < 0) pawn(out, sq, q, (q >> 3) == last);
                            else if (q == this.ep) out.add(mv(sq, q, 0));
                        }
                    }
                    case 2 -> steps(out, sq, f, r, s, KNIGHT);
                    case 3 -> slides(out, sq, f, r, s, DIAG);
                    case 4 -> slides(out, sq, f, r, s, LINE);
                    case 5 -> {
                        slides(out, sq, f, r, s, DIAG);
                        slides(out, sq, f, r, s, LINE);
                    }
                    case 6 -> {
                        steps(out, sq, f, r, s, KING);
                        int base = this.white ? 0 : 56;
                        boolean them = !this.white;
                        if (sq == base + 4 && !attacked(sq, them)) {
                            int shortBit = this.white ? 1 : 4, longBit = this.white ? 2 : 8;
                            if ((this.castle & shortBit) != 0 && this.b[base + 5] == 0 && this.b[base + 6] == 0 && this.b[base + 7] == 4 * s
                                && !attacked(base + 5, them) && !attacked(base + 6, them)) out.add(mv(sq, base + 6, 0));
                            if ((this.castle & longBit) != 0 && this.b[base + 3] == 0 && this.b[base + 2] == 0 && this.b[base + 1] == 0 && this.b[base] == 4 * s
                                && !attacked(base + 3, them) && !attacked(base + 2, them)) out.add(mv(sq, base + 2, 0));
                        }
                    }
                    default -> {
                    }
                }
            }
        }

        private static void pawn(List<Integer> out, int from, int to, boolean promotes) {
            if (!promotes) {
                out.add(mv(from, to, 0));
                return;
            }
            for (int pr = 5; pr >= 2; pr--) out.add(mv(from, to, pr));
        }

        private void steps(List<Integer> out, int sq, int f, int r, int s, int[][] dirs) {
            for (int[] d : dirs) {
                int q = at(f + d[0], r + d[1]);
                if (q >= 0 && this.b[q] * s <= 0) out.add(mv(sq, q, 0));
            }
        }

        private void slides(List<Integer> out, int sq, int f, int r, int s, int[][] dirs) {
            for (int[] d : dirs) {
                for (int k = 1; ; k++) {
                    int q = at(f + d[0] * k, r + d[1] * k);
                    if (q < 0) break;
                    int p = this.b[q] * s;
                    if (p > 0) break;
                    out.add(mv(sq, q, 0));
                    if (p < 0) break;
                }
            }
        }

        List<Integer> legal() {
            List<Integer> ps = new ArrayList<>(48), out = new ArrayList<>(48);
            pseudo(ps);
            for (int m : ps) {
                Pos n = copy();
                n.play(m);
                if (!n.inCheck(this.white)) out.add(m);
            }
            return out;
        }

        void play(int m) {
            int from = from(m), to = to(m), pr = promo(m);
            int p = this.b[from], s = p > 0 ? 1 : -1;
            boolean capture = this.b[to] != 0;
            if (Math.abs(p) == 1 && to == this.ep && this.b[to] == 0) {
                this.b[to - 8 * s] = 0;
                capture = true;
            }
            this.ep = Math.abs(p) == 1 && Math.abs(to - from) == 16 ? (from + to) / 2 : -1;
            if (Math.abs(p) == 6 && Math.abs(to - from) == 2) {
                int base = from - 4;
                if (to > from) {
                    this.b[base + 5] = this.b[base + 7];
                    this.b[base + 7] = 0;
                } else {
                    this.b[base + 3] = this.b[base];
                    this.b[base] = 0;
                }
            }
            this.b[to] = pr != 0 ? pr * s : p;
            this.b[from] = 0;
            for (int sq : new int[]{from, to}) {
                if (sq == 4) this.castle &= ~3;
                if (sq == 60) this.castle &= ~12;
                if (sq == 7) this.castle &= ~1;
                if (sq == 0) this.castle &= ~2;
                if (sq == 63) this.castle &= ~4;
                if (sq == 56) this.castle &= ~8;
            }
            this.half = capture || Math.abs(p) == 1 ? 0 : this.half + 1;
            this.white = !this.white;
        }

        /** Only kings, or a king and one knight or bishop against a bare king. */
        boolean insufficient() {
            int minors = 0;
            for (int p : this.b) {
                int a = Math.abs(p);
                if (a == 1 || a == 4 || a == 5) return false;
                if (a == 2 || a == 3) minors++;
            }
            return minors <= 1;
        }

        static String uci(int m) {
            String s = sq(from(m)) + sq(to(m));
            return promo(m) == 0 ? s : s + "  nbrq".charAt(promo(m));
        }

        static String sq(int i) {
            return "" + (char) ('a' + (i & 7)) + (char) ('1' + (i >> 3));
        }

        /** The legal move for this UCI text, or -1. */
        int find(String u) {
            for (int m : legal()) if (uci(m).equals(u)) return m;
            return -1;
        }

        /** Short algebraic notation (Nf3, exd5, O-O, e8=Q+). Call before the move is played. */
        String san(int m) {
            int from = from(m), to = to(m), p = Math.abs(this.b[from]);
            String out;
            if (p == 6 && Math.abs(to - from) == 2) out = to > from ? "O-O" : "O-O-O";
            else {
                boolean cap = this.b[to] != 0 || (p == 1 && to == this.ep);
                StringBuilder sb = new StringBuilder();
                if (p == 1) {
                    if (cap) sb.append((char) ('a' + (from & 7)));
                } else {
                    sb.append(" PNBRQK".charAt(p));
                    boolean sameFile = false, sameRank = false, other = false;
                    for (int o : legal()) {
                        if (o == m || to(o) != to || from(o) == from || Math.abs(this.b[from(o)]) != p) continue;
                        other = true;
                        if ((from(o) & 7) == (from & 7)) sameFile = true;
                        if ((from(o) >> 3) == (from >> 3)) sameRank = true;
                    }
                    if (other) {
                        if (!sameFile) sb.append((char) ('a' + (from & 7)));
                        else if (!sameRank) sb.append((char) ('1' + (from >> 3)));
                        else sb.append(sq(from));
                    }
                }
                if (cap) sb.append('x');
                sb.append(sq(to));
                if (promo(m) != 0) sb.append('=').append(" PNBRQK".charAt(promo(m)));
                out = sb.toString();
            }
            Pos n = copy();
            n.play(m);
            if (n.inCheck(n.white)) out += n.legal().isEmpty() ? "#" : "+";
            return out;
        }
    }

    /** Replays a move list from the start. null when any move is illegal. */
    static Pos replay(List<String> moves) {
        Pos p = Pos.start();
        for (String u : moves) {
            int m = p.find(u);
            if (m < 0) return null;
            p.play(m);
        }
        return p;
    }

    // =================================================================== games

    /** One game. Saved inside the encrypted phone data. */
    public static final class Game {
        public String id, opp;
        public boolean meWhite;
        public volatile List<String> moves = new ArrayList<>();
        /** 0 my invite is waiting, 1 they invited me, 2 playing, 3 over, 4 declined. */
        public int state;
        /** 1 I won, -1 I lost, 0 draw (when over). */
        public int result;
        public String reason = "";
        public long at;
        public boolean unseen;
        transient Pos pos;
        transient int posSize = -1;
        transient volatile int send; // 0 fine, 1 sending, 2 failed
        transient volatile boolean thinking;

        Pos pos() {
            List<String> ms = this.moves;
            if (this.pos == null || this.posSize != ms.size()) {
                Pos p = replay(ms);
                this.pos = p == null ? Pos.start() : p;
                this.posSize = ms.size();
            }
            return this.pos;
        }

        boolean bot() {
            return BOT.equals(this.opp);
        }

        boolean myTurn() {
            return this.state == 2 && pos().white == this.meWhite;
        }

        boolean needsMe() {
            return this.state == 1 || myTurn();
        }
    }

    static List<Game> games() {
        PhoneData d = PhoneData.get();
        synchronized (d) {
            if (d.chess == null) d.chess = new ArrayList<>();
            return new ArrayList<>(d.chess);
        }
    }

    static Game game(String id) {
        if (id == null) return null;
        for (Game g : games()) if (id.equals(g.id)) return g;
        return null;
    }

    /** Games that wait for me: an invite or my move. Shown as the app's badge. */
    static int waiting() {
        int n = 0;
        for (Game g : games()) if (!g.bot() && (g.needsMe() || g.unseen)) n++;
        return n;
    }

    private static void add(Game g) {
        PhoneData d = PhoneData.get();
        synchronized (d) {
            if (d.chess == null) d.chess = new ArrayList<>();
            d.chess.add(0, g);
            while (d.chess.size() > 60) d.chess.remove(d.chess.size() - 1);
        }
        d.changed();
    }

    static void remove(Game g) {
        PhoneData d = PhoneData.get();
        synchronized (d) {
            if (d.chess != null) d.chess.remove(g);
        }
        d.changed();
    }

    private static final SecureRandom RNG = new SecureRandom();

    private static String newId() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 12; i++) sb.append("0123456789abcdef".charAt(RNG.nextInt(16)));
        return sb.toString();
    }

    private static Game fresh(String opp, boolean meWhite, int state) {
        Game g = new Game();
        g.id = newId();
        g.opp = opp;
        g.meWhite = meWhite;
        g.state = state;
        g.at = System.currentTimeMillis();
        return g;
    }

    /** A practice game against the phone. */
    static Game practice(boolean meWhite) {
        Game g = fresh(BOT, meWhite, 2);
        add(g);
        if (!meWhite) botMove(g);
        return g;
    }

    /** Invites a friend. Colours are drawn at random. */
    static Game invite(String friend) {
        Game g = fresh(friend, RNG.nextBoolean(), 0);
        add(g);
        send(g, "invite", "Let's play chess! Install Chess from the App Store on your Hook Phone to play.");
        PhoneData.Msg m = new PhoneData.Msg();
        m.mine = true;
        m.kind = "chess";
        m.text = "Chess invite";
        m.game = g.id;
        m.at = System.currentTimeMillis();
        m.state = 1;
        PhoneData.get().add(friend, m);
        return g;
    }

    static void accept(Game g) {
        if (g.state != 1) return;
        g.state = 2;
        g.unseen = false;
        g.at = System.currentTimeMillis();
        PhoneData.get().changed();
        send(g, "accept", "Accepted your chess invite.");
    }

    static void decline(Game g) {
        if (g.state != 1) return;
        g.state = 4;
        g.unseen = false;
        PhoneData.get().changed();
        send(g, "decline", "Declined your chess invite.");
    }

    /** Takes back my own invite before it is accepted. */
    static void cancel(Game g) {
        if (g.state == 0) send(g, "decline", "Cancelled the chess invite.");
        remove(g);
    }

    static void resign(Game g) {
        if (g.state != 2) return;
        over(g, -1, "You resigned");
        if (!g.bot()) send(g, "resign", "Resigned the chess game.");
    }

    /** Plays my move. Returns false when it is not legal (or not my turn). */
    static boolean move(Game g, int m) {
        if (!g.myTurn()) return false;
        Pos p = g.pos();
        if (!p.legal().contains(m)) return false;
        List<String> next = new ArrayList<>(g.moves);
        next.add(Pos.uci(m));
        g.moves = next;
        g.at = System.currentTimeMillis();
        g.unseen = false;
        finish(g);
        PhoneData.get().changed();
        if (g.bot()) {
            if (g.state == 2) botMove(g);
        } else {
            send(g, "move", "Played " + Pos.uci(m) + " in our chess game.");
        }
        return true;
    }

    /** Ends the game when the position on the board is decided. */
    private static void finish(Game g) {
        Pos p = g.pos();
        if (g.state != 2) return;
        boolean mineToMove = p.white == g.meWhite;
        if (p.legal().isEmpty()) {
            if (p.inCheck(p.white)) over(g, mineToMove ? -1 : 1, "Checkmate");
            else over(g, 0, "Stalemate");
        } else if (p.insufficient()) over(g, 0, "Not enough pieces to mate");
        else if (p.half >= 100) over(g, 0, "50 moves without a capture");
    }

    private static void over(Game g, int result, String reason) {
        g.state = 3;
        g.result = result;
        g.reason = reason;
        g.at = System.currentTimeMillis();
        PhoneData.get().changed();
    }

    /** Sends the game's state to the opponent. A failed send can be repeated (every message carries everything). */
    static void send(Game g, String action, String fallback) {
        if (g.bot()) return;
        JsonObject p = new JsonObject();
        p.addProperty("k", "chess");
        p.addProperty("a", action);
        p.addProperty("g", g.id);
        p.addProperty("w", g.meWhite); // the sender plays white
        JsonArray ms = new JsonArray();
        for (String u : g.moves) ms.add(u);
        p.add("m", ms);
        p.addProperty("text", fallback);
        g.send = 1;
        PhoneNet.sendRaw(g.opp, p, () -> g.send = 0, () -> g.send = 2);
    }

    /** Resends after a failure. */
    static void resend(Game g) {
        String a = switch (g.state) {
            case 0 -> "invite";
            case 3 -> g.result == -1 && "You resigned".equals(g.reason) ? "resign" : "move";
            case 4 -> "decline";
            default -> g.moves.isEmpty() ? "accept" : "move";
        };
        send(g, a, "Chess game update.");
    }

    /** A chess message from a friend (already decrypted). */
    static void receive(String from, JsonObject p) {
        String a = p.has("a") ? p.get("a").getAsString() : "";
        String id = p.has("g") ? p.get("g").getAsString() : null;
        if (id == null || id.length() > 40) return;
        Game g = game(id);
        if (g != null && !from.equals(g.opp)) return; // someone else's game id
        PhoneData d = PhoneData.get();
        String name = d.name(from);
        switch (a) {
            case "invite" -> {
                if (g != null) return;
                g = new Game();
                g.id = id;
                g.opp = from;
                g.meWhite = !(p.has("w") && p.get("w").getAsBoolean());
                g.state = 1;
                g.at = System.currentTimeMillis();
                g.unseen = true;
                add(g);
                PhoneData.Msg m = new PhoneData.Msg();
                m.kind = "chess";
                m.text = "Wants to play chess with you";
                m.game = id;
                m.at = System.currentTimeMillis();
                m.state = 1;
                d.add(from, m);
                if (!viewing(id)) PhoneNet.alert(from, "Wants to play chess with you", "chess");
            }
            case "accept" -> {
                if (g == null || g.state != 0) return;
                g.state = 2;
                g.at = System.currentTimeMillis();
                g.unseen = !viewing(id);
                d.changed();
                if (!viewing(id)) PhoneNet.alert(from, g.meWhite ? "Accepted your chess invite - your move!" : "Accepted your chess invite", "chess");
            }
            case "decline" -> {
                if (g == null) return;
                if (g.state == 0) {
                    g.state = 4;
                    g.at = System.currentTimeMillis();
                    d.changed();
                    if (!viewing(id)) PhoneNet.alert(from, "Declined your chess invite", "chess");
                } else if (g.state == 1) {
                    remove(g); // they took the invite back
                }
            }
            case "move" -> {
                if (g == null || (g.state != 2 && g.state != 0)) return;
                List<String> theirs = new ArrayList<>();
                if (p.has("m") && p.get("m").isJsonArray()) {
                    for (JsonElement e : p.getAsJsonArray("m")) {
                        if (theirs.size() > 600) return;
                        theirs.add(e.getAsString());
                    }
                }
                if (theirs.size() <= g.moves.size()) return;
                for (int i = 0; i < g.moves.size(); i++) if (!g.moves.get(i).equals(theirs.get(i))) return;
                // only their own moves may be new (white moves at even indexes)
                for (int i = g.moves.size(); i < theirs.size(); i++) if ((i % 2 == 0) == g.meWhite) return;
                if (replay(theirs) == null) return;
                g.moves = theirs;
                g.state = 2;
                g.at = System.currentTimeMillis();
                g.unseen = !viewing(id);
                finish(g);
                d.changed();
                if (!viewing(id)) {
                    String last = theirs.get(theirs.size() - 1);
                    String text = g.state == 3 ? (g.result > 0 ? "You won! " : g.result < 0 ? "You lost. " : "Draw. ") + g.reason : "Played " + last + " - your move";
                    PhoneNet.alert(from, text, "chess");
                }
            }
            case "resign" -> {
                if (g == null || g.state != 2) return;
                over(g, 1, name + " resigned");
                g.unseen = !viewing(id);
                if (!viewing(id)) PhoneNet.alert(from, "Resigned - you won the chess game!", "chess");
            }
            default -> {
            }
        }
    }

    static boolean viewing(String id) {
        return PhoneScreen.viewingChess(id);
    }

    // =================================================================== practice computer

    private static final int[] VALUE = {0, 100, 320, 335, 500, 900, 0};

    private static void botMove(Game g) {
        if (g.thinking) return;
        g.thinking = true;
        Thread t = new Thread(() -> {
            long start = System.currentTimeMillis();
            try {
                Pos p = g.pos().copy();
                int m = best(p, 3);
                long wait = 450 - (System.currentTimeMillis() - start);
                if (wait > 0) Thread.sleep(wait);
                if (m >= 0 && g.state == 2 && !g.myTurn()) {
                    List<String> next = new ArrayList<>(g.moves);
                    next.add(Pos.uci(m));
                    g.moves = next;
                    g.at = System.currentTimeMillis();
                    finish(g);
                    PhoneData.get().changed();
                    PhoneSounds.tap();
                }
            } catch (Throwable ignored) {
            } finally {
                g.thinking = false;
            }
        }, "Hook Chess bot");
        t.setDaemon(true);
        t.start();
    }

    private static final Random NOISE = new Random();

    static int best(Pos p, int depth) {
        List<Integer> ms = order(p, p.legal());
        int bestM = -1, bestV = Integer.MIN_VALUE;
        for (int m : ms) {
            Pos n = p.copy();
            n.play(m);
            int v = -search(n, depth - 1, -1_000_000, 1_000_000) + NOISE.nextInt(12);
            if (v > bestV) {
                bestV = v;
                bestM = m;
            }
        }
        return bestM;
    }

    private static int search(Pos p, int depth, int alpha, int beta) {
        List<Integer> ms = p.legal();
        if (ms.isEmpty()) return p.inCheck(p.white) ? -100_000 - depth : 0;
        if (depth <= 0) return quiet(p, alpha, beta, 4);
        for (int m : order(p, ms)) {
            Pos n = p.copy();
            n.play(m);
            int v = -search(n, depth - 1, -beta, -alpha);
            if (v >= beta) return v;
            if (v > alpha) alpha = v;
        }
        return alpha;
    }

    /** Follows captures so the computer does not stop counting in the middle of a trade. */
    private static int quiet(Pos p, int alpha, int beta, int left) {
        int stand = eval(p);
        if (stand >= beta || left == 0) return stand;
        if (stand > alpha) alpha = stand;
        for (int m : order(p, p.legal())) {
            if (p.b[Pos.to(m)] == 0) continue;
            Pos n = p.copy();
            n.play(m);
            int v = -quiet(n, -beta, -alpha, left - 1);
            if (v >= beta) return v;
            if (v > alpha) alpha = v;
        }
        return alpha;
    }

    private static List<Integer> order(Pos p, List<Integer> ms) {
        ms.sort((x, y) -> Integer.compare(gain(p, y), gain(p, x)));
        return ms;
    }

    private static int gain(Pos p, int m) {
        int victim = Math.abs(p.b[Pos.to(m)]);
        return victim == 0 ? (Pos.promo(m) != 0 ? 800 : 0) : VALUE[victim] * 10 - VALUE[Math.abs(p.b[Pos.from(m)])];
    }

    /** Material plus a little for central, developed pieces, from the side to move. */
    private static int eval(Pos p) {
        int score = 0;
        for (int sq = 0; sq < 64; sq++) {
            int pc = p.b[sq];
            if (pc == 0) continue;
            int a = Math.abs(pc), f = sq & 7, r = sq >> 3;
            int rel = pc > 0 ? r : 7 - r;
            int centre = 6 - (Math.abs(2 * f - 7) + Math.abs(2 * r - 7)) / 2;
            int v = VALUE[a];
            if (a == 1) v += rel * 6 + (f >= 2 && f <= 5 ? rel * 2 : 0);
            else if (a == 2 || a == 3) v += centre * 4 - (rel == 0 ? 10 : 0);
            else if (a == 5) v += centre;
            else if (a == 6) v += rel == 0 ? (f <= 2 || f >= 6 ? 15 : 0) : -rel * 8;
            score += pc > 0 ? v : -v;
        }
        return p.white ? score : -score;
    }

    // =================================================================== drawing

    // 16 x 16 pieces: '#' outline, 'o' body, ' ' clear
    private static final String[][] ART = {
        null,
        { // pawn
            "                ", "                ", "                ", "      ####      ", "     #oooo#     ", "     #oooo#     ",
            "      #oo#      ", "     #oooo#     ", "      #oo#      ", "      #oo#      ", "     #oooo#     ", "    #oooooo#    ",
            "   #oooooooo#   ", "   ##########   ", "                ", "                "},
        { // knight
            "                ", "                ", "       ##       ", "      #oo##     ", "     #ooooo#    ", "    #o#ooooo#   ",
            "   #oooooooo#   ", "  #ooooooooo#   ", "  #oo##ooooo#   ", "   ##  #oooo#   ", "      #ooooo#   ", "     #oooooo#   ",
            "  #oooooooooo#  ", "  ############  ", "                ", "                "},
        { // bishop
            "                ", "                ", "       ##       ", "      #oo#      ", "     #oo#o#     ", "    #oo#ooo#    ",
            "    #oooooo#    ", "     #oooo#     ", "      #oo#      ", "     ######     ", "      #oo#      ", "     #oooo#     ",
            "    #oooooo#    ", "   ##########   ", "                ", "                "},
        { // rook
            "                ", "                ", "   ## #### ##   ", "   #o##oo##o#   ", "   #oooooooo#   ", "   ##########   ",
            "    #oooooo#    ", "    #oooooo#    ", "    #oooooo#    ", "    #oooooo#    ", "    #oooooo#    ", "   ##########   ",
            "  #oooooooooo#  ", "  ############  ", "                ", "                "},
        { // queen
            "                ", " #   # ## #   # ", " #o# #o##o# #o# ", "  #o#oooooo#o#  ", "  #oooooooooo#  ", "   #oooooooo#   ",
            "    #oooooo#    ", "    ########    ", "     #oooo#     ", "     #oooo#     ", "    #oooooo#    ", "   #oooooooo#   ",
            "  #oooooooooo#  ", "  ############  ", "                ", "                "},
        { // king
            "       ##       ", "      #oo#      ", "     #oooo#     ", "      #oo#      ", "   ###oooo###   ", "  #oooooooooo#  ",
            "  #oooooooooo#  ", "   #oooooooo#   ", "    ########    ", "     #oooo#     ", "     #oooo#     ", "    #oooooo#    ",
            "   #oooooooo#   ", "  ############  ", "                ", "                "}
    };

    /** Draws a piece in a box of {@code size} points. */
    static void piece(PhoneGfx g, int pc, float x, float y, float size) {
        if (pc == 0) return;
        // smooth vector pieces at their exact size on screen (the pixel art below is only a fallback)
        if (g.vec("pc" + pc, x, y, size, 0xFFFFFFFF)) return;
        String[] art = ART[Math.abs(pc)];
        boolean white = pc > 0;
        int body = white ? 0xFFF7F1E3 : 0xFF34302E, line = white ? 0xFF3A2F28 : 0xFF0D0B0A;
        int shade = white ? 0xFFD9CCB4 : 0xFF221F1D;
        float u = size / 16f;
        for (int r = 0; r < 16; r++) {
            String row = art[r];
            int c = 0;
            while (c < 16) {
                char ch = row.charAt(c);
                int e = c;
                while (e < 16 && row.charAt(e) == ch) e++;
                if (ch != ' ') {
                    int col = ch == '#' ? line : body;
                    g.rect(x + c * u, y + r * u, (e - c) * u, u, col);
                    // a soft shadow on the right half of each body run gives the pieces some volume
                    if (ch == 'o' && e - c >= 3) {
                        int sc = c + (e - c + 1) / 2 + 1;
                        if (sc < e) g.rect(x + sc * u, y + r * u, (e - sc) * u, u, shade);
                    }
                }
                c = e;
            }
        }
    }

    // =================================================================== the app

    static final class ChessApp extends PhoneApps.App {
        Game open;
        boolean picking;
        int sel = -1;
        private int promoTo = -1, promoFrom = -1;
        private boolean confirmResign;
        private int lastSize = -1;
        private float animT = 1f;
        private int animFrom = -1, animTo = -1;

        static final int LIGHT = 0xFFEEEED2, DARK = 0xFF769656;

        @Override
        boolean back(PhoneScreen s) {
            if (this.promoTo >= 0) {
                this.promoTo = -1;
                return true;
            }
            if (this.confirmResign) {
                this.confirmResign = false;
                return true;
            }
            if (this.open != null) {
                this.open = null;
                this.sel = -1;
                this.sc.off = 0;
                return true;
            }
            if (this.picking) {
                this.picking = false;
                return true;
            }
            return false;
        }

        void show(Game g) {
            this.open = g;
            this.picking = false;
            this.sel = -1;
            this.promoTo = -1;
            this.confirmResign = false;
            this.lastSize = g == null ? -1 : g.moves.size();
            this.animT = 1f;
            if (g != null && g.unseen) {
                g.unseen = false;
                PhoneData.get().changed();
            }
        }

        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, s.bg());
            if (this.open != null) {
                board(s, g, this.open);
                return;
            }
            if (this.picking) {
                pick(s, g);
                return;
            }
            lobby(s, g);
        }

        // ------------------------------------------------------------ game list

        private void lobby(PhoneScreen s, PhoneGfx g) {
            List<Game> all = games();
            List<Game> turn = new ArrayList<>(), wait = new ArrayList<>(), done = new ArrayList<>();
            for (Game x : all) {
                if (x.needsMe() || (x.state == 2 && x.bot())) turn.add(x);
                else if (x.state == 0 || x.state == 2) wait.add(x);
                else done.add(x);
            }
            float content = 130 + (turn.size() + wait.size() + done.size()) * 40 + (turn.isEmpty() ? 0 : 22) + (wait.isEmpty() ? 0 : 22) + (done.isEmpty() ? 0 : 22);
            this.sc.update(s.dt, content, PhoneGfx.H - 20);
            this.sc.top = -1;
            g.clip(0, 18, PhoneGfx.W, PhoneGfx.H - 18);
            float y = PhoneUi.largeTitle(s, g, "Chess", 0) - this.sc.off;
            // hero card with the two ways to play
            float cw = PhoneGfx.W - 20;
            g.round(10, y, cw, 74, 10, s.card());
            g.round(10, y, cw, 74, 10, s.dark() ? 0x14769656 : 0x22769656);
            for (int i = 0; i < 4; i++) {
                g.rect(PhoneGfx.W - 58 + (i % 2) * 18, y + 8 + (i / 2) * 18, 18, 18, ((i + i / 2) & 1) == 0 ? LIGHT : DARK);
            }
            piece(g, 6, PhoneGfx.W - 57, y + 9, 16);
            piece(g, -5, PhoneGfx.W - 39, y + 27, 16);
            g.text("Play chess", 18, y + 9, s.fg(), 0.85f);
            g.text("with your friends", 18, y + 9 + g.th(0.85f) + 2, s.sub(), 0.6f);
            float by = y + 48, bw = (cw - 18) / 2;
            pill(s, g, 16, by, bw, 18, "Play a friend", s.accent(), 0xFFFFFFFF, () -> this.picking = true);
            pill(s, g, 16 + bw + 6, by, bw, 18, "Practice", s.dark() ? 0xFF3A3B43 : 0xFFDADAE0, s.fg(), () -> show(practice(RNG.nextBoolean())));
            y += 86;
            if (all.isEmpty()) {
                g.textC("No games yet", PhoneGfx.W / 2, y + 16, s.sub(), 0.75f);
                g.textC("Invite a friend or practise against the phone", PhoneGfx.W / 2, y + 30, s.sub(), 0.55f);
            }
            y = section(s, g, "Your turn", turn, y);
            y = section(s, g, "Waiting", wait, y);
            section(s, g, "Finished", done, y);
            g.unclip();
            g.rect(0, 0, PhoneGfx.W, 18, s.bg());
        }

        private float section(PhoneScreen s, PhoneGfx g, String title, List<Game> list, float y) {
            if (list.isEmpty()) return y;
            PhoneUi.sectionLabel(s, g, title.toUpperCase(java.util.Locale.ROOT), y + 6);
            y += 22;
            g.round(10, y, PhoneGfx.W - 20, list.size() * 40, 9, s.card());
            for (int i = 0; i < list.size(); i++) {
                row(s, g, list.get(i), y);
                if (i < list.size() - 1) PhoneUi.rowSep(s, g, 44, y + 39.5f);
                y += 40;
            }
            return y;
        }

        private void row(PhoneScreen s, PhoneGfx g, Game x, float y) {
            boolean invite = x.state == 1;
            boolean h = s.hit(10, y, PhoneGfx.W - 20, 40, () -> show(x));
            if (h && !invite) g.rect(10, y, PhoneGfx.W - 20, 40, s.sep());
            String name = x.bot() ? "Computer" : PhoneData.get().name(x.opp);
            if (x.bot()) {
                g.round(16, y + 8, 24, 24, 6, DARK);
                piece(g, x.meWhite ? -6 : 6, 18, y + 10, 20);
            } else g.head(x.opp, name, 16, y + 8, 24);
            if (x.unseen) g.circle(12.5f, y + 20, 2.2f, s.accent());
            float right = invite ? 84 : 60;
            g.text(g.fit(name, PhoneGfx.W - 46 - right, 0.78f), 46, y + 8, s.fg(), 0.78f);
            String sub;
            int subC = s.sub();
            switch (x.state) {
                case 0 -> sub = "Invite sent";
                case 1 -> sub = "Invited you";
                case 2 -> {
                    boolean mine = x.myTurn();
                    sub = x.bot() && !mine ? "Thinking…" : mine ? "Your move" : "Their move";
                    if (mine) subC = 0xFF34C759;
                }
                case 3 -> {
                    sub = x.result > 0 ? "You won" : x.result < 0 ? "You lost" : "Draw";
                    subC = x.result > 0 ? 0xFF34C759 : x.result < 0 ? 0xFFFF453A : s.sub();
                }
                default -> sub = "Declined";
            }
            String detail = x.state >= 2 && x.state <= 3 ? " · " + ((x.moves.size() + 1) / 2) + (x.moves.size() > 1 ? " moves" : " move") : "";
            g.text(g.fit(sub + detail, PhoneGfx.W - 46 - right, 0.58f), 46, y + 21, subC, 0.58f);
            if (invite) {
                pill(s, g, PhoneGfx.W - 82, y + 11, 36, 18, "Play", 0xFF34C759, 0xFFFFFFFF, () -> {
                    accept(x);
                    show(x);
                });
                pill(s, g, PhoneGfx.W - 43, y + 11, 25, 18, "No", s.dark() ? 0xFF3A3B43 : 0xFFDADAE0, s.fg(), () -> decline(x));
            } else {
                g.textR(PhoneUi.ago(x.at), PhoneGfx.W - 18, y + 9, s.sub(), 0.55f);
                PhoneUi.glyph(g, "next", PhoneGfx.W - 24, y + 22, 5, s.sub());
            }
        }

        /** A button whose label keeps one size (PhoneUi.button grows short labels). */
        private static void pill(PhoneScreen s, PhoneGfx g, float x, float y, float w, float h, String label, int color, int tc, Runnable action) {
            PhoneUi.button(s, g, x, y, w, h, "", color, tc, action);
            g.textC(g.fit(label, w - 6, 0.62f), x + w / 2, y + (h - g.th(0.62f)) / 2 + 0.5f, tc, 0.62f);
        }

        private void pick(PhoneScreen s, PhoneGfx g) {
            PhoneUi.navBar(s, g, "Play a friend", "Chess", () -> this.picking = false);
            List<PhoneNet.Friend> fs = PhoneNet.friends;
            this.sc.update(s.dt, 20 + fs.size() * 32, PhoneGfx.H - 40);
            this.sc.top = 40;
            if (fs.isEmpty()) {
                g.textC("No friends yet", PhoneGfx.W / 2, 80, s.sub(), 0.8f);
                g.textC("Add friends in Contacts to play them", PhoneGfx.W / 2, 94, s.sub(), 0.58f);
                PhoneUi.button(s, g, 40, 112, PhoneGfx.W - 80, 20, "Open Contacts", s.accent(), 0xFFFFFFFF, () -> s.launch(PhoneApps.create("contacts"), 90, 120));
                return;
            }
            g.clip(0, 40, PhoneGfx.W, PhoneGfx.H - 40);
            float y = 46 - this.sc.off;
            g.textC("Who do you want to play?", PhoneGfx.W / 2, y, s.sub(), 0.6f);
            y += 14;
            for (PhoneNet.Friend f : fs) {
                boolean h = s.hit(0, y, PhoneGfx.W, 32, () -> show(invite(f.uuid())));
                if (h) g.rect(0, y, PhoneGfx.W, 32, s.sep());
                g.head(f.uuid(), f.name(), 12, y + 6, 20);
                g.text(g.fit(f.name(), PhoneGfx.W - 100, 0.8f), 40, y + 7, s.fg(), 0.8f);
                g.text(f.online() ? "Online" : "Offline", 40, y + 18, f.online() ? 0xFF34C759 : s.sub(), 0.55f);
                g.textR("Invite", PhoneGfx.W - 14, y + 11, s.accent(), 0.7f);
                PhoneUi.rowSep(s, g, 40, y + 31.5f);
                y += 32;
            }
            g.unclip();
        }

        // ------------------------------------------------------------ board

        private static final float BX = 6, BY = 66, SQ = 21;

        private int square(Game x, int col, int row) {
            return x.meWhite ? (7 - row) * 8 + col : row * 8 + (7 - col);
        }

        private float[] where(Game x, int sq) {
            int f = sq & 7, r = sq >> 3;
            int col = x.meWhite ? f : 7 - f, row = x.meWhite ? 7 - r : r;
            return new float[]{BX + col * SQ, BY + row * SQ};
        }

        private void board(PhoneScreen s, PhoneGfx g, Game x) {
            Pos p = x.pos();
            boolean bot = x.bot();
            String name = bot ? "Computer" : PhoneData.get().name(x.opp);
            if (x.moves.size() != this.lastSize) {
                if (this.lastSize >= 0 && x.moves.size() == this.lastSize + 1) {
                    Pos before = replay(x.moves.subList(0, x.moves.size() - 1));
                    int m = before == null ? -1 : before.find(x.moves.get(x.moves.size() - 1));
                    if (m >= 0) {
                        this.animFrom = Pos.from(m);
                        this.animTo = Pos.to(m);
                        this.animT = 0f;
                        if (!x.myTurn() || bot) PhoneSounds.tap();
                    }
                }
                this.lastSize = x.moves.size();
                this.sel = -1;
                if (x.unseen) {
                    x.unseen = false;
                    PhoneData.get().changed();
                }
            }
            this.animT = Math.min(1f, this.animT + s.dt / 0.16f);
            PhoneUi.navBar(s, g, bot ? "Practice" : name, "Games", () -> show(null));

            // opponent bar
            player(s, g, x, p, false, name, 42);
            // squares
            int lastFrom = -1, lastTo = -1;
            if (!x.moves.isEmpty()) {
                String u = x.moves.get(x.moves.size() - 1);
                lastFrom = (u.charAt(0) - 'a') + (u.charAt(1) - '1') * 8;
                lastTo = (u.charAt(2) - 'a') + (u.charAt(3) - '1') * 8;
            }
            int checked = p.inCheck(p.white) ? p.king(p.white) : -1;
            List<Integer> legal = x.myTurn() ? p.legal() : List.of();
            g.round(BX - 2, BY - 2, SQ * 8 + 4, SQ * 8 + 4, 3, s.dark() ? 0xFF2A2B31 : 0xFFC9C9CF);
            for (int row = 0; row < 8; row++) {
                for (int col = 0; col < 8; col++) {
                    int sq = square(x, col, row);
                    float sx = BX + col * SQ, sy = BY + row * SQ;
                    boolean light = ((sq & 7) + (sq >> 3)) % 2 == 1;
                    g.rect(sx, sy, SQ, SQ, light ? LIGHT : DARK);
                    if (sq == lastFrom || sq == lastTo) g.rect(sx, sy, SQ, SQ, 0x77F6E05A);
                    if (sq == this.sel) g.rect(sx, sy, SQ, SQ, 0x99F6E05A);
                    if (sq == checked) {
                        g.circle(sx + SQ / 2, sy + SQ / 2, SQ / 2, 0xAAFF3B30);
                    }
                    // coordinates along the edges, like a real board
                    int tc = light ? DARK : LIGHT;
                    if (col == 0) g.text(String.valueOf((char) ('1' + (sq >> 3))), sx + 1, sy + 1, tc, 0.42f);
                    if (row == 7) g.textR(String.valueOf((char) ('a' + (sq & 7))), sx + SQ - 1, sy + SQ - g.th(0.42f) - 0.5f, tc, 0.42f);
                    final int fsq = sq;
                    if (this.promoTo < 0 && !this.confirmResign) s.hit(sx, sy, SQ, SQ, () -> tap(x, fsq, legal));
                }
            }
            // pieces (the one that just moved slides in)
            float e = 1 - (1 - this.animT) * (1 - this.animT);
            for (int sq = 0; sq < 64; sq++) {
                int pc = p.b[sq];
                if (pc == 0) continue;
                float[] at = where(x, sq);
                if (sq == this.animTo && this.animT < 1f && this.animFrom >= 0) {
                    float[] from = where(x, this.animFrom);
                    at = new float[]{from[0] + (at[0] - from[0]) * e, from[1] + (at[1] - from[1]) * e};
                }
                piece(g, pc, at[0] + 1.5f, at[1] + 1.5f, SQ - 3);
            }
            // where the selected piece can go
            if (this.sel >= 0) {
                for (int m : legal) {
                    if (Pos.from(m) != this.sel) continue;
                    float[] at = where(x, Pos.to(m));
                    if (p.b[Pos.to(m)] != 0) {
                        ring(g, at[0], at[1]);
                    } else g.circle(at[0] + SQ / 2, at[1] + SQ / 2, 3.2f, 0x38000000);
                }
            }
            float below = BY + SQ * 8 + 4;
            player(s, g, x, p, true, "You", below);
            status(s, g, x, p, below + 26);
            if (this.promoTo >= 0) promotion(s, g, x);
            if (this.confirmResign) confirm(s, g, x);
        }

        private static void ring(PhoneGfx g, float x, float y) {
            int c = 0x38000000;
            g.rect(x, y, 5, 2, c);
            g.rect(x, y + 2, 2, 3, c);
            g.rect(x + SQ - 5, y, 5, 2, c);
            g.rect(x + SQ - 2, y + 2, 2, 3, c);
            g.rect(x, y + SQ - 2, 5, 2, c);
            g.rect(x, y + SQ - 5, 2, 3, c);
            g.rect(x + SQ - 5, y + SQ - 2, 5, 2, c);
            g.rect(x + SQ - 2, y + SQ - 5, 2, 3, c);
        }

        /** Name, whose turn, and the pieces this player has taken. */
        private void player(PhoneScreen s, PhoneGfx g, Game x, Pos p, boolean me, String name, float y) {
            boolean white = me == x.meWhite;
            float hx = BX;
            if (me) {
                String u = PhoneNet.meUuid;
                if (u != null) g.head(u, name, hx, y + 2, 16);
                else {
                    g.round(hx, y + 2, 16, 16, 4, s.accent());
                    piece(g, white ? 6 : -6, hx + 1, y + 3, 14);
                }
            } else if (x.bot()) {
                g.round(hx, y + 2, 16, 16, 4, DARK);
                piece(g, white ? 6 : -6, hx + 1, y + 3, 14);
            } else g.head(x.opp, name, hx, y + 2, 16);
            boolean toMove = x.state == 2 && p.white == white;
            g.text(g.fit(name, 74, 0.68f), hx + 21, y + 3, s.fg(), 0.68f);
            g.text(white ? "White" : "Black", hx + 21, y + 3 + g.th(0.68f) + 1.5f, s.sub(), 0.5f);
            if (toMove) {
                float tx = hx + 21 + Math.min(74, g.tw(name, 0.68f)) + 4;
                g.circle(tx + 2, y + 3 + g.th(0.68f) / 2, 2.2f, 0xFF34C759);
            }
            // captured pieces (what this player has taken from the other side) and the material lead
            int[] start = {0, 8, 2, 2, 2, 1};
            int[] left = new int[7];
            for (int pc : p.b) if (pc != 0 && (pc > 0) != white) left[Math.abs(pc)]++;
            float cx = BX + SQ * 8;
            int lead = 0;
            for (int pc : p.b) if (pc != 0) lead += (pc > 0) == white ? VALUE[Math.abs(pc)] : -VALUE[Math.abs(pc)];
            if (lead >= 100) {
                String t = "+" + Math.round(lead / 100f);
                g.textR(t, cx, y + 6, s.sub(), 0.55f);
                cx -= g.tw(t, 0.55f) + 2;
            }
            for (int a = 5; a >= 1; a--) {
                int taken = Math.max(0, start[a] - left[a]);
                for (int i = 0; i < taken && cx > BX + 100; i++) {
                    cx -= 7;
                    piece(g, white ? -a : a, cx - 2, y + 3, 11);
                }
            }
        }

        private void status(PhoneScreen s, PhoneGfx g, Game x, Pos p, float y) {
            String name = x.bot() ? "the computer" : PhoneData.get().name(x.opp);
            String line;
            int c = s.fg();
            switch (x.state) {
                case 0 -> line = "Waiting for " + name + " to accept";
                case 1 -> line = name + " invited you";
                case 2 -> {
                    boolean check = p.inCheck(p.white);
                    if (x.myTurn()) {
                        line = check ? "Check! Your move" : "Your move";
                        c = check ? 0xFFFF453A : 0xFF34C759;
                    } else line = x.bot() ? "The computer is thinking…" : "Waiting for " + name;
                }
                case 3 -> {
                    line = (x.result > 0 ? "You won · " : x.result < 0 ? "You lost · " : "Draw · ") + x.reason;
                    c = x.result > 0 ? 0xFF34C759 : x.result < 0 ? 0xFFFF453A : s.fg();
                }
                default -> line = name + " declined";
            }
            g.textC(g.fit(line, PhoneGfx.W - 16, 0.72f), PhoneGfx.W / 2, y, c, 0.72f);
            // the last few moves in chess notation
            if (!x.moves.isEmpty()) {
                String hist = history(x, 3);
                g.textC(g.fit(hist, PhoneGfx.W - 16, 0.52f), PhoneGfx.W / 2, y + g.th(0.72f) + 3, s.sub(), 0.52f);
            }
            if (x.send == 2) {
                g.textC("Not delivered - tap to retry", PhoneGfx.W / 2, y + 22, 0xFFFF453A, 0.52f);
                s.hit(20, y + 20, PhoneGfx.W - 40, 10, () -> resend(x));
            }
            float by = PhoneGfx.H - 30, bw = PhoneGfx.W - 20;
            int grey = s.dark() ? 0xFF3A3B43 : 0xFFDADAE0;
            switch (x.state) {
                case 0 -> PhoneUi.button(s, g, 10, by, bw, 20, "Cancel invite", grey, s.fg(), () -> {
                    cancel(x);
                    show(null);
                });
                case 1 -> {
                    PhoneUi.button(s, g, 10, by, (bw - 6) / 2, 20, "Accept", 0xFF34C759, 0xFFFFFFFF, () -> accept(x));
                    PhoneUi.button(s, g, 10 + (bw + 6) / 2, by, (bw - 6) / 2, 20, "Decline", grey, s.fg(), () -> {
                        decline(x);
                        show(null);
                    });
                }
                case 2 -> PhoneUi.button(s, g, 10, by, bw, 20, "Resign", grey, 0xFFFF453A, () -> this.confirmResign = true);
                default -> {
                    PhoneUi.button(s, g, 10, by, (bw - 6) / 2, 20, x.bot() ? "New game" : "Rematch", s.accent(), 0xFFFFFFFF, () -> {
                        if (x.bot()) show(practice(!x.meWhite));
                        else show(invite(x.opp));
                    });
                    PhoneUi.button(s, g, 10 + (bw + 6) / 2, by, (bw - 6) / 2, 20, "Delete", grey, s.fg(), () -> {
                        remove(x);
                        show(null);
                    });
                }
            }
        }

        /** "12. Nf3 Nc6 13. Bb5" for the last few moves. */
        private String histKey = "", histText = "";

        private String history(Game x, int fullMoves) {
            String key = x.id + ":" + x.moves.size();
            if (key.equals(this.histKey)) return this.histText;
            this.histKey = key;
            this.histText = historyText(x, fullMoves);
            return this.histText;
        }

        private static String historyText(Game x, int fullMoves) {
            Pos p = Pos.start();
            List<String> sans = new ArrayList<>();
            for (String u : x.moves) {
                int m = p.find(u);
                if (m < 0) break;
                sans.add(p.san(m));
                p.play(m);
            }
            int first = Math.max(0, sans.size() - fullMoves * 2);
            if (first % 2 == 1) first--;
            StringBuilder sb = new StringBuilder();
            for (int i = first; i < sans.size(); i++) {
                if (i % 2 == 0) sb.append(i / 2 + 1).append(". ");
                sb.append(sans.get(i)).append(' ');
            }
            return sb.toString().trim();
        }

        private void tap(Game x, int sq, List<Integer> legal) {
            if (!x.myTurn() || x.thinking) return;
            Pos p = x.pos();
            int pc = p.b[sq];
            boolean own = pc != 0 && (pc > 0) == x.meWhite;
            if (this.sel >= 0 && !own) {
                List<Integer> hits = new ArrayList<>();
                for (int m : legal) if (Pos.from(m) == this.sel && Pos.to(m) == sq) hits.add(m);
                if (hits.size() == 1) {
                    play(x, hits.get(0));
                    return;
                }
                if (hits.size() > 1) { // a pawn reaching the last rank: choose the piece
                    this.promoFrom = this.sel;
                    this.promoTo = sq;
                    return;
                }
                this.sel = -1;
                return;
            }
            if (own) {
                boolean any = false;
                for (int m : legal) if (Pos.from(m) == sq) any = true;
                this.sel = this.sel == sq || !any ? -1 : sq;
                PhoneSounds.tap();
            }
        }

        private void play(Game x, int m) {
            this.sel = -1;
            this.promoTo = -1;
            this.animFrom = Pos.from(m);
            this.animTo = Pos.to(m);
            this.animT = 0f;
            if (move(x, m)) {
                this.lastSize = x.moves.size();
                PhoneSounds.tap();
            }
        }

        private void promotion(PhoneScreen s, PhoneGfx g, Game x) {
            g.rect(BX, BY, SQ * 8, SQ * 8, 0x88000000);
            float w = 4 * 30 + 16, h = 58, px = (PhoneGfx.W - w) / 2, py = BY + SQ * 4 - h / 2;
            g.round(px, py, w, h, 9, s.card());
            g.textC("Promote to", PhoneGfx.W / 2, py + 6, s.fg(), 0.62f);
            int[] kinds = {5, 4, 3, 2};
            for (int i = 0; i < 4; i++) {
                float bx = px + 8 + i * 30, by = py + 20;
                int kind = kinds[i];
                boolean h2 = s.hit(bx, by, 28, 30, () -> {
                    Pos p = x.pos();
                    for (int m : p.legal()) {
                        if (Pos.from(m) == this.promoFrom && Pos.to(m) == this.promoTo && Pos.promo(m) == kind) {
                            play(x, m);
                            return;
                        }
                    }
                    this.promoTo = -1;
                });
                g.round(bx, by, 28, 30, 6, h2 ? s.accent() : (s.dark() ? 0xFF2C2D35 : 0xFFE9E9EE));
                piece(g, x.meWhite ? kind : -kind, bx + 3, by + 4, 22);
            }
        }

        private void confirm(PhoneScreen s, PhoneGfx g, Game x) {
            g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, 0x88000000);
            float w = PhoneGfx.W - 40, h = 76, px = 20, py = PhoneGfx.H / 2 - h / 2;
            g.round(px, py, w, h, 10, s.card());
            g.textC("Resign this game?", PhoneGfx.W / 2, py + 10, s.fg(), 0.8f);
            g.textC(x.bot() ? "The computer wins." : PhoneData.get().name(x.opp) + " wins the game.", PhoneGfx.W / 2, py + 24, s.sub(), 0.58f);
            float bw = (w - 18) / 2;
            PhoneUi.button(s, g, px + 6, py + h - 26, bw, 20, "Keep playing", s.dark() ? 0xFF3A3B43 : 0xFFDADAE0, s.fg(), () -> this.confirmResign = false);
            PhoneUi.button(s, g, px + 12 + bw, py + h - 26, bw, 20, "Resign", 0xFFFF453A, 0xFFFFFFFF, () -> {
                this.confirmResign = false;
                resign(x);
            });
        }

        @Override
        void drag(PhoneScreen s, float dx, float dy) {
            if (this.open == null) super.drag(s, dx, dy);
        }

        @Override
        void scroll(PhoneScreen s, float v) {
            if (this.open == null) super.scroll(s, v);
        }
    }
}
