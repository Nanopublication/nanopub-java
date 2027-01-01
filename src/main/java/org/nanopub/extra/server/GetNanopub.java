package org.nanopub.extra.server;

import com.beust.jcommander.ParameterException;
import net.trustyuri.ArtifactCode;
import net.trustyuri.rdf.RdfModule;
import org.apache.http.HttpResponse;
import org.apache.http.client.HttpClient;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.util.EntityUtils;
import org.eclipse.rdf4j.common.exception.RDF4JException;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.RDFHandlerException;
import org.eclipse.rdf4j.rio.Rio;
import org.nanopub.*;
import org.nanopub.trusty.TrustyNanopubUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.zip.GZIPOutputStream;

import static org.nanopub.extra.server.NanopubStatus.extractArtifactCode;

/**
 * Command line tool to retrieve nanopubs from the server.
 */
public class GetNanopub extends CliRunner {

    private static final Logger logger = LoggerFactory.getLogger(GetNanopub.class);

    @com.beust.jcommander.Parameter(description = "nanopub-uris-or-artifact-codes", required = true)
    private List<String> nanopubIds;

    @com.beust.jcommander.Parameter(names = "-f", description = "Format of the nanopub: trig, nq, trix, trig.gz, ...")
    private String format;

    @com.beust.jcommander.Parameter(names = "-o", description = "Output file")
    private File outputFile;

    @com.beust.jcommander.Parameter(names = "-e", description = "Write error messages from fetching nanopubs into this file (ignored otherwise)")
    private File errorFile;

    @com.beust.jcommander.Parameter(names = "-i", description = "Retrieve the index for the given index nanopub")
    private boolean getIndex;

    @com.beust.jcommander.Parameter(names = "-c", description = "Retrieve the content of the given index")
    private boolean getIndexContent;

    @com.beust.jcommander.Parameter(names = "--mongodb-host", description = "Directly contact single MongoDB instance instead of the network (e.g. 'localhost')")
    private String mongoDbHost;

    @com.beust.jcommander.Parameter(names = "--mongodb-port", description = "MongoDB port")
    private int mongoDbPort = 27017;

    @com.beust.jcommander.Parameter(names = "--mongodb-dbname", description = "MongoDB database name")
    private String mongoDbName = "nanopub-server";

    @com.beust.jcommander.Parameter(names = "--mongodb-user", description = "MongoDB user name")
    private String mongoDbUsername;

    @com.beust.jcommander.Parameter(names = "--mongodb-pw", description = "MongoDB password")
    private String mongoDbPassword;

    @com.beust.jcommander.Parameter(names = "-r", description = "Show a report in the end")
    private boolean showReport;

    @com.beust.jcommander.Parameter(names = "-l", description = "Use a local server, e.g. http://localhost:7880/")
    private String localServer;

    @com.beust.jcommander.Parameter(names = "-u", description = "Registry URL to retrieve from, instead of the default registries; can be given several times; not with -i or -c")
    private List<String> registryUrls = new ArrayList<>();

    @com.beust.jcommander.Parameter(names = "--test", description = "Retrieve from the test registry (" + PublishNanopub.TEST_SERVER_URL + ") instead of the default registries; asked after those of -u; not with -i or -c")
    private boolean testRegistry;

    @com.beust.jcommander.Parameter(names = "--simulate-unreliable-connection",
            description = "Simulate an unreliable connection for testing purposes")
    private boolean simUnrelConn;

    private int notRetrievedCount;

    /**
     * Main method to run the GetNanopub command line tool.
     * Exits with status 1 if any requested nanopub, or any nanopub of a
     * requested index, could not be retrieved.
     *
     * @param args Command line arguments
     */
    public static void main(String[] args) {
        try {
            GetNanopub obj = CliRunner.initJc(new GetNanopub(), args);
            simulateUnreliableConnection = obj.simUnrelConn;
            if ((!obj.registryUrls.isEmpty() || obj.testRegistry) && (obj.getIndex || obj.getIndexContent || obj.mongoDbHost != null)) {
                // An index is fetched from all registries at once, and that list is cached.
                System.err.println("The options -u and --test cannot be combined with -i, -c or --mongodb-host");
                System.exit(1);
            }
            obj.run();
            int exitStatus = obj.exitStatus();
            if (exitStatus != 0) {
                System.exit(exitStatus);
            }
        } catch (ParameterException ex) {
            System.exit(1);
        } catch (Exception ex) {
            ex.printStackTrace();
            System.exit(1);
        }
    }

