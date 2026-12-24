package org.nanopub.extra.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import org.apache.http.HttpResponse;
import org.apache.http.HttpVersion;
import org.apache.http.entity.StringEntity;
import org.apache.http.message.BasicHttpResponse;
import org.apache.http.message.BasicStatusLine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;

public class RunQueryTest {

    private Function<String, QueryTemplate> loaderBefore;

    // No test retrieves a query from the network. A query is unknown unless a test says which
    // parameters it has.
    @BeforeEach
    void useNoNetworkForTheParametersOfAQuery() {
        loaderBefore = RunQuery.templateLoader;
        RunQuery.templateLoader = id -> null;
    }

    @AfterEach
    void restoreTheLoader() {
        RunQuery.templateLoader = loaderBefore;
    }

    @Test
    void noParametersTest() {
        RunQuery rq = new RunQuery();
        assertTrue(rq.prepareParamsMap(null).isEmpty());
    }

    @Test
    void oneParameterTest() {
        RunQuery rq = new RunQuery();
        List<String> param = List.of("a=1");
        Multimap<String, String> res = rq.prepareParamsMap(param);
        assertEquals(res.size(), 1);
        assertEquals(res.get("a").iterator().next(), "1");
    }

    @Test
    void twoParametersTest() {
        RunQuery rq = new RunQuery();
        List<String> param = Arrays.asList("a=1", "b=2");
        Multimap<String, String> res = rq.prepareParamsMap(param);
        assertEquals(res.size(), 2);
        assertEquals(res.get("a").iterator().next(), "1");
        assertEquals(res.get("b").iterator().next(), "2");
    }

    private static final String QUERY_ID = "RAcjK5MtLviwMCuVwkRIknLxOJj0qZwMCPoZn1TCd5Occ/test-query";

    private static String captureStandardOutput(Runnable action) {
        java.io.PrintStream originalOut = System.out;
        java.io.ByteArrayOutputStream captured = new java.io.ByteArrayOutputStream();
        try {
            System.setOut(new java.io.PrintStream(captured, true, java.nio.charset.StandardCharsets.UTF_8));
            action.run();
        } finally {
            System.setOut(originalOut);
        }
        return captured.toString(java.nio.charset.StandardCharsets.UTF_8);
    }

    /**
     * An answer from a query server with the given content type and body.
     */
    private static HttpResponse answer(String contentType, String body) {
        BasicHttpResponse response = new BasicHttpResponse(new BasicStatusLine(HttpVersion.HTTP_1_1, 200, "OK"));
        response.setHeader("Content-Type", contentType);
        response.setEntity(new StringEntity(body, StandardCharsets.UTF_8));
        return response;
    }

    @Test
    void mainPrintsATabularResponseAsCsv() {
        try (MockedStatic<QueryCall> queryCall = Mockito.mockStatic(QueryCall.class)) {
            queryCall.when(() -> QueryCall.run(Mockito.any(QueryRef.class)))
                    .thenReturn(answer("text/csv; charset=utf-8", "np,label\nhttps://example.org/np1,Label 1\n"));

            String printed = captureStandardOutput(() -> RunQuery.main(new String[]{QUERY_ID}));

            assertEquals("\"np\",\"label\"\n\"https://example.org/np1\",\"Label 1\"\n", printed);
            queryCall.verify(() -> QueryCall.run(Mockito.any(QueryRef.class)), Mockito.times(1));
        }
    }

    @Test
    void mainPrintsAnRdfResponseAsTurtle() {
        try (MockedStatic<QueryCall> queryCall = Mockito.mockStatic(QueryCall.class)) {
            queryCall.when(() -> QueryCall.run(Mockito.any(QueryRef.class)))
                    .thenReturn(answer("text/turtle", "<https://example.org/s> <https://example.org/p> <https://example.org/o> .\n"));

            String printed = captureStandardOutput(() -> RunQuery.main(new String[]{QUERY_ID}));

            assertTrue(printed.contains("<https://example.org/s> <https://example.org/p> <https://example.org/o>"), printed);
            queryCall.verify(() -> QueryCall.run(Mockito.any(QueryRef.class)), Mockito.times(1));
        }
    }

