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
    void aRequiredSpaceParameterTakesTheImportedSpace() throws Exception {
        Multimap<String, String> params = ArrayListMultimap.create();
        RunQuery.completeParams(queryWith("__name_multi", "_space_multi_iri"), params, SPACE, false);
        assertEquals(List.of(SPACE), List.copyOf(params.get("space")));
        assertEquals(1, params.size());
    }

    @Test
    void aGivenSpaceParameterIsKept() throws Exception {
        Multimap<String, String> params = ArrayListMultimap.create();
        params.put("space", "https://w3id.org/spaces/other");
        RunQuery.completeParams(queryWith("_space_iri"), params, SPACE, false);
        assertEquals(List.of("https://w3id.org/spaces/other"), List.copyOf(params.get("space")));
    }

    @Test
    void anOptionalSpaceParameterIsNotFilled() throws Exception {
        Multimap<String, String> params = ArrayListMultimap.create();
        RunQuery.completeParams(queryWith("__space_iri"), params, SPACE, false);
        assertTrue(params.isEmpty());
    }

    @Test
    void aSpaceParameterForATextIsNotFilled() {
        Multimap<String, String> params = ArrayListMultimap.create();
        assertThrows(RunQuery.MissingParameterException.class, () -> RunQuery.completeParams(queryWith("_space"), params, SPACE, false));
        assertTrue(params.isEmpty());
    }

    @Test
    void aQueryGivenByItsIdGetsNoDefault() {
        Multimap<String, String> params = ArrayListMultimap.create();
        RunQuery.MissingParameterException ex = assertThrows(RunQuery.MissingParameterException.class,
                () -> RunQuery.completeParams(queryWith("_space_multi_iri"), params, null, false));
        assertTrue(ex.getMessage().contains("requires the parameter 'space'"), ex.getMessage());
        assertTrue(ex.getMessage().contains("-p space=..."), ex.getMessage());
    }

    @Test
    void aMissingRequiredParameterIsReportedWithTheParametersOfTheQuery() {
        Multimap<String, String> params = ArrayListMultimap.create();
        params.put("type", "https://example.org/Type");
        RunQuery.MissingParameterException ex = assertThrows(RunQuery.MissingParameterException.class,
                () -> RunQuery.completeParams(queryWith("__limit", "_text", "_type_multi_iri", "_user_iri"), params, null, false));
        assertEquals("The query " + QUERY_ID + " requires the parameters 'text', 'user': give each as -p text=...\n"
                + "Parameters of the query: limit (optional), text (required), type (required, can be given several times), user (required)",
                ex.getMessage());
    }

    @Test
    void aQueryThatCannotBeRetrievedIsRunWithTheParametersAsGiven() throws Exception {
        Multimap<String, String> params = ArrayListMultimap.create();
        params.put("a", "1");
        RunQuery.completeParams(null, params, SPACE, false);
        assertEquals(1, params.size());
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
