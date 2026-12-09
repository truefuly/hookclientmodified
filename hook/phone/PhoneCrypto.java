package hook.phone;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * End-to-end encryption of the Hook Phone. Every phone has an X25519 identity key that never leaves this PC.
 * Two friends agree on a shared secret (X25519), every message gets its own key from HKDF-SHA256 with a fresh random
 * salt, and is sealed with AES-256-GCM (the sender and recipient are bound in as authenticated data). The relay
 * server only ever sees the sealed bytes.
 */
public final class PhoneCrypto {
    static final SecureRandom RNG = new SecureRandom();
    private static final byte[] SPKI = {0x30, 0x2a, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x6e, 0x03, 0x21, 0x00};
    private static final byte VERSION = 1;

    private PhoneCrypto() {
    }

    static KeyPair newIdentity() throws Exception {
        return KeyPairGenerator.getInstance("X25519").generateKeyPair();
    }

    static byte[] privateBytes(KeyPair kp) {
        return kp.getPrivate().getEncoded();
    }

    static KeyPair restore(byte[] pkcs8, byte[] rawPub) throws Exception {
        KeyFactory kf = KeyFactory.getInstance("X25519");
        PrivateKey priv = kf.generatePrivate(new PKCS8EncodedKeySpec(pkcs8));
        return new KeyPair(publicKey(rawPub), priv);
    }

    /** The raw 32 public key bytes. */
    static byte[] rawPublic(PublicKey pub) {
        byte[] enc = pub.getEncoded();
        return Arrays.copyOfRange(enc, enc.length - 32, enc.length);
    }

    static PublicKey publicKey(byte[] raw) throws Exception {
        if (raw == null || raw.length != 32) throw new IllegalArgumentException("bad key");
        byte[] enc = new byte[44];
        System.arraycopy(SPKI, 0, enc, 0, 12);
        System.arraycopy(raw, 0, enc, 12, 32);
        return KeyFactory.getInstance("X25519").generatePublic(new X509EncodedKeySpec(enc));
    }

    static byte[] shared(PrivateKey mine, byte[] theirRaw) throws Exception {
        KeyAgreement ka = KeyAgreement.getInstance("X25519");
        ka.init(mine);
        ka.doPhase(publicKey(theirRaw), true);
        byte[] s = ka.generateSecret();
        boolean zero = true;
        for (byte b : s) if (b != 0) { zero = false; break; }
        if (zero) throw new SecurityException("weak key");
        return s;
    }

