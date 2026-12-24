package org.nanopub.extra.services;

import com.beust.jcommander.ParameterException;
import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;
import com.opencsv.CSVWriterBuilder;
import com.opencsv.ICSVWriter;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.Rio;
import org.nanopub.CliRunner;
import org.nanopub.NanopubProfile;

import java.io.PrintWriter;
import java.util.List;
import java.util.function.Function;

/**
 * RunQuery is a command-line utility to execute a query against the Nanopub service.
 */
public class RunQuery extends CliRunner {

    @com.beust.jcommander.Parameter(description = "query-id, or with --import-space the short name that the space gives to a query")
    private String queryId;

    @com.beust.jcommander.Parameter(names = "--import-space", description = "The space whose short names can be used for queries, such as find-things: its IRI, or its path after " + ShortNames.SPACES_NAMESPACE + ". The profile can give a default as import_space. A query that is named this way and requires a parameter 'space' gets this space for it, unless -p gives one")
    private String importSpace;

    @com.beust.jcommander.Parameter(names = "--names-of", description = "Print the short names that a space gives to queries instead of running one: the IRI of the space, or its path after " + ShortNames.SPACES_NAMESPACE)
    private String namesOf;

    @com.beust.jcommander.Parameter(names = "-p", description = "Parameters in the form: key1=val1 ke2=val2 ...")
    private List<String> params;

    @com.beust.jcommander.Parameter(names = "-v", description = "Verbose: say on standard error which query a short name stands for, and which space is used for the parameter 'space'")
    private boolean verbose;

    @com.beust.jcommander.Parameter(names = "--test", description = "Ask the test query service (" + QueryCall.TEST_INSTANCE_URL + ") instead of the default ones. A short name that the test query service does not know is looked up on the default ones")
    private boolean testInstance;

    /**
     * Main method to run the query service.
     *
     * @param args Command line arguments where the first argument is the query ID
     */
    public static void main(String[] args) {
        try {
            RunQuery obj = CliRunner.initJc(new RunQuery(), args);
            obj.run();
        } catch (ParameterException ex) {
            System.exit(1);
        } catch (ShortNames.NotResolvedException ex) {
            System.err.println(ex.getMessage());
            System.exit(1);
        } catch (MissingParameterException ex) {
            System.err.println(describe(ex));
            System.exit(1);
        } catch (Exception ex) {
            ex.printStackTrace();
            System.exit(1);
        }
    }

    /**
     * Runs the query once and prints what comes back: a table as CSV, as it arrives, and RDF from
     * a CONSTRUCT query as Turtle.
     */
    void run() throws FailedApiCallException, APINotReachableException, NotEnoughAPIInstancesException, ShortNames.NotResolvedException, MissingParameterException {
        if (testInstance) {
            // The property takes precedence over the environment variable and over discovery.
            // It holds for the lookup of a short name too, which goes to the default query
            // services only if the test query service does not know the name (see names).
            String before = System.getProperty(QueryCall.QUERY_INSTANCES_PROPERTY);
            defaultInstances = QueryCall.TEST_INSTANCE_URL.equals(before) ? null : before;
            System.setProperty(QueryCall.QUERY_INSTANCES_PROPERTY, QueryCall.TEST_INSTANCE_URL);
        }
        if (namesOf != null) {
            if (queryId != null) throw new ShortNames.NotResolvedException("--names-of lists the short names of a space and runs no query: leave out '" + queryId + "'");
            printNamesOf();
            return;
        }
        if (queryId == null) throw new ShortNames.NotResolvedException("No query is given: give the ID of a query, or a short name with --import-space");
        Multimap<String, String> paramMap = prepareParamsMap(params);
        // The space is needed only for a short name: a query that is given by its ID is run as it is.
        String spaceIri = ShortNames.isName(queryId) ? getImportSpaceIri() : null;
        QueryRequest request = new QueryRequest(queryId).setImportSpace(spaceIri);
        request.getParams().putAll(paramMap);
        QueryRef queryRef;
        try {
            queryRef = request.prepare(this::names, templateLoader);
        } catch (MissingParameterException ex) {
            if (verbose && spaceIri != null) System.err.println("Query '" + queryId + "' of the space <" + spaceIri + ">: " + ex.getQueryId());
            throw ex;
        }
        if (verbose && spaceIri != null) {
            // The answer goes to standard output, so this does not get into it.
            System.err.println("Query '" + queryId + "' of the space <" + spaceIri + ">: " + queryRef.getQueryId());
            if (!paramMap.containsKey(QueryRequest.SPACE_PARAM) && queryRef.getParams().containsKey(QueryRequest.SPACE_PARAM)) {
                System.err.println("Parameter '" + QueryRequest.SPACE_PARAM + "' is not given: the imported space <" + spaceIri + "> is used");
            }
        }
        PrintWriter out = new PrintWriter(System.out);
        ICSVWriter csv = new CSVWriterBuilder(out).withSeparator(',').build();
        new QueryAccess() {

            @Override
            protected void processHeader(String[] line) {
                csv.writeNext(line);
            }

            @Override
            protected void processLine(String[] line) {
                csv.writeNext(line);
            }

            @Override
            protected void processRdfContent(Model model) {
                Rio.write(model, System.out, RDFFormat.TURTLE);
            }

        }.call(queryRef);
        csv.flushQuietly();
    }