    private static boolean simulateUnreliableConnection = false;

    /**
     * Get a nanopub from the server using its URI or artifact code.
     * <p>
     * The registries are asked in turn. Those that answer {@code 429 Too Many Requests} are asked
     * again after a wait, which can make this take up to about 10 seconds longer when the
     * registries are busy.
     *
     * @param uriOrArtifactCode the URI or artifact code of the nanopub
     * @return the Nanopub object, or null if not found
     */
    public static Nanopub get(String uriOrArtifactCode) {
        return get(uriOrArtifactCode, NanopubUtils.getHttpClient());
    }

    /**
     * Get a nanopub from the server using its URI or artifact code with a specified HttpClient.
     *
     * @param uriOrArtifactCode the URI or artifact code of the nanopub
     * @param httpClient        the HttpClient to use for the request
     * @return the Nanopub object, or null if not found
     */
    public static Nanopub get(String uriOrArtifactCode, HttpClient httpClient) {
        return getWithIterator(uriOrArtifactCode, new ServerIterator(), httpClient);
    }

    /**
     * Get a nanopub using an explicit seed list of registry URLs, bypassing the
     * default registry-discovery path. The seed list is used directly by a
     * fresh {@link ServerIterator}, which still crawls outward to find more
     * registries. Intended for callers that need to break out of registry
     * discovery (e.g. {@link org.nanopub.extra.services.ServiceLookup}).
     *
     * @param uriOrArtifactCode the URI or artifact code of the nanopub
     * @param seedServers       the seed registry URLs
     * @return the Nanopub object, or null if not found
     */
    public static Nanopub get(String uriOrArtifactCode, List<String> seedServers) {
        return getWithIterator(uriOrArtifactCode, new ServerIterator(seedServers), NanopubUtils.getHttpClient());
    }

    /**
     * How often the registries that answered {@code 429 Too Many Requests} are asked again for a
     * nanopublication before it counts as not retrieved. The public registries allow 10 requests
     * per second per IP address, so a wait of a second or two is usually enough.
     */
    private static final int MAX_RETRY_ROUNDS = 3;

    /**
     * Upper bound on the time spent waiting for one nanopublication. A lookup is often made while
     * someone waits for a page, so a {@code Retry-After} that asks for longer than is left of this
     * is not waited for.
     */
    private static final long MAX_TOTAL_WAIT_MILLIS = 10000;

    /**
     * HTTP status 429 (Too Many Requests), which {@link org.apache.http.HttpStatus} lacks.
     */
    private static final int SC_TOO_MANY_REQUESTS = 429;

    /**
     * Spends the wait before the registries are asked again. Tests replace it, so that they need
     * not spend the time.
     */
    static Sleeper sleeper = Thread::sleep;

    /**
     * Waits for the given number of milliseconds.
     */
    interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    /**
     * Asks the registries in turn for a nanopublication. A registry that answers
     * {@code 429 Too Many Requests} is only saying "not now", so once the others have been asked,
     * the ones that did are asked again after a wait: the longest time their {@code Retry-After}
     * headers give, or otherwise 1, 2 and then 4 seconds, for at most three rounds and 10 seconds
     * in all. Any other failure moves on to the next registry for good, as a registry that does
     * not have the nanopublication would not have it a moment later either.
     */
    static Nanopub getWithIterator(String uriOrArtifactCode, Iterator<RegistryInfo> registries, HttpClient httpClient) {
        ArtifactCode ac = getArtifactCode(uriOrArtifactCode);
        if (!ac.getModule().getModuleId().equals(RdfModule.MODULE_ID)) {
            throw new IllegalArgumentException("Not a trusty URI of type " + RdfModule.MODULE_ID);
        }
        Refusals refusals = new Refusals();
        Nanopub np = getFromRegistries(ac, registries, httpClient, refusals);
        long waited = 0;
        for (int round = 1; np == null && !refusals.registries.isEmpty() && round <= MAX_RETRY_ROUNDS; round++) {
            long wait = refusals.waitMillis(round);
            if (waited + wait > MAX_TOTAL_WAIT_MILLIS) {
                break;
            }
            logger.debug("{} registr{} answered 429 Too Many Requests for {}; asking again in {} ms (round {} of {})",
                    refusals.registries.size(), refusals.registries.size() == 1 ? "y" : "ies", ac, wait, round, MAX_RETRY_ROUNDS);
            try {
                sleeper.sleep(wait);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                break;
            }
            waited += wait;
            List<RegistryInfo> again = refusals.registries;
            refusals = new Refusals();
            np = getFromRegistries(ac, again.iterator(), httpClient, refusals);
        }
        if (np == null) {
            if (refusals.registries.isEmpty()) {
                logger.warn("Could not get {} from any of the available registries", ac);
            } else {
                logger.warn("Could not get {} from any of the available registries; {} of them still answered 429 Too Many Requests",
                        ac, refusals.registries.size());
            }
        }
        return np;
    }

