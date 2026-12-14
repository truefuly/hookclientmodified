package hook.manager;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

/**
 * Short config codes: the long config code is kept on the HookVisuals server and players share a short code like
 * "HV-7KX2QM" instead (short enough to type in chat). Only HTTPS to the HookVisuals server, pinned to its own
 * certificate authority; only the config code itself is sent, nothing else about you.
 */
public final class ConfigShare {
    private static final String BASE = "https://5.175.174.77:8446";
    /** "HV-7KX2QM" (also found inside a longer text, e.g. a chat line someone copied). */
    private static final Pattern SHORT = Pattern.compile("(?i)\bHV-([A-Z2-7]{6})\b");
    private static final String CA = """
        -----BEGIN CERTIFICATE-----
        MIIEHzCCAoegAwIBAgIUSywi9rQLZsyrydqFh39ewLNJyugwDQYJKoZIhvcNAQEL
        BQAwHzEdMBsGA1UEAwwUQXVyb3JhQUZLIFByaXZhdGUgQ0EwHhcNMjYxMDI1MTYz
        MDIzWhcNMzYxMDIyMTYzMDIzWjAfMR0wGwYDVQQDDBRBdXJvcmFBRksgUHJpdmF0
        ZSBDQTCCAaIwDQYJKoZIhvcNAQEBBQADggGPADCCAYoCggGBANHb/i/HI4ukrvaL
        Z6D+ttDAfeARJK4me3eIXxm3b9/ENBHPKRb8mdFjaKfUos27wr3qROEq3WnQ1mfT
        pC/eSU5UDfq0ciEgp0UhbHmvOt4vKwBx4bJrQSUbJNKRgetfXD+xgQ5o712l2E85
        SGdx0ja1yhFhJuwiAbod/sEdrTkZyVIXn8i89DeFBHFb+vCXIRifXBSp/Rh2L8fy
        5bcZZuMa2QdQdyKM+BaJQjQKL9JgIjAJBY3hPl7A6g1h0G3PGeTdXuWLzDGz2Fgr
        YhG1SZp1/uZsSufIwvJSrxtbvQ2ppl7nqx9+soTKmmhUam5CNu3qWhMmMFRbG8nN
        53qNixIzFqrm5IoS5FFI3VWEIYNQXdRMNiY5lH5eAnv+QHvZukH/Mimshn4F/Gqq
        8bcVzhSzZAOCO/b1PdDp+ZBrXhmjrlK18FyIIIwSxi3fxUJtJq8XIZTfL5bYUZC7
        mFtTBO/3OYdsYmIxi1FAM/Cje2f7C2ZrHXZYiaV0wlo/rnBd6QIDAQABo1MwUTAd
        BgNVHQ4EFgQUV/8km7dFBFaLS0l7KRRHKKWML2cwHwYDVR0jBBgwFoAUV/8km7dF
        BFaLS0l7KRRHKKWML2cwDwYDVR0TAQH/BAUwAwEB/zANBgkqhkiG9w0BAQsFAAOC
        AYEAk1HMRCO6ugTVt589owAh76doJ5HacT86+NzI0A3wUqIjqAHn2bmywd5CYDat
        bL4cORpo1W2EU542ECrL+zn8CQyEwnCSPWtf3cVvhuNL06GcuU2V1PcPZkGFjMB1
        m1JYB5TSzdDPFkBR2hYR2GC/0+eA2AL+veTXceAw3d1CIlzF572iZ9vic805nkwj
        MCL2wpSxcSdrlmQHmkDsHQuW/Lh3uw0P9kuZbzz3v2nBiIa/HXheWQF5iXvL6heW
        TarbUkM7lPqIygK/33J77hbvI2L1tfk/JFY/ZW+duN3ON789N8rUPEsZRrjRGqT9
        lzPJ5CdZ++uHrCFlJR3K4EjDaS5jilr/1uE7IP5DvLVLrmvNRfMbGYDGthSNnlid
        gS/XxOv3mgCz4cw7DZhaSoY/191pQq7v5TmjPtvMDVNOmEB5mTbefwc7EefaRXnT
        2uUVjlKS+nD0jHTrktUz3yIDrKrUe2vt8i7p+Qoi+5giMqRfhrKVfszyHNzC3ZJR
        eLJG
        -----END CERTIFICATE-----
        """;
    private static HttpClient http;

