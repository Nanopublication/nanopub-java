package org.nanopub;

import com.google.common.net.InetAddresses;
import org.apache.http.conn.DnsResolver;
import org.apache.http.impl.conn.SystemDefaultDnsResolver;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.Arrays;

/**
 * The guard for requests to a URL that comes from data, such as an address found in a
 * nanopublication or handed on from a request. Anyone can publish a nanopublication, so such a
 * URL is chosen by whoever wants it fetched, and the program that fetches it may sit on a
 * network with services that trust whatever reaches them. Only public web addresses are
 * fetched: http(s), and no host that is, or resolves to, a loopback, private, link-local or
 * otherwise non-public address.
 *
 * <p>The check is in two parts, to be used together. {@link #check(String)} looks at the URL
 * itself, without resolving anything. {@link #DNS_RESOLVER} is given to the HTTP client and
 * looks at the addresses a host name resolves to at the moment of connecting, which covers
 * redirect targets as well and leaves no gap between checking a name and connecting to it.
 * {@link NanopubUtils#getPublicOnlyHttpClient()} is a client that is set up with it.</p>
 *
 * <p>A program that has to fetch from its own machine or network, for tests or for a local
 * setup, sets the system property {@value #ALLOW_NON_PUBLIC_PROPERTY} to {@code true} before
 * the first request. It should not do so where the URLs come from other people.</p>
 */
public final class UrlGuard {

    private UrlGuard() {
    }  // no instances allowed

    /**
     * The system property that switches the restriction to public addresses off when it is set
     * to {@code true}. It is read at each check, so it can also be set while the program runs.
     */
    public static final String ALLOW_NON_PUBLIC_PROPERTY = "nanopub.fetch.allowNonPublicAddresses";

    /**
     * The most bytes that are read of a response to a request for one nanopublication or one
     * introduction. A nanopublication is far smaller; the limit is there so that an answer of
     * any size cannot be made to fill the memory.
     */
    public static final long MAX_RESPONSE_BYTES = 10_000_000;

    /**
     * Resolves host names for an HTTP client, refusing those with an address that is not
     * public. The client asks it for every connection it opens, so the hosts it is redirected
     * to are checked like the first one.
     */
    public static final DnsResolver DNS_RESOLVER = UrlGuard::resolvePublic;

    /**
     * Tells whether the restriction to public addresses is switched off, see
     * {@link #ALLOW_NON_PUBLIC_PROPERTY}.
     *
     * @return true if addresses that are not public may be fetched too
     */
    public static boolean nonPublicAddressesAllowed() {
        return Boolean.getBoolean(ALLOW_NON_PUBLIC_PROPERTY);
    }