    private static Nanopub getFromRegistries(ArtifactCode ac, Iterator<RegistryInfo> registries, HttpClient httpClient, Refusals refusals) {
        while (registries.hasNext()) {
            RegistryInfo registryInfo = registries.next();
            try {
                Nanopub np = get(ac.toString(), registryInfo, httpClient);
                if (np != null) {
                    return np;
                }
            } catch (TooManyRequestsException ex) {
                logger.debug("Registry {} answered 429 Too Many Requests for {}", registryInfo.getUrl(), ac);
                refusals.add(registryInfo, ex.retryAfterSeconds);
            } catch (IOException | MalformedNanopubException | RDF4JException ex) {
                logger.debug("Could not get {} from registry {}; trying the next one", ac, registryInfo.getUrl(), ex);
            }
        }
        return null;
    }

    /**
     * The registries that answered {@code 429 Too Many Requests} in one round, and the longest
     * wait one of them asked for with a {@code Retry-After} header.
     */
    private static final class Refusals {

        private final List<RegistryInfo> registries = new ArrayList<>();
        private boolean anyWithoutRetryAfter;
        private Integer longestRetryAfterSeconds;

        void add(RegistryInfo registryInfo, Integer retryAfterSeconds) {
            registries.add(registryInfo);
            if (retryAfterSeconds == null) {
                anyWithoutRetryAfter = true;
            } else if (longestRetryAfterSeconds == null || retryAfterSeconds > longestRetryAfterSeconds) {
                longestRetryAfterSeconds = retryAfterSeconds;
            }
        }

        /**
         * The wait before the given round, long enough for each of the registries: none of them
         * is asked again before the time it gave.
         */
        long waitMillis(int round) {
            long backoff = 1000L << (round - 1);
            if (longestRetryAfterSeconds == null) {
                return backoff;
            }
            long asked = longestRetryAfterSeconds * 1000L;
            return anyWithoutRetryAfter ? Math.max(asked, backoff) : asked;
        }

    }

    /**
     * A registry answered {@code 429 Too Many Requests}.
     */
    private static final class TooManyRequestsException extends IOException {

        private final Integer retryAfterSeconds;

        TooManyRequestsException(String message, Integer retryAfterSeconds) {
            super(message);
            this.retryAfterSeconds = retryAfterSeconds;
        }

    }

    /**
     * Get a nanopub from the database using its URI or artifact code.
     *
     * @param uriOrArtifactCode the URI or artifact code of the nanopub
     * @param db                the NanopubDb instance to use
     * @return the Nanopub object, or null if not found
     */
    public static Nanopub get(String uriOrArtifactCode, NanopubDb db) {
        ArtifactCode ac = getArtifactCode(uriOrArtifactCode);
        if (!ac.getModule().getModuleId().equals(RdfModule.MODULE_ID)) {
            throw new IllegalArgumentException("Not a trusty URI of type " + RdfModule.MODULE_ID);
        }
        return db.getNanopub(ac.toString());
    }

    /**
     * Get a nanopub from the server using its artifact code and registry information.
     *
     * @param artifactCode the artifact code of the nanopub
     * @param registryInfo the RegistryInfo object containing server details
     * @return the Nanopub object
     * @throws java.io.IOException                               if an I/O error occurs
     * @throws org.eclipse.rdf4j.common.exception.RDF4JException if an RDF4J error occurs
     * @throws org.nanopub.MalformedNanopubException             if the nanopub is malformed
     */
    public static Nanopub get(String artifactCode, RegistryInfo registryInfo)
            throws IOException, RDF4JException, MalformedNanopubException {
        return get(artifactCode, registryInfo, NanopubUtils.getHttpClient());
    }