    private ConfigShare() {
    }

    /** The short code inside this text ("HV-XXXXXX"), or null. */
    public static String findShort(String text) {
        if (text == null || text.length() > 4000) return null;
        Matcher m = SHORT.matcher(text);
        return m.find() ? "HV-" + m.group(1).toUpperCase(java.util.Locale.ROOT) : null;
    }

    /** Uploads a long config code and returns its short code. Blocking: call it off the render thread. */
    public static String upload(String longCode) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("code", longCode);
        HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + "/v1/cfg")).timeout(Duration.ofSeconds(15))
            .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        JsonObject res = send(req);
        return "HV-" + res.get("id").getAsString();
    }

    /** Fetches the long config code behind a short code. Blocking: call it off the render thread. */
    public static String download(String shortCode) throws Exception {
        String id = shortCode.trim().toUpperCase(java.util.Locale.ROOT).replaceFirst("^HV-", "");
        if (!id.matches("[A-Z2-7]{6}")) throw new IllegalArgumentException("That is not a share code.");
        HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + "/v1/cfg/" + id)).timeout(Duration.ofSeconds(15)).GET().build();
        return send(req).get("code").getAsString();
    }

    /** POSTs a small JSON body to the HookVisuals server. Blocking. */
    public static JsonObject post(String path, JsonObject body) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + path)).timeout(Duration.ofSeconds(10))
            .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        return send(req);
    }

    /** The same without blocking, for an answer that may take a while. Cancelling it ends the request. */
    public static java.util.concurrent.CompletableFuture<JsonObject> postLater(String path, JsonObject body, int seconds) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + path)).timeout(Duration.ofSeconds(seconds))
            .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        java.util.concurrent.CompletableFuture<HttpResponse<String>> call = client().sendAsync(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        java.util.concurrent.CompletableFuture<JsonObject> out = new java.util.concurrent.CompletableFuture<>();
        call.whenComplete((res, e) -> {
            try {
                if (e != null) out.completeExceptionally(e);
                else out.complete(read(res));
            } catch (Throwable t) {
                out.completeExceptionally(t);
            }
        });
        out.whenComplete((r, e) -> {
            if (out.isCancelled()) call.cancel(true);
        });
        return out;
    }

    private static JsonObject send(HttpRequest req) throws Exception {
        return read(client().send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)));
    }

    private static JsonObject read(HttpResponse<String> res) {
        JsonObject json;
        try {
            json = JsonParser.parseString(res.body()).getAsJsonObject();
        } catch (RuntimeException e) {
            throw new IllegalStateException("The share server answered strangely.");
        }
        if (res.statusCode() != 200 || !json.has("ok") || !json.get("ok").getAsBoolean()) {
            String err = json.has("error") ? json.get("error").getAsString() : "HTTP " + res.statusCode();
            throw new IllegalStateException(err);
        }
        return json;
    }

    /** The HookVisuals server address. */
    public static String base() {
        return BASE;
    }

    /** HTTP client that trusts only the HookVisuals CA (also used for the phone's live socket). */
    public static synchronized HttpClient client() throws Exception {
        if (http == null) {
            KeyStore trust = KeyStore.getInstance(KeyStore.getDefaultType());
            trust.load(null, null);
            trust.setCertificateEntry("hookvisuals-ca", CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(CA.getBytes(StandardCharsets.US_ASCII))));
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(trust);
            SSLContext ssl = SSLContext.getInstance("TLS");
            ssl.init(null, tmf.getTrustManagers(), new SecureRandom());
            http = HttpClient.newBuilder().sslContext(ssl).connectTimeout(Duration.ofSeconds(6)).followRedirects(HttpClient.Redirect.NEVER).build();
        }
        return http;
    }
}