    /**
     * Checks a URL that comes from data before it is fetched: it has to be an http(s) URL of
     * a host with a domain name, or with a public IP address. A name without a dot is refused,
     * as these are the names of the services on a program's own network.
     *
     * @param url the URL to check
     * @return the URL as a URI, to make the request with
     * @throws IOException if the URL must not be fetched
     */
    public static URI check(String url) throws IOException {
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException ex) {
            throw refused(url, "not a valid URL");
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            throw refused(url, "not an http(s) URL");
        }
        String host = uri.getHost();
        if (host == null || host.isEmpty()) {
            throw refused(url, "no host");
        }
        if (nonPublicAddressesAllowed()) {
            return uri;
        }
        if (host.startsWith("[") && host.endsWith("]")) {
            host = host.substring(1, host.length() - 1);
        }
        if (InetAddresses.isInetAddress(host)) {
            if (!isPublicAddress(InetAddresses.forString(host))) {
                throw refused(url, "not a public address" + HINT);
            }
        } else if (isSingleLabel(host)) {
            throw refused(url, "not a public host name" + HINT);
        }
        return uri;
    }

    private static final String HINT = " (see org.nanopub.UrlGuard)";

    private static IOException refused(String url, String reason) {
        return new IOException("Refused to fetch " + url + ": " + reason);
    }

    private static boolean isSingleLabel(String host) {
        String name = host.endsWith(".") ? host.substring(0, host.length() - 1) : host;
        return !name.contains(".");
    }

    private static InetAddress[] resolvePublic(String host) throws UnknownHostException {
        if (nonPublicAddressesAllowed()) {
            return SystemDefaultDnsResolver.INSTANCE.resolve(host);
        }
        if (!host.contains(":") && isSingleLabel(host)) {
            throw new UnknownHostException("Refused to connect to " + host + ": not a public host name" + HINT);
        }
        InetAddress[] addresses = SystemDefaultDnsResolver.INSTANCE.resolve(host);
        for (InetAddress address : addresses) {
            if (!isPublicAddress(address)) {
                throw new UnknownHostException("Refused to connect to " + host + ": not a public address" + HINT);
            }
        }
        return addresses;
    }

    /**
     * Tells whether an address is one on the public internet, as opposed to this machine, its
     * own or another private network, or a range set aside for some other purpose.
     *
     * @param address the address to check
     * @return true if the address is public
     */
    public static boolean isPublicAddress(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) {
            return false;
        }
        byte[] b = address.getAddress();
        if (address instanceof Inet4Address) {
            int first = b[0] & 0xff;
            int second = b[1] & 0xff;
            if (first == 0) return false;  // 0.0.0.0/8, "this network"
            if (first == 100 && second >= 64 && second <= 127) return false;  // 100.64.0.0/10, carrier-grade NAT
            if (first == 192 && second == 0 && (b[2] & 0xff) == 0) return false;  // 192.0.0.0/24, protocol assignments
            if (first == 198 && (second == 18 || second == 19)) return false;  // 198.18.0.0/15, benchmarking
            if (first >= 240) return false;  // 240.0.0.0/4, reserved, and broadcast
            return true;
        }
        if (address instanceof Inet6Address) {
            if ((b[0] & 0xfe) == 0xfc) return false;  // fc00::/7, unique local
            // The forms that carry an IPv4 address are as public as that address is.
            if (isAllZero(b, 0, 12)) return isPublicAddress(ipv4(b, 12));  // ::a.b.c.d, IPv4-compatible
            if (startsWith(b, 0x00, 0x64, 0xff, 0x9b) && isAllZero(b, 4, 12)) return isPublicAddress(ipv4(b, 12));  // 64:ff9b::/96, NAT64
            if (startsWith(b, 0x20, 0x02)) return isPublicAddress(ipv4(b, 2));  // 2002::/16, 6to4
        }
        return true;
    }

    private static boolean isAllZero(byte[] b, int from, int to) {
        for (int i = from; i < to; i++) {
            if (b[i] != 0) return false;
        }
        return true;
    }

    private static boolean startsWith(byte[] b, int... prefix) {
        for (int i = 0; i < prefix.length; i++) {
            if ((b[i] & 0xff) != prefix[i]) return false;
        }
        return true;
    }

    private static InetAddress ipv4(byte[] b, int offset) {
        try {
            return InetAddress.getByAddress(Arrays.copyOfRange(b, offset, offset + 4));
        } catch (UnknownHostException ex) {
            // Not reached: thrown only for an address of the wrong length.
            throw new IllegalStateException(ex);
        }
    }

    /**
     * Wraps the body of a response so that no more than {@link #MAX_RESPONSE_BYTES} are read
     * of it.
     *
     * @param in the stream to read from
     * @return a stream that fails once the limit is passed
     */
    public static InputStream limit(InputStream in) {
        return limit(in, MAX_RESPONSE_BYTES);
    }

    /**
     * Wraps a stream so that no more than a given number of bytes are read of it. Reading past
     * the limit fails with an {@link IOException}, so that what was read is not taken for the
     * whole content.
     *
     * @param in       the stream to read from
     * @param maxBytes the most bytes to accept
     * @return a stream that fails once the limit is passed
     */
    public static InputStream limit(InputStream in, long maxBytes) {
        return new LimitedInputStream(in, maxBytes);
    }

    private static final class LimitedInputStream extends FilterInputStream {

        private final long maxBytes;
        private long count;

        LimitedInputStream(InputStream in, long maxBytes) {
            super(in);
            this.maxBytes = maxBytes;
        }

        private void count(long n) throws IOException {
            if (n > 0) {
                count += n;
                if (count > maxBytes) {
                    throw new IOException("Response is larger than the " + maxBytes + " bytes accepted");
                }
            }
        }

        @Override
        public int read() throws IOException {
            int b = super.read();
            if (b != -1) count(1);
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = super.read(b, off, len);
            count(n);
            return n;
        }

        @Override
        public long skip(long n) throws IOException {
            long skipped = super.skip(n);
            count(skipped);
            return skipped;
        }

        @Override
        public boolean markSupported() {
            return false;
        }

    }

}