    @Test
    void mainPassesTheGivenParametersOn() {
        try (MockedStatic<QueryCall> queryCall = Mockito.mockStatic(QueryCall.class)) {
            queryCall.when(() -> QueryCall.run(Mockito.any(QueryRef.class))).thenReturn(answer("text/csv", "a\n"));

            captureStandardOutput(() -> RunQuery.main(new String[]{"-p", "a=1", QUERY_ID}));

            queryCall.verify(() -> QueryCall.run(Mockito.argThat(ref ->
                    "1".equals(ref.getParams().get("a").iterator().next()))));
        }
    }

    @Test
    void mainAsksTheTestInstanceWithTheTestOption() {
        String before = System.getProperty(QueryCall.QUERY_INSTANCES_PROPERTY);
        try (MockedStatic<QueryCall> queryCall = Mockito.mockStatic(QueryCall.class)) {
            System.clearProperty(QueryCall.QUERY_INSTANCES_PROPERTY);
            queryCall.when(() -> QueryCall.run(Mockito.any(QueryRef.class))).thenReturn(answer("text/csv", "a\n"));

            captureStandardOutput(() -> RunQuery.main(new String[]{QUERY_ID}));
            assertEquals(null, System.getProperty(QueryCall.QUERY_INSTANCES_PROPERTY));

            captureStandardOutput(() -> RunQuery.main(new String[]{"--test", QUERY_ID}));
            assertEquals(QueryCall.TEST_INSTANCE_URL, System.getProperty(QueryCall.QUERY_INSTANCES_PROPERTY));
        } finally {
            if (before == null) {
                System.clearProperty(QueryCall.QUERY_INSTANCES_PROPERTY);
            } else {
                System.setProperty(QueryCall.QUERY_INSTANCES_PROPERTY, before);
            }
        }
    }

    // ---------- short names ----------

    private static final String SPACE = "https://w3id.org/spaces/example";
    private static final String NAMES_HEADER = "name,query,source,np,date\n";
    private static final String NAME_ROW = "test-query,https://w3id.org/np/" + QUERY_ID + ",pinned,https://w3id.org/np/RA0000000000000000000000000000000000000000009,2026-01-01T00:00:00Z\n";

    private static boolean isNamesQuery(QueryRef ref) {
        return ref != null && QueryNames.GET_NAMED_QUERIES_OF_SPACE.equals(ref.getQueryId());
    }

    @Test
    void mainRunsTheQueryThatAShortNameStandsFor() {
        try (MockedStatic<QueryCall> queryCall = Mockito.mockStatic(QueryCall.class)) {
            queryCall.when(() -> QueryCall.run(Mockito.argThat(RunQueryTest::isNamesQuery)))
                    .thenAnswer(call -> answer("text/csv", NAMES_HEADER + NAME_ROW));
            queryCall.when(() -> QueryCall.run(Mockito.argThat(ref -> ref != null && QUERY_ID.equals(ref.getQueryId()))))
                    .thenAnswer(call -> answer("text/csv", "np,label\nhttps://example.org/np1,Label 1\n"));

            String printed = captureStandardOutput(() -> RunQuery.main(new String[]{"--import-space", "example", "-p", "a=1", "test-query"}));

            // Only the answer of the query is printed to standard output.
            assertEquals("\"np\",\"label\"\n\"https://example.org/np1\",\"Label 1\"\n", printed);
            queryCall.verify(() -> QueryCall.run(Mockito.argThat(ref -> isNamesQuery(ref)
                    && SPACE.equals(ref.getParams().get("space").iterator().next())
                    && "test-query".equals(ref.getParams().get("name").iterator().next()))));
            queryCall.verify(() -> QueryCall.run(Mockito.argThat(ref -> QUERY_ID.equals(ref.getQueryId())
                    && "1".equals(ref.getParams().get("a").iterator().next()))));
        }
    }

    @Test
    void mainPrintsTheShortNamesOfASpace() {
        try (MockedStatic<QueryCall> queryCall = Mockito.mockStatic(QueryCall.class)) {
            queryCall.when(() -> QueryCall.run(Mockito.argThat(RunQueryTest::isNamesQuery)))
                    .thenAnswer(call -> answer("text/csv", NAMES_HEADER + NAME_ROW));

            String printed = captureStandardOutput(() -> RunQuery.main(new String[]{"--names-of", SPACE}));

            assertEquals("Short names of the space <" + SPACE + ">:\n  test-query  <https://w3id.org/np/" + QUERY_ID + ">  (pinned)\n", printed);
            queryCall.verify(() -> QueryCall.run(Mockito.any(QueryRef.class)), Mockito.times(1));
        }
    }

