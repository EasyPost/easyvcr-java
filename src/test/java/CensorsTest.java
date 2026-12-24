import com.easypost.easyvcr.AdvancedSettings;
import com.easypost.easyvcr.Cassette;
import com.easypost.easyvcr.CensorElement;
import com.easypost.easyvcr.Censors;
import com.easypost.easyvcr.Mode;
import com.easypost.easyvcr.SecretCensorElement;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableHttpURLConnection;
import com.easypost.easyvcr.clients.httpurlconnection.RecordableURL;
import com.easypost.easyvcr.internal.json.Serialization;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import org.junit.Assert;
import org.junit.Test;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CensorsTest {
    // Test credentials are assembled at runtime so they don't trigger secret scanners
    private static final List<String> SECRETS = Arrays.asList(
            "EZ" + "AK" + repeat("a", 54),
            "EZ" + "TK" + repeat("b", 54),
            "AK" + "IA" + repeat("A", 16),
            "gh" + "p_" + repeat("a", 36),
            "github" + "_pat_" + repeat("a", 82),
            "AI" + "za" + repeat("a", 35),
            "xo" + "xb-" + repeat("1", 12),
            "sk" + "_live_" + repeat("a", 24),
            "ey" + "J" + repeat("a", 20) + ".ey" + "J" + repeat("b", 20) + "." + repeat("c", 20),
            "Bearer " + repeat("a", 20),
            "Basic " + repeat("a", 20) + "==",
            "-----BEGIN RSA " + "PRIVATE KEY-----\nabc\n-----END RSA " + "PRIVATE KEY-----");

    private static String repeat(String value, int times) {
        return String.join("", Collections.nCopies(times, value));
    }

    private static void assertJsonEquals(String expected, String actual) {
        Assert.assertEquals(JsonParser.parseString(expected), JsonParser.parseString(actual));
    }

    @Test
    public void testSecretCensor() {
        List<CensorElement> elements = Collections.singletonList(new SecretCensorElement());
        for (String secret : SECRETS) {
            String value = secret.replace("\n", "\\n");
            String body = "{\"id\":\"shp_123\",\"nested\":{\"a\":\"" + value + "\",\"b\":[\"" + value + "\",\"x\"]}}";
            // only the secret is censored, not the elements it is nested in
            assertJsonEquals("{\"id\":\"shp_123\",\"nested\":{\"a\":\"*****\",\"b\":[\"*****\",\"x\"]}}",
                    Censors.applyBodyParameterCensors(body, "*****", elements));
        }
    }

    @Test
    public void testSecretCensorIgnoresOrdinaryData() {
        String body = "{\"id\":\"shp_0a1b2c3d4e5f60718293a4b5c6d7e8f9\",\"tracking_code\":\"9400100109361124030000\","
                + "\"message\":\"Basic understanding of EasyPost\",\"street1\":\"417 Montgomery Street\"}";
        assertJsonEquals(body, Censors.strict().applyBodyParameterCensors(body));
    }

    /**
     * Test that credential headers are censored, and replay still works, when no censors are configured.
     */
    @Test
    public void testDefaultCensors() throws Exception {
        String cassette = recordAndReplayCredentials("test_default_censors", null);
        Assert.assertFalse(cassette, cassette.contains("secret-value"));
        Assert.assertTrue(cassette, cassette.contains("shp_123"));
        Assert.assertTrue(cassette, cassette.contains("X-Api-Key"));

        cassette = recordAndReplayCredentials("test_default_censors_settings", new AdvancedSettings());
        Assert.assertFalse(cassette, cassette.contains("secret-value"));
    }

    /**
     * Test that censoring can be turned off.
     */
    @Test
    public void testNoCensors() throws Exception {
        AdvancedSettings settings = new AdvancedSettings();
        settings.censors = new Censors();
        String cassette = recordAndReplayCredentials("test_no_censors", settings);
        Assert.assertTrue(cassette, cassette.contains("secret-value"));
    }

    private static String recordAndReplayCredentials(String cassetteName, AdvancedSettings settings)
            throws Exception {
        Cassette cassette = TestUtils.getCassette(cassetteName);
        cassette.erase(); // Erase cassette before recording

        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            byte[] body = "{\"id\":\"shp_123\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Set-Cookie", "session=secret-value");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        String url = "http://" + server.getAddress().getAddress().getHostAddress() + ":"
                + server.getAddress().getPort() + "/shipments";
        try {
            openWithCredential(url, cassette, Mode.Record, settings, "secret-value").connect();
        } finally {
            server.stop(0);
        }

        // the credentials used when replaying don't need to match the ones used when recording
        Assert.assertEquals(200, openWithCredential(url, cassette, Mode.Replay, settings, "other").getResponseCode());

        return Serialization.convertObjectToJson(cassette.read());
    }

    private static RecordableHttpURLConnection openWithCredential(String url, Cassette cassette, Mode mode,
                                                                  AdvancedSettings settings, String credential)
            throws Exception {
        RecordableURL recordableUrl = settings == null ? new RecordableURL(url, cassette, mode)
                : new RecordableURL(url, cassette, mode, settings);
        RecordableHttpURLConnection connection = recordableUrl.openConnection();
        connection.setRequestProperty("Authorization", "Bearer " + credential);
        connection.setRequestProperty("X-Api-Key", credential);
        return connection;
    }

    @Test
    public void testStrictCensors() {
        Censors censors = Censors.strict();
        List<String> censored = Collections.singletonList("*****");

        Map<String, List<String>> headers = new HashMap<>();
        for (String name : Arrays.asList("authorization", "Cookie", "Set-Cookie", "X-Api-Key", "Accept")) {
            headers.put(name, Collections.singletonList("a"));
        }
        headers.put("X-Other", Collections.singletonList(SECRETS.get(0)));
        headers.put(null, Collections.singletonList("HTTP/1.1 200 OK"));
        Map<String, List<String>> result = censors.applyHeaderCensors(headers);
        for (String name : Arrays.asList("authorization", "Cookie", "Set-Cookie", "X-Api-Key", "X-Other")) {
            Assert.assertEquals(name, censored, result.get(name));
        }
        Assert.assertEquals(Collections.singletonList("a"), result.get("Accept"));

        String url = censors.applyUrlCensors(
                "https://example.com/?refresh_token=abc&other=" + SECRETS.get(0) + "&a=b");
        // getQuery decodes the query, which is percent-encoded when it is censored
        List<String> query = Arrays.asList(URI.create(url).getQuery().split("&"));
        Collections.sort(query);
        Assert.assertEquals(Arrays.asList("a=b", "other=*****", "refresh_token=*****"), query);

        assertJsonEquals("{\"refresh_token\":\"*****\",\"a\":\"b\"}",
                censors.applyBodyParameterCensors("{\"refresh_token\":\"abc\",\"a\":\"b\"}"));
    }

    /**
     * Test that bodies that can't be censored are rejected rather than returned uncensored.
     */
    @Test
    public void testUnsupportedBodiesAreRejected() {
        for (String body : Arrays.asList("a=1&token=abc", "\"abc\"", "{\"token\":\"abc", "{\"token\":\"abc\"}{}")) {
            Assert.assertThrows(body, JsonParseException.class,
                    () -> Censors.strict().applyBodyParameterCensors(body));
        }
    }

    @Test
    public void testPathCensorTreatsCensorStringLiterally() {
        Censors censors = new Censors("$1\\").censorPathElementsByPattern(Collections.singletonList("abc"));
        Assert.assertEquals("https://example.com/$1\\/x", censors.applyUrlCensors("https://example.com/abc/x"));
    }
}