    /**
     * Get a nanopub from the server using its artifact code and registry information with a specified HttpClient.
     *
     * @param artifactCode the artifact code of the nanopub
     * @param registryInfo the RegistryInfo object containing server details
     * @param httpClient   the HttpClient to use for the request
     * @return the Nanopub object
     * @throws java.io.IOException                               if an I/O error occurs
     * @throws org.eclipse.rdf4j.common.exception.RDF4JException if an RDF4J error occurs
     * @throws org.nanopub.MalformedNanopubException             if the nanopub is malformed
     */
    public static Nanopub get(String artifactCode, RegistryInfo registryInfo, HttpClient httpClient)
            throws IOException, RDF4JException, MalformedNanopubException {
        HttpGet get = null;
        try {
            get = new HttpGet(registryInfo.getCollectionUrl() + artifactCode);
        } catch (IllegalArgumentException ex) {
            throw new IOException("invalid URL: " + registryInfo.getCollectionUrl() + artifactCode);
        }
        get.setHeader("Accept", "application/trig");
        InputStream in = null;
        try {
            HttpResponse resp = httpClient.execute(get);
            if (!wasSuccessful(resp)) {
                EntityUtils.consumeQuietly(resp.getEntity());
                if (resp.getStatusLine().getStatusCode() == SC_TOO_MANY_REQUESTS) {
                    throw new TooManyRequestsException(resp.getStatusLine().toString(), PublishNanopub.retryAfterSeconds(resp));
                }
                throw new IOException(resp.getStatusLine().toString());
            }
            if (!NanopubServerUtils.isReadyRegistryStatus(resp)) {
                org.apache.http.Header h = resp.getFirstHeader(NanopubServerUtils.REGISTRY_STATUS_HEADER);
                String status = h == null ? "missing" : h.getValue();
                NanopubServerUtils.evictRegistry(registryInfo.getUrl(), "status " + status);
                EntityUtils.consumeQuietly(resp.getEntity());
                throw new IOException("Nanopub Registry not ready (status=" + status + "): " + registryInfo.getUrl());
            }
            in = UrlGuard.limit(resp.getEntity().getContent());
            if (simulateUnreliableConnection) {
                in = new UnreliableInputStream(in);
            }
            Nanopub nanopub = new NanopubImpl(in, RDFFormat.TRIG);
            if (!TrustyNanopubUtils.isValidTrustyNanopub(nanopub)) {
                throw new MalformedNanopubException("Nanopub is not trusty");
            }
            return nanopub;
        } finally {
            if (in != null) {
                in.close();
            }
        }
    }

    /**
     * Extract the artifact code from a URI or artifact code string.
     *
     * @param uriOrArtifactCode the URI or artifact code of the nanopub
     * @return the artifact code
     */
    public static ArtifactCode getArtifactCode(String uriOrArtifactCode) {
        return extractArtifactCode(uriOrArtifactCode);
    }

    private OutputStream outputStream = System.out;
    private PrintStream errorStream = null;
    private int count;
    private List<Exception> exceptions;
    private NanopubDb db = null;

    private RDFFormat rdfFormat;

    /**
     * Default constructor for GetNanopub.
     * Initializes the command line parameters and prepares for execution.
     */
    public GetNanopub() {
    }