    @Test
    void mainSaysThatASpaceGivesNoShortNames() {
        try (MockedStatic<QueryCall> queryCall = Mockito.mockStatic(QueryCall.class)) {
            queryCall.when(() -> QueryCall.run(Mockito.argThat(RunQueryTest::isNamesQuery)))
                    .thenAnswer(call -> answer("text/csv", NAMES_HEADER));

            String printed = captureStandardOutput(() -> RunQuery.main(new String[]{"--names-of", "example"}));

            assertEquals("The space <" + SPACE + "> gives no short names to queries.\n", printed);
        }
    }

    // ---------- short names with --test ----------

    private static final String DEFAULT_INSTANCE = "https://query.example.org/";

    private static boolean testInstanceIsAsked() {
        return QueryCall.TEST_INSTANCE_URL.equals(System.getProperty(QueryCall.QUERY_INSTANCES_PROPERTY));
    }

    /**
     * Runs the command with query services that are mocked: the test query service knows the
     * short name only if told so, and the default query services know it. Returns which
     * query services were asked for the names and for the query, in this order.
     */
    private static List<String> runWithTestOption(boolean testServiceKnowsTheName, String instancesBefore, String... args) {
        List<String> asked = new java.util.ArrayList<>();
        String before = System.getProperty(QueryCall.QUERY_INSTANCES_PROPERTY);
        try (MockedStatic<QueryCall> queryCall = Mockito.mockStatic(QueryCall.class)) {
            if (instancesBefore == null) {
                System.clearProperty(QueryCall.QUERY_INSTANCES_PROPERTY);
            } else {
                System.setProperty(QueryCall.QUERY_INSTANCES_PROPERTY, instancesBefore);
            }
            queryCall.when(() -> QueryCall.run(Mockito.argThat(RunQueryTest::isNamesQuery))).thenAnswer(call -> {
                asked.add("names: " + System.getProperty(QueryCall.QUERY_INSTANCES_PROPERTY));
                return answer("text/csv", NAMES_HEADER + (testServiceKnowsTheName || !testInstanceIsAsked() ? NAME_ROW : ""));
            });
            queryCall.when(() -> QueryCall.run(Mockito.argThat(ref -> ref != null && QUERY_ID.equals(ref.getQueryId())))).thenAnswer(call -> {
                asked.add("query: " + System.getProperty(QueryCall.QUERY_INSTANCES_PROPERTY));
                return answer("text/csv", "np\nhttps://example.org/np1\n");
            });
            RunQuery.main(args);
            asked.add("after: " + System.getProperty(QueryCall.QUERY_INSTANCES_PROPERTY));
        } finally {
            if (before == null) {
                System.clearProperty(QueryCall.QUERY_INSTANCES_PROPERTY);
            } else {
                System.setProperty(QueryCall.QUERY_INSTANCES_PROPERTY, before);
            }
        }
        return asked;
    }

    @Test
    void mainTakesAShortNameFromTheTestServiceIfItKnowsTheName() {
        List<String> asked = new java.util.ArrayList<>();
        String printed = captureStandardOutput(() -> asked.addAll(
                runWithTestOption(true, null, "--test", "--import-space", "example", "test-query")));

        assertEquals("\"np\"\n\"https://example.org/np1\"\n", printed);
        assertEquals(List.of("names: " + QueryCall.TEST_INSTANCE_URL, "query: " + QueryCall.TEST_INSTANCE_URL,
                "after: " + QueryCall.TEST_INSTANCE_URL), asked);
    }

    @Test
    void mainLooksUpAShortNameOnTheDefaultServicesIfTheTestServiceDoesNotKnowIt() {
        List<String> asked = new java.util.ArrayList<>();
        String printed = captureStandardOutput(() -> asked.addAll(
                runWithTestOption(false, null, "--test", "--import-space", "example", "test-query")));

        // The name comes from the default query services, and the query is run on the test one.
        assertEquals("\"np\"\n\"https://example.org/np1\"\n", printed);
        assertEquals(List.of("names: " + QueryCall.TEST_INSTANCE_URL, "names: null", "query: " + QueryCall.TEST_INSTANCE_URL,
                "after: " + QueryCall.TEST_INSTANCE_URL), asked);
    }