    static byte[] hkdf(byte[] ikm, byte[] salt, String info, int len) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(salt == null || salt.length == 0 ? new byte[32] : salt, "HmacSHA256"));
        byte[] prk = mac.doFinal(ikm);
        mac.init(new SecretKeySpec(prk, "HmacSHA256"));
        byte[] out = new byte[len], t = new byte[0];
        int pos = 0;
        for (int i = 1; pos < len; i++) {
            mac.update(t);
            mac.update(info.getBytes(StandardCharsets.UTF_8));
            mac.update((byte) i);
            t = mac.doFinal();
            int n = Math.min(t.length, len - pos);
            System.arraycopy(t, 0, out, pos, n);
            pos += n;
        }
        return out;
    }

    private static String pair(String a, String b) {
        return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
    }

    /** Seals a message for a friend: version | salt(16) | nonce(12) | AES-GCM ciphertext, Base64. */
    static String seal(PrivateKey mine, byte[] theirPub, String from, String to, byte[] plain) throws Exception {
        byte[] salt = new byte[16], nonce = new byte[12];
        RNG.nextBytes(salt);
        RNG.nextBytes(nonce);
        byte[] key = hkdf(shared(mine, theirPub), salt, "hook phone msg v1|" + pair(from, to), 32);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        c.updateAAD((from + ">" + to).getBytes(StandardCharsets.UTF_8));
        byte[] ct = c.doFinal(plain);
        ByteBuffer out = ByteBuffer.allocate(1 + 16 + 12 + ct.length);
        out.put(VERSION).put(salt).put(nonce).put(ct);
        Arrays.fill(key, (byte) 0);
        return Base64.getEncoder().encodeToString(out.array());
    }

    static byte[] open(PrivateKey mine, byte[] theirPub, String from, String to, String sealed) throws Exception {
        byte[] all = Base64.getDecoder().decode(sealed);
        if (all.length < 1 + 16 + 12 + 16 || all[0] != VERSION) throw new SecurityException("format");
        byte[] salt = Arrays.copyOfRange(all, 1, 17), nonce = Arrays.copyOfRange(all, 17, 29);
        byte[] key = hkdf(shared(mine, theirPub), salt, "hook phone msg v1|" + pair(from, to), 32);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        c.updateAAD((from + ">" + to).getBytes(StandardCharsets.UTF_8));
        byte[] plain = c.doFinal(all, 29, all.length - 29);
        Arrays.fill(key, (byte) 0);
        return plain;
    }

    /** Key for one call: both sides derive it from their identity keys and the random salt the caller picked. */
    static byte[] callKey(PrivateKey mine, byte[] theirPub, String a, String b, String callId, byte[] salt) throws Exception {
        return hkdf(shared(mine, theirPub), salt, "hook phone call v1|" + pair(a, b) + "|" + callId, 32);
    }

    /**
     * Safety code of a friendship: the same 30 digits on both phones as long as nobody swapped a key. Compare it with
     * your friend (in game or anywhere else) to be sure nobody sits in between.
     */
    static String safetyCode(String a, byte[] pubA, String b, byte[] pubB) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            boolean first = a.compareTo(b) < 0;
            md.update((first ? a : b).getBytes(StandardCharsets.UTF_8));
            md.update(first ? pubA : pubB);
            md.update((first ? b : a).getBytes(StandardCharsets.UTF_8));
            md.update(first ? pubB : pubA);
            byte[] h = md.digest();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 6; i++) {
                int v = ((h[i * 4] & 0xFF) << 24 | (h[i * 4 + 1] & 0xFF) << 16 | (h[i * 4 + 2] & 0xFF) << 8 | (h[i * 4 + 3] & 0xFF)) & 0x7FFFFFFF;
                if (i > 0) sb.append(' ');
                sb.append(String.format("%05d", v % 100000));
            }
            return sb.toString();
        } catch (Exception e) {
            return "-";
        }
    }

    /** Frame cipher for calls: nonce = direction | 3 zero bytes | sequence. */
    static final class Frames {
        private final SecretKeySpec key;
        private final byte sendDir;
        private long seq;

        Frames(byte[] key, boolean caller) {
            this.key = new SecretKeySpec(key, "AES");
            this.sendDir = (byte) (caller ? 0 : 1);
        }

        byte[] seal(byte type, byte[] data) throws Exception {
            long s;
            synchronized (this) {
                s = ++this.seq; // several threads send (sound, picture, the direct line): every nonce stays unique
            }
            byte[] nonce = nonce(this.sendDir, s);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, this.key, new GCMParameterSpec(128, nonce));
            c.updateAAD(new byte[]{type});
            byte[] ct = c.doFinal(data);
            ByteBuffer out = ByteBuffer.allocate(9 + ct.length);
            out.put(type).putLong(s).put(ct);
            return out.array();
        }

        /** {type, plain...} or null when it does not verify. */
        byte[] open(byte[] frame) {
            try {
                if (frame.length < 9 + 16) return null;
                ByteBuffer in = ByteBuffer.wrap(frame);
                byte type = in.get();
                long s = in.getLong();
                Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
                c.init(Cipher.DECRYPT_MODE, this.key, new GCMParameterSpec(128, nonce((byte) (1 - this.sendDir), s)));
                c.updateAAD(new byte[]{type});
                byte[] plain = c.doFinal(frame, 9, frame.length - 9);
                byte[] out = new byte[plain.length + 1];
                out[0] = type;
                System.arraycopy(plain, 0, out, 1, plain.length);
                return out;
            } catch (Exception e) {
                return null;
            }
        }

        private static byte[] nonce(byte dir, long s) {
            return ByteBuffer.allocate(12).put(dir).put(new byte[3]).putLong(s).array();
        }
    }
}
