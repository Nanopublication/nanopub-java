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

    @com.beust.jcommander.Parameter(names = "--import-space", description = "The space whose short names can be used for queries, such as find-things: its IRI, or its path after " + ShortNames.SPACES_NAMESPACE + ". The profile can give a default as import_space")
    private String importSpace;

    @com.beust.jcommander.Parameter(names = "--names-of", description = "Print the short names that a space gives to queries instead of running one: the IRI of the space, or its path after " + ShortNames.SPACES_NAMESPACE)
    private String namesOf;

    @com.beust.jcommander.Parameter(names = "-p", description = "Parameters in the form: key1=val1 ke2=val2 ...")
    private List<String> params;

    @com.beust.jcommander.Parameter(names = "--test", description = "Ask the test query service (" + QueryCall.TEST_INSTANCE_URL + ") instead of the default ones")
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
        } catch (Exception ex) {
            ex.printStackTrace();
            System.exit(1);
        }
    }

    /**
     * Runs the query once and prints what comes back: a table as CSV, as it arrives, and RDF from
     * a CONSTRUCT query as Turtle.
     */
    private void run() throws FailedApiCallException, APINotReachableException, NotEnoughAPIInstancesException, ShortNames.NotResolvedException {
        if (testInstance) {
            // The property takes precedence over the environment variable and over discovery.
            // It holds for the lookup of a short name too.
            System.setProperty(QueryCall.QUERY_INSTANCES_PROPERTY, QueryCall.TEST_INSTANCE_URL);
        }
        if (namesOf != null) {
            if (queryId != null) throw new ShortNames.NotResolvedException("--names-of lists the short names of a space and runs no query: leave out '" + queryId + "'");
            printNamesOf();
            return;
        }
        if (queryId == null) throw new ShortNames.NotResolvedException("No query is given: give the ID of a query, or a short name with --import-space");
        Multimap<String, String> paramMap = prepareParamsMap(params);
        QueryRef queryRef = new QueryRef(resolveQueryId(), paramMap);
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

    /**
     * Returns the ID of the query to run: the one that was given, or the one that the given
     * short name stands for in the imported space.
     */
    private String resolveQueryId() throws ShortNames.NotResolvedException {
        if (!ShortNames.isName(queryId)) return queryId;
        String space = importSpace != null && !importSpace.isBlank() ? importSpace : new NanopubProfile(NanopubProfile.IMPLICIT_PROFILE_FILE_NAME).getImportSpace();
        if (space == null || space.isBlank()) {
            throw new ShortNames.NotResolvedException("The query '" + queryId + "' is a short name, and no space is given to look it up in:"
                    + " give --import-space, or name the query by its ID");
        }
        String spaceIri = ShortNames.getSpaceIri(space);
        String id = QueryNames.resolve(spaceIri, queryId, NAMES);
        // The answer goes to standard output, so this does not get into it.
        System.err.println("Query '" + queryId + "' of the space <" + spaceIri + ">: " + id);
        return id;
    }

    private void printNamesOf() throws ShortNames.NotResolvedException {
        String spaceIri = ShortNames.getSpaceIri(namesOf);
        List<ShortNames.Entry> entries = QueryNames.list(spaceIri, null, NAMES);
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