    // The names are looked up as the latest version of a template is: by a query, and a
    // lookup that fails says why. No nanopublication is needed for it.
    private static final Function<QueryRef, ApiResponse> NAMES = GovernedVersions.lookups(npId -> null)::query;

    // With --test: the value that the property for the query services had before, or null if
    // it had none. The default query services are those that this value names, or else those
    // of the environment variable or of discovery.
    private String defaultInstances;

    /**
     * Answers the query for the short names of a space. With {@code --test}, the test query
     * service is asked first. If it knows no such name, the default query services are asked:
     * a space is often defined on the live network only, also if its queries are run over
     * the nanopublications of the test network. The query itself is run on the test query
     * service in both cases.
     */
    private ApiResponse names(QueryRef ref) {
        ApiResponse response = NAMES.apply(ref);
        if (!testInstance || (response != null && !response.getData().isEmpty())) return response;
        if (verbose) {
            String space = String.join(", ", ref.getParams().get("space"));
            String name = String.join(", ", ref.getParams().get("name"));
            System.err.println("The test query service knows no short name" + (name.isEmpty() ? "s" : " '" + name + "'")
                    + " of the space <" + space + ">: the default query services are asked");
        }
        try {
            if (defaultInstances == null) {
                System.clearProperty(QueryCall.QUERY_INSTANCES_PROPERTY);
            } else {
                System.setProperty(QueryCall.QUERY_INSTANCES_PROPERTY, defaultInstances);
            }
            return NAMES.apply(ref);
        } finally {
            System.setProperty(QueryCall.QUERY_INSTANCES_PROPERTY, QueryCall.TEST_INSTANCE_URL);
        }
    }

    // What says which parameters a query has. It gives null for a query that cannot be
    // retrieved, and the parameters are then sent as given.
    static Function<String, QueryTemplate> templateLoader = RunQuery::loadTemplate;

    private static QueryTemplate loadTemplate(String queryId) {
        try {
            return new QueryTemplate(queryId);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /**
     * Says which required parameters have no value, and how to give them on the command line.
     *
     * @param ex what {@link QueryRequest} found missing
     * @return the message for the user of the command
     */
    static String describe(MissingParameterException ex) {
        List<String> missing = ex.getMissingParams();
        return "The query " + ex.getQueryId() + " requires "
                + (missing.size() == 1 ? "the parameter '" + missing.getFirst() + "'" : "the parameters '" + String.join("', '", missing) + "'")
                + ": give " + (missing.size() == 1 ? "it" : "each") + " as -p " + missing.getFirst() + "=..."
                + "\nParameters of the query: " + ex.getParamsDescription();
    }

    /**
     * Returns the IRI of the space in which the short name of the query is looked up: the one
     * of the option, or else the one of the profile.
     */
    private String getImportSpaceIri() throws ShortNames.NotResolvedException {
        String space = importSpace != null && !importSpace.isBlank() ? importSpace : new NanopubProfile(NanopubProfile.IMPLICIT_PROFILE_FILE_NAME).getImportSpace();
        if (space == null || space.isBlank()) {
            throw new ShortNames.NotResolvedException("The query '" + queryId + "' is a short name, and no space is given to look it up in:"
                    + " give --import-space, or name the query by its ID");
        }
        return ShortNames.getSpaceIri(space);
    }

    private void printNamesOf() throws ShortNames.NotResolvedException {
        String spaceIri = ShortNames.getSpaceIri(namesOf);
        List<ShortNames.Entry> entries = QueryNames.list(spaceIri, null, this::names);
        if (entries.isEmpty()) {
            System.out.println("The space <" + spaceIri + "> gives no short names to queries.");
            return;
        }
        int width = entries.stream().mapToInt(entry -> entry.name().length()).max().orElse(0);
        System.out.println("Short names of the space <" + spaceIri + ">:");
        for (ShortNames.Entry entry : entries) {
            System.out.println("  " + entry.name() + " ".repeat(width - entry.name().length()) + "  <" + entry.target() + ">"
                    + (entry.source() == null || entry.source().isBlank() ? "" : "  (" + entry.source() + ")"));
        }
    }

    Multimap<String, String> prepareParamsMap(List<String> params) {
        Multimap<String, String> paramMap = ArrayListMultimap.create();
        if (params != null) {
            for (String p : params) {
                int i = p.indexOf('=');
                String name = p.substring(0, i);
                String value = p.substring(i + 1);
                paramMap.put(name, value);
            }
        }
        return paramMap;
    }

}
