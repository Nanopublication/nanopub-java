package org.nanopub.extra.services;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;
import org.apache.http.HttpVersion;
import org.apache.http.entity.StringEntity;
import org.apache.http.message.BasicHttpResponse;
import org.apache.http.message.BasicStatusLine;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for {@link QueryRequest}: how a query that is named by its ID or by a short name of a
 * space gets its parameters completed and checked before it is run.
 */
class QueryRequestTest {

    private static final String SPACE = QueryNamesTest.SPACE;
    private static final String ID = QueryNamesTest.ID;

    /**
     * A query with the given placeholders, as the SPARQL of the query names them.
     */
    private static QueryTemplate queryWith(String... placeholders) {
        QueryTemplate template = Mockito.mock(QueryTemplate.class);
        Mockito.when(template.getQueryId()).thenReturn(ID);
        Mockito.when(template.getPlaceholdersList()).thenReturn(List.of(placeholders));
        return template;
    }

    // The answers to the query for the names, by its URL; a query without an answer fails.
    private final Map<String, ApiResponse> responses = new HashMap<>();
    private final List<QueryRef> asked = new ArrayList<>();
    private final Function<QueryRef, ApiResponse> names = ref -> {
        asked.add(ref);
        ApiResponse response = responses.get(ref.getAsUrlString());
        if (response == null) throw new GovernedVersions.LookupFailedException("The query " + ref.getQueryId() + " was not answered: no instance reachable");
        return response;
    };

    // What is known of the queries, by their IDs; a query that is not here cannot be retrieved.
    private final Map<String, QueryTemplate> queries = new HashMap<>();

    private void name(String name, String queryId) {
        ApiResponse response = new ApiResponse();
        response.getData().add(QueryNamesTest.row(name, QueryNamesTest.NP + queryId));
        responses.put(QueryNames.getQueryRef(SPACE, name).getAsUrlString(), response);
    }

    private QueryRef prepare(QueryRequest request) throws Exception {
        return request.prepare(names, queries::get);
    }

    // ---------- completing and checking the parameters ----------

    @Test
    void aRequiredSpaceParameterTakesTheSpace() throws Exception {
        Multimap<String, String> params = ArrayListMultimap.create();
        QueryRequest.complete(queryWith("__name_multi", "_space_multi_iri"), params, SPACE);
        assertEquals(List.of(SPACE), List.copyOf(params.get("space")));
        assertEquals(1, params.size());
    }

    @Test
    void aGivenSpaceParameterIsKept() throws Exception {
        Multimap<String, String> params = ArrayListMultimap.create();
        params.put("space", "https://w3id.org/spaces/other");
        QueryRequest.complete(queryWith("_space_iri"), params, SPACE);
        assertEquals(List.of("https://w3id.org/spaces/other"), List.copyOf(params.get("space")));
    }

    @Test
    void anOptionalSpaceParameterIsNotFilled() throws Exception {
        Multimap<String, String> params = ArrayListMultimap.create();
        QueryRequest.complete(queryWith("__space_iri"), params, SPACE);
        assertTrue(params.isEmpty());
    }

    @Test
    void aSpaceParameterForATextIsNotFilled() {
        Multimap<String, String> params = ArrayListMultimap.create();
        assertThrows(MissingParameterException.class, () -> QueryRequest.complete(queryWith("_space"), params, SPACE));
        assertTrue(params.isEmpty());
    }

    @Test
    void withoutASpaceThereIsNoDefault() {
        Multimap<String, String> params = ArrayListMultimap.create();
        MissingParameterException ex = assertThrows(MissingParameterException.class,
                () -> QueryRequest.complete(queryWith("_space_multi_iri"), params, null));
        assertEquals(List.of("space"), ex.getMissingParams());
        assertEquals(ID, ex.getQueryId());
    }

    @Test
    void aMissingRequiredParameterIsReportedWithTheParametersOfTheQuery() {
        Multimap<String, String> params = ArrayListMultimap.create();
        params.put("type", "https://example.org/Type");
        MissingParameterException ex = assertThrows(MissingParameterException.class,
                () -> QueryRequest.complete(queryWith("__limit", "_text", "_type_multi_iri", "_user_iri"), params, null));
        assertEquals(List.of("text", "user"), ex.getMissingParams());
        assertEquals("limit (optional), text (required), type (required, can be given several times), user (required)", ex.getParamsDescription());
        assertEquals("The query " + ID + " requires the parameters 'text', 'user'\nParameters of the query: " + ex.getParamsDescription(), ex.getMessage());
    }

