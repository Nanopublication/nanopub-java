package org.nanopub;

import com.sun.net.httpserver.HttpServer;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.conn.DnsResolver;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.util.EntityUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The guard for requests to URLs that come from data. No test here resolves a public name: the
 * addresses are given as such, or are names the machine knows by itself.
 */
class UrlGuardTest {

    @AfterEach
    void restoreTheDefault() {
        System.clearProperty(UrlGuard.ALLOW_NON_PUBLIC_PROPERTY);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://w3id.org/np/RAO30EliKt55zd1CjWpKBE9q3KeJfoy9q0Q5x-XaSNxRk",
            "http://example.org/np1",
            "https://example.org:8443/np1",
            "https://93.184.216.34/np1",
            "https://[2606:2800:220:1:248:1893:25c8:1946]/np1"})
    void publicWebAddressesPass(String url) throws IOException {
        assertEquals(url, UrlGuard.check(url).toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // not the web
            "file:///tmp/np1.trig", "ftp://example.org/x", "jar:http://example.org/x!/", "example.org/np1",
            // names without a dot, and the machine itself
            "http://registry:9292/", "http://db:27017/", "http://localhost:9292/", "http://localhost./", "http://2130706433/",
            // addresses that are not public
            "http://127.0.0.1:9292/", "http://127.8.9.10/", "http://0.0.0.0/", "http://10.1.2.3/", "http://172.16.0.5/",
            "http://172.31.255.255/", "http://192.168.1.1/", "http://169.254.1.1/", "http://100.64.0.1/",
            "http://100.127.255.255/", "http://192.0.0.8/", "http://198.18.0.1/", "http://240.0.0.1/", "http://255.255.255.255/",
            "http://224.0.0.1/", "http://[::1]/", "http://[::]/", "http://[fe80::1]/", "http://[fc00::1]/", "http://[fd12:3456::1]/",
            "http://[::ffff:127.0.0.1]/", "http://[::ffff:10.0.0.1]/", "http://[::127.0.0.1]/", "http://[64:ff9b::7f00:1]/",
            "http://[2002:7f00:1::1]/", "http://[2002:c0a8:101::1]/",
            // not a URL
            "http://", "http:///path", "http://exa mple.org/", ""})
    void everythingElseIsRefused(String url) {
        assertThrows(IOException.class, () -> UrlGuard.check(url));
    }

    @Test
    void publicAddressesAreToldApart() throws Exception {
        assertTrue(UrlGuard.isPublicAddress(InetAddress.getByName("93.184.216.34")));
        assertTrue(UrlGuard.isPublicAddress(InetAddress.getByName("172.32.0.1")));
        assertTrue(UrlGuard.isPublicAddress(InetAddress.getByName("100.63.255.255")));
        assertTrue(UrlGuard.isPublicAddress(InetAddress.getByName("100.128.0.1")));
        assertTrue(UrlGuard.isPublicAddress(InetAddress.getByName("2606:2800:220:1:248:1893:25c8:1946")));
        // NAT64 and 6to4 addresses stand for an IPv4 address, and are as public as that is.
        assertTrue(UrlGuard.isPublicAddress(InetAddress.getByName("64:ff9b::5db8:d822")));
        assertFalse(UrlGuard.isPublicAddress(InetAddress.getByName("64:ff9b::a00:1")));
        assertFalse(UrlGuard.isPublicAddress(InetAddress.getByName("172.20.0.3")));
    }

    /**
     * The resolver is what the HTTP client asks before every connection, the ones it is
     * redirected to included, so a name that leads to this machine or its network is refused
     * however the request came to ask for it.
     */
    @ParameterizedTest
    @ValueSource(strings = {"localhost", "127.0.0.1", "127.1", "::1", "10.0.0.7", "169.254.1.1", "registry", "db"})
    void theResolverRefusesWhatIsNotPublic(String host) {
        assertThrows(UnknownHostException.class, () -> UrlGuard.DNS_RESOLVER.resolve(host));
    }

    @Test
    void theResolverGivesPublicAddresses() throws Exception {
        InetAddress[] addresses = UrlGuard.DNS_RESOLVER.resolve("93.184.216.34");
        assertEquals(1, addresses.length);
        assertEquals("93.184.216.34", addresses[0].getHostAddress());
    }

    @Test
    void theSystemPropertyAllowsOtherAddresses() throws Exception {
        assertFalse(UrlGuard.nonPublicAddressesAllowed());
        System.setProperty(UrlGuard.ALLOW_NON_PUBLIC_PROPERTY, "true");
        assertTrue(UrlGuard.nonPublicAddressesAllowed());

        assertEquals("http://localhost:9292/np1", UrlGuard.check("http://localhost:9292/np1").toString());
        assertEquals(1, UrlGuard.DNS_RESOLVER.resolve("127.0.0.1").length);
        // what is not a web address stays refused
        assertThrows(IOException.class, () -> UrlGuard.check("file:///tmp/np1.trig"));
    }

    /**
     * The client is asked directly here, without {@link UrlGuard#check(String)} before it, as
     * it is for an address that a request is redirected to.
     */
    @Test
    void thePublicOnlyClientDoesNotConnectToThisMachine() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        int[] requests = new int[1];
        server.createContext("/", exchange -> {
            requests[0]++;
            byte[] body = "here".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/";

            assertThrows(UnknownHostException.class, () -> NanopubUtils.getPublicOnlyHttpClient().execute(new HttpGet(url)));
            assertEquals(0, requests[0]);

            System.setProperty(UrlGuard.ALLOW_NON_PUBLIC_PROPERTY, "true");
            try (CloseableHttpResponse response = NanopubUtils.getPublicOnlyHttpClient().execute(new HttpGet(url))) {
                assertEquals("here", EntityUtils.toString(response.getEntity()));
            }
            assertEquals(1, requests[0]);
        } finally {
            server.stop(0);
        }
    }

    /**
     * A redirect opens a new connection, and the client asks the resolver for it. The first
     * host here is let through by the test, as a stand-in for a public one; where its answer
     * sends the client is for the guard to decide.
     */
    @Test
    void aRedirectToThisMachineIsNotFollowed() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        int port = server.getAddress().getPort();
        int[] targetRequests = new int[1];
        server.createContext("/start", exchange -> {
            exchange.getResponseHeaders().add("Location", "http://127.0.0.1:" + port + "/target");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        server.createContext("/target", exchange -> {
            targetRequests[0]++;
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        server.start();
        DnsResolver resolver = host -> host.equals("first.example.org")
                ? new InetAddress[]{InetAddress.getLoopbackAddress()} : UrlGuard.DNS_RESOLVER.resolve(host);
        try (CloseableHttpClient client = HttpClientBuilder.create().setDnsResolver(resolver).build()) {
            HttpGet get = new HttpGet("http://first.example.org:" + port + "/start");

            UnknownHostException ex = assertThrows(UnknownHostException.class, () -> client.execute(get));

            assertTrue(ex.getMessage().contains("not a public address"), ex.getMessage());
            assertEquals(0, targetRequests[0]);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void aStreamIsReadUpToTheLimit() throws Exception {
        byte[] content = "0123456789".getBytes(StandardCharsets.UTF_8);

        try (InputStream in = UrlGuard.limit(new ByteArrayInputStream(content), 10)) {
            assertArrayEquals(content, in.readAllBytes());
        }
        try (InputStream in = UrlGuard.limit(new ByteArrayInputStream(content), 9)) {
            assertThrows(IOException.class, in::readAllBytes);
        }
        try (InputStream in = UrlGuard.limit(new ByteArrayInputStream(content), 9)) {
            for (int i = 0; i < 9; i++) {
                assertEquals(content[i], in.read());
            }
            assertThrows(IOException.class, in::read);
        }
        try (InputStream in = UrlGuard.limit(new ByteArrayInputStream(content), 9)) {
            assertThrows(IOException.class, () -> in.skip(10));
        }
    }

}