    @Test
    void mainLooksUpAShortNameOnTheQueryServicesThatThePropertyNamed() {
        List<String> asked = new java.util.ArrayList<>();
        captureStandardOutput(() -> asked.addAll(
                runWithTestOption(false, DEFAULT_INSTANCE, "--test", "--import-space", "example", "test-query")));

        assertEquals(List.of("names: " + QueryCall.TEST_INSTANCE_URL, "names: " + DEFAULT_INSTANCE, "query: " + QueryCall.TEST_INSTANCE_URL,
                "after: " + QueryCall.TEST_INSTANCE_URL), asked);
    }

    @Test
    void mainAsksOnlyTheDefaultServicesForAShortNameWithoutTheTestOption() {
        List<String> asked = new java.util.ArrayList<>();
        captureStandardOutput(() -> asked.addAll(
                runWithTestOption(false, DEFAULT_INSTANCE, "--import-space", "example", "test-query")));

        assertEquals(List.of("names: " + DEFAULT_INSTANCE, "query: " + DEFAULT_INSTANCE, "after: " + DEFAULT_INSTANCE), asked);
    }

    @Test
    void mainSaysWithVerboseThatTheDefaultServicesAreAskedForAShortName() {
        String said = captureStandardError(() -> captureStandardOutput(() ->
                runWithTestOption(false, null, "-v", "--test", "--import-space", "example", "test-query")));
        assertTrue(said.contains("The test query service knows no short name 'test-query' of the space <" + SPACE
                + ">: the default query services are asked"), said);

        String notSaid = captureStandardError(() -> captureStandardOutput(() ->
                runWithTestOption(true, null, "-v", "--test", "--import-space", "example", "test-query")));
        assertTrue(!notSaid.contains("default query services"), notSaid);

        String quiet = captureStandardError(() -> captureStandardOutput(() ->
                runWithTestOption(false, null, "--test", "--import-space", "example", "test-query")));
        assertEquals("", quiet);
    }

    @Test
    void mainListsTheShortNamesOfTheDefaultServicesIfTheTestServiceKnowsNone() {
        List<String> asked = new java.util.ArrayList<>();
        String printed = captureStandardOutput(() -> asked.addAll(
                runWithTestOption(false, null, "--test", "--names-of", SPACE)));

        assertEquals("Short names of the space <" + SPACE + ">:\n  test-query  <https://w3id.org/np/" + QUERY_ID + ">  (pinned)\n", printed);
        assertEquals(List.of("names: " + QueryCall.TEST_INSTANCE_URL, "names: null", "after: " + QueryCall.TEST_INSTANCE_URL), asked);
    }

    // ---------- parameters of the query ----------

    /**
     * A query with the given placeholders, as the SPARQL of the query names them.
     */
    private static QueryTemplate queryWith(String... placeholders) {
        QueryTemplate template = Mockito.mock(QueryTemplate.class);
        Mockito.when(template.getQueryId()).thenReturn(QUERY_ID);
        Mockito.when(template.getPlaceholdersList()).thenReturn(List.of(placeholders));
        return template;
    }

    @Test
    void aMissingRequiredParameterIsReportedWithHowToGiveIt() {
        Multimap<String, String> params = ArrayListMultimap.create();
        params.put("type", "https://example.org/Type");
        MissingParameterException ex = assertThrows(MissingParameterException.class,
                () -> QueryRequest.complete(queryWith("__limit", "_text", "_type_multi_iri", "_user_iri"), params, null));
        assertEquals("The query " + QUERY_ID + " requires the parameters 'text', 'user': give each as -p text=...\n"
                + "Parameters of the query: limit (optional), text (required), type (required, can be given several times), user (required)",
                RunQuery.describe(ex));

        MissingParameterException one = assertThrows(MissingParameterException.class,
                () -> QueryRequest.complete(queryWith("_space_multi_iri"), ArrayListMultimap.create(), null));
        assertTrue(RunQuery.describe(one).contains("requires the parameter 'space': give it as -p space=..."), RunQuery.describe(one));
    }

    @Test
    void mainReportsAMissingRequiredParameterAndAsksNoQueryService() {
        RunQuery.templateLoader = id -> queryWith("_text");
        try (MockedStatic<QueryCall> queryCall = Mockito.mockStatic(QueryCall.class)) {
            // As main runs it, without the exit that main ends with after a failure.
            RunQuery command = org.nanopub.CliRunner.initJc(new RunQuery(), new String[]{QUERY_ID});
            MissingParameterException ex = assertThrows(MissingParameterException.class, command::run);
            assertEquals(List.of("text"), ex.getMissingParams());
            queryCall.verifyNoInteractions();
        }
    }