    @Test
    void aQueryThatCannotBeRetrievedIsNotHeldAgainstItsParameters() throws Exception {
        Multimap<String, String> params = ArrayListMultimap.create();
        params.put("a", "1");
        QueryRequest.complete(null, params, SPACE);
        assertEquals(1, params.size());
    }

    // ---------- a request ----------

    @Test
    void aQueryNamedByItsIdIsPreparedWithItsParameters() throws Exception {
        queries.put(ID, queryWith("_text", "__type_multi_iri"));
        QueryRequest request = new QueryRequest(ID).add("text", "things").add("type", "https://example.org/A").add("type", "https://example.org/B");

        QueryRef ref = prepare(request);

        assertEquals(ID, ref.getQueryId());
        assertEquals(List.of("things"), List.copyOf(ref.getParams().get("text")));
        assertEquals(List.of("https://example.org/A", "https://example.org/B"), List.copyOf(ref.getParams().get("type")));
        assertTrue(asked.isEmpty());
    }

    @Test
    void setGivesAValueInPlaceOfThoseAParameterHas() {
        QueryRequest request = new QueryRequest(ID).add("type", "https://example.org/A").add("type", "https://example.org/B").set("type", "https://example.org/C");
        assertEquals(List.of("https://example.org/C"), List.copyOf(request.getParams().get("type")));
    }

    @Test
    void aQueryNamedByAShortNameGetsItsIdAndTheSpace() throws Exception {
        name("find-things", ID);
        queries.put(ID, queryWith("_space_multi_iri"));
        QueryRequest request = new QueryRequest("find-things").setImportSpace("example");

        QueryRef ref = prepare(request);

        assertEquals(ID, ref.getQueryId());
        assertEquals(List.of(SPACE), List.copyOf(ref.getParams().get("space")));
        // The request is as it was, to be prepared again.
        assertEquals("find-things", request.getQuery());
        assertTrue(request.getParams().isEmpty());
    }

    @Test
    void aQueryNamedByItsIdDoesNotGetTheSpace() {
        queries.put(ID, queryWith("_space_multi_iri"));
        QueryRequest request = new QueryRequest(ID).setImportSpace(SPACE);
        assertThrows(MissingParameterException.class, () -> prepare(request));
        assertTrue(asked.isEmpty());
    }

    @Test
    void aShortNameWithoutASpaceOrWithoutAQueryIsNotResolved() {
        ShortNames.NotResolvedException noSpace = assertThrows(ShortNames.NotResolvedException.class, () -> prepare(new QueryRequest("find-things")));
        assertTrue(noSpace.getMessage().contains("no space is given to look it up in"), noSpace.getMessage());
        assertTrue(asked.isEmpty());

        responses.put(QueryNames.getQueryRef(SPACE, "find-things").getAsUrlString(), new ApiResponse());
        ShortNames.NotResolvedException noQuery = assertThrows(ShortNames.NotResolvedException.class,
                () -> prepare(new QueryRequest("find-things").setImportSpace(SPACE)));
        assertTrue(noQuery.getMessage().contains("gives the short name 'find-things' to no query"), noQuery.getMessage());
    }

    @Test
    void aQueryThatCannotBeRetrievedIsPreparedWithTheParametersAsGiven() throws Exception {
        QueryRef ref = prepare(new QueryRequest(ID).add("a", "1"));
        assertEquals(List.of("1"), List.copyOf(ref.getParams().get("a")));
        assertEquals(1, ref.getParams().size());
    }

    @Test
    void aRequestIsRunOnceAndGivesTheAnswer() throws Exception {
        BasicHttpResponse answer = new BasicHttpResponse(new BasicStatusLine(HttpVersion.HTTP_1_1, 200, "OK"));
        answer.setHeader("Content-Type", "text/csv");
        answer.setEntity(new StringEntity("np,label\nhttps://example.org/np1,Label 1\n", StandardCharsets.UTF_8));
        try (MockedStatic<QueryCall> queryCall = Mockito.mockStatic(QueryCall.class);
             // The query itself is not to be had here, so its parameters are taken as given.
             MockedStatic<org.nanopub.extra.server.GetNanopub> network = Mockito.mockStatic(org.nanopub.extra.server.GetNanopub.class)) {
            queryCall.when(() -> QueryCall.run(Mockito.any(QueryRef.class))).thenReturn(answer);

            ApiResponse response = new QueryRequest(ID).add("a", "1").run();

            assertEquals(1, response.size());
            assertEquals("Label 1", response.getData().get(0).get("label"));
            queryCall.verify(() -> QueryCall.run(Mockito.argThat(ref -> ID.equals(ref.getQueryId())
                    && "1".equals(ref.getParams().get("a").iterator().next()))), Mockito.times(1));
        }
    }

}