    /**
     * Runs the GetNanopub command line tool.
     *
     * @throws java.io.IOException                       if an I/O error occurs
     * @throws org.eclipse.rdf4j.rio.RDFHandlerException if an error occurs while handling RDF data
     * @throws org.nanopub.MalformedNanopubException     if the nanopub is malformed
     */
    protected void run() throws IOException, RDFHandlerException, MalformedNanopubException {
        if (testRegistry && !registryUrls.contains(PublishNanopub.TEST_SERVER_URL)) {
            registryUrls.add(PublishNanopub.TEST_SERVER_URL);
        }
        if (showReport) {
            exceptions = new ArrayList<>();
        }
        if (outputFile == null) {
            if (format == null) {
                format = "trig";
            }
            rdfFormat = Rio.getParserFormatForFileName("file." + format).orElse(RDFFormat.TRIG);
        } else {
            rdfFormat = Rio.getParserFormatForFileName(outputFile.getName()).orElse(RDFFormat.TRIG);
            if (outputFile.getName().endsWith(".gz")) {
                outputStream = new GZIPOutputStream(new FileOutputStream(outputFile));
            } else {
                outputStream = new FileOutputStream(outputFile);
            }
        }
        if (errorFile != null) {
            errorStream = new PrintStream(errorFile);
        }
        if (mongoDbHost != null) {
            db = new NanopubDb(mongoDbHost, mongoDbPort, mongoDbName, mongoDbUsername, mongoDbPassword);
        }
        FetchIndex fetchIndex = null;
        try {
            for (String nanopubId : nanopubIds) {
                if (getIndex || getIndexContent) {
                    if (db == null) {
                        fetchIndex = new FetchIndex(nanopubId, outputStream, rdfFormat, getIndex, getIndexContent, localServer);
                    } else {
                        fetchIndex = new FetchIndexFromDb(nanopubId, db, outputStream, rdfFormat, getIndex, getIndexContent);
                    }
                    fetchIndex.setProgressListener(new FetchIndex.Listener() {

                        @Override
                        public void progress(int count) {
                            System.err.print(count + " nanopubs...\r");
                        }

                        @Override
                        public void exceptionHappened(Exception ex, RegistryInfo r, ArtifactCode artifactCode) {
                            if (showReport) {
                                exceptions.add(ex);
                            }
                            if (errorStream != null) {
                                String exString = ex.toString().replaceAll("\\n", "\\\\n");
                                errorStream.println(r + " " + artifactCode + " " + exString);
                            }
                        }

                    });
                    fetchIndex.run();
                    count = fetchIndex.getNanopubCount();
                    reportIndexNanopubsNotRetrieved(nanopubId, fetchIndex.getFailedCount());
                } else {
                    Nanopub np;
                    if (!registryUrls.isEmpty()) {
                        np = get(nanopubId, registryUrls);
                    } else if (db == null) {
                        np = get(nanopubId);
                    } else {
                        np = get(nanopubId, db);
                    }
                    outputNanopub(nanopubId, np);
                }
            }
            if (outputStream != null && outputStream != System.out) {
                System.err.println(count + " nanopubs retrieved and saved in " + outputFile);
            }
        } finally {
            if (outputStream != System.out) {
                outputStream.close();
            }
            if (errorStream != null) {
                errorStream.close();
            }
        }
        if (showReport && fetchIndex != null) {
            System.err.println("Number of retries: " + exceptions.size());
            System.err.println("Used servers:");
            List<RegistryInfo> usedServers = fetchIndex.getRegistries();
            final FetchIndex fi = fetchIndex;
            usedServers.sort((o1, o2) -> fi.getServerUsage(o2) - fi.getServerUsage(o1));
            int usedServerCount = 0;
            for (RegistryInfo si : usedServers) {
                if (fetchIndex.getServerUsage(si) > 0) {
                    usedServerCount++;
                }
                System.err.format("%8d %s%n", fetchIndex.getServerUsage(si), si.getUrl());
            }
            System.err.format("Number of servers used: " + usedServerCount);
        }
    }

    /**
     * Returns the process exit status for the last run: 0 if every requested
     * nanopub was retrieved, 1 otherwise.
     *
     * @return 0 if all requested nanopubs were retrieved, 1 otherwise
     */
    int exitStatus() {
        return notRetrievedCount == 0 ? 0 : 1;
    }

    /**
     * Reports and counts the nanopubs of an index that could not be fetched
     * from any registry.
     *
     * @param indexId     the index the nanopubs belong to
     * @param failedCount the number of nanopubs that could not be fetched
     */
    private void reportIndexNanopubsNotRetrieved(String indexId, int failedCount) {
        if (failedCount == 0) {
            return;
        }
        System.err.println("NOT RETRIEVED: " + failedCount + " nanopub" + (failedCount != 1 ? "s" : "")
                           + " of index " + indexId + " could not be fetched from any registry");
        notRetrievedCount += failedCount;
    }

    private void outputNanopub(String nanopubId, Nanopub np) throws RDFHandlerException {
        if (np == null) {
            System.err.println("NOT FOUND: " + nanopubId);
            notRetrievedCount++;
            return;
        }
        count++;
        if (outputStream == System.out) {
            NanopubUtils.writeToStream(np, System.out, rdfFormat);
            System.out.print("\n\n");
        } else {
            NanopubUtils.writeToStream(np, outputStream, rdfFormat);
            if (count % 100 == 0) {
                System.err.print(count + " nanopubs...\r");
            }
        }
    }

    private static boolean wasSuccessful(HttpResponse resp) {
        int c = resp.getStatusLine().getStatusCode();
        return c >= 200 && c < 300;
    }

}