    @Test
    void mainSendsTheImportedSpaceForARequiredSpaceParameter() {
        RunQuery.templateLoader = id -> QUERY_ID.equals(id) ? queryWith("__name_multi", "_space_multi_iri") : null;
        try (MockedStatic<QueryCall> queryCall = Mockito.mockStatic(QueryCall.class)) {
            queryCall.when(() -> QueryCall.run(Mockito.argThat(RunQueryTest::isNamesQuery)))
                    .thenAnswer(call -> answer("text/csv", NAMES_HEADER + NAME_ROW));
            queryCall.when(() -> QueryCall.run(Mockito.argThat(ref -> ref != null && QUERY_ID.equals(ref.getQueryId()))))
                    .thenAnswer(call -> answer("text/csv", "name\nfind-things\n"));

            String printed = captureStandardOutput(() -> RunQuery.main(new String[]{"--import-space", "example", "test-query"}));

            assertEquals("\"name\"\n\"find-things\"\n", printed);
            queryCall.verify(() -> QueryCall.run(Mockito.argThat(ref -> QUERY_ID.equals(ref.getQueryId())
                    && List.of(SPACE).equals(List.copyOf(ref.getParams().get("space"))))));
        }
    }

    @Test
    void mainKeepsAGivenSpaceParameter() {
        RunQuery.templateLoader = id -> queryWith("_space_multi_iri");
        try (MockedStatic<QueryCall> queryCall = Mockito.mockStatic(QueryCall.class)) {
            queryCall.when(() -> QueryCall.run(Mockito.argThat(RunQueryTest::isNamesQuery)))
                    .thenAnswer(call -> answer("text/csv", NAMES_HEADER + NAME_ROW));
            queryCall.when(() -> QueryCall.run(Mockito.argThat(ref -> ref != null && QUERY_ID.equals(ref.getQueryId()))))
                    .thenAnswer(call -> answer("text/csv", "name\n"));

            captureStandardOutput(() -> RunQuery.main(new String[]{"--import-space", "example", "-p", "space=https://w3id.org/spaces/other", "test-query"}));

            queryCall.verify(() -> QueryCall.run(Mockito.argThat(ref -> QUERY_ID.equals(ref.getQueryId())
                    && List.of("https://w3id.org/spaces/other").equals(List.copyOf(ref.getParams().get("space"))))));
        }
    }

    private static String captureStandardError(Runnable action) {
        java.io.PrintStream originalErr = System.err;
        java.io.ByteArrayOutputStream captured = new java.io.ByteArrayOutputStream();
        try {
            System.setErr(new java.io.PrintStream(captured, true, StandardCharsets.UTF_8));
            action.run();
        } finally {
            System.setErr(originalErr);
        }
        return captured.toString(StandardCharsets.UTF_8);
    }

    private static void runNamedQuery(String... args) {
        RunQuery.templateLoader = id -> queryWith("_space_multi_iri");
        try (MockedStatic<QueryCall> queryCall = Mockito.mockStatic(QueryCall.class)) {
            queryCall.when(() -> QueryCall.run(Mockito.argThat(RunQueryTest::isNamesQuery)))
                    .thenAnswer(call -> answer("text/csv", NAMES_HEADER + NAME_ROW));
            queryCall.when(() -> QueryCall.run(Mockito.argThat(ref -> ref != null && QUERY_ID.equals(ref.getQueryId()))))
                    .thenAnswer(call -> answer("text/csv", "name\n"));
            captureStandardOutput(() -> RunQuery.main(args));
        }
    }

    @Test
    void mainSaysNothingOnStandardErrorAboutAShortNameByDefault() {
        String said = captureStandardError(() -> runNamedQuery("--import-space", "example", "test-query"));
        assertEquals("", said);
    }

    @Test
    void mainSaysWhatAShortNameAndTheSpaceStandForWhenVerbose() {
        String said = captureStandardError(() -> runNamedQuery("-v", "--import-space", "example", "test-query"));
        assertEquals("Query 'test-query' of the space <" + SPACE + ">: " + QUERY_ID + "\n"
                + "Parameter 'space' is not given: the imported space <" + SPACE + "> is used\n", said);
    }

}
