package org.nanopub.extra.services;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for {@link QueryNames} and {@link ShortNames}: how a short name that a space gives
 * to a query gets the ID of that query.
 */
class QueryNamesTest {

    static final String SPACE = "https://w3id.org/spaces/example";
    static final String ID = "RA0000000000000000000000000000000000000000001/find-things";
    static final String OTHER_ID = "RA0000000000000000000000000000000000000000002/find-things";
    static final String NP = "https://w3id.org/np/";

    static ApiResponseEntry row(String name, String query) {
        ApiResponseEntry entry = new ApiResponseEntry();
        entry.add("name", name);
        entry.add("query", query);
        entry.add("source", "pinned");
        entry.add("np", NP + "RA0000000000000000000000000000000000000000009");
        return entry;
    }

    // The answers to the query for the names, by its URL; a query without an answer fails.
    private final Map<String, ApiResponse> responses = new HashMap<>();
    private final List<QueryRef> asked = new ArrayList<>();
    private final Function<QueryRef, ApiResponse> query = ref -> {
        asked.add(ref);
        ApiResponse response = responses.get(ref.getAsUrlString());
        if (response == null) throw new GovernedVersions.LookupFailedException("The query " + ref.getQueryId() + " was not answered: no instance reachable");
        return response;
    };

    private void names(String name, ApiResponseEntry... rows) {
        ApiResponse response = new ApiResponse();
        for (ApiResponseEntry row : rows) response.getData().add(row);
        responses.put(QueryNames.getQueryRef(SPACE, name).getAsUrlString(), response);
    }

    @Test
    void nameStandsForTheIdOfTheQueryTheSpaceGivesItTo() throws Exception {
        names("find-things", row("find-things", NP + ID));
        assertEquals(ID, QueryNames.resolve(SPACE, "find-things", query));
        assertEquals(QueryNames.GET_NAMED_QUERIES_OF_SPACE, asked.get(0).getQueryId());
        assertEquals(SPACE, asked.get(0).getParams().get("space").iterator().next());
    }

    @Test
    void idOfAQueryIsNoShortName() {
        // So what is given to the command is one or the other as it is written.
        assertFalse(ShortNames.isName(ID));
        assertTrue(ShortNames.isName("find-things"));
    }

    @Test
    void nameOfNoQueryFails() {
        names("find-things");
        ShortNames.NotResolvedException ex = assertThrows(ShortNames.NotResolvedException.class, () -> QueryNames.resolve(SPACE, "find-things", query));
        assertTrue(ex.getMessage().contains("gives the short name 'find-things' to no query"), ex.getMessage());
    }

    @Test
    void nameOfTwoQueriesFailsAndNamesBoth() {
        names("find-things", row("find-things", NP + ID), row("find-things", NP + OTHER_ID));
        ShortNames.NotResolvedException ex = assertThrows(ShortNames.NotResolvedException.class, () -> QueryNames.resolve(SPACE, "find-things", query));
        assertTrue(ex.getMessage().contains("to more than one query"), ex.getMessage());
        assertTrue(ex.getMessage().contains(ID) && ex.getMessage().contains(OTHER_ID), ex.getMessage());
        assertTrue(ex.getMessage().endsWith("Name the query by its ID"), ex.getMessage());
    }

    @Test
    void nameOfWhatIsNoQueryIriFails() {
        // A pin can hold any IRI; the nanopublication alone does not say which query is meant.
        names("find-things", row("find-things", NP + "RA0000000000000000000000000000000000000000001"));
        ShortNames.NotResolvedException ex = assertThrows(ShortNames.NotResolvedException.class, () -> QueryNames.resolve(SPACE, "find-things", query));
        assertTrue(ex.getMessage().contains("is not the IRI of a query"), ex.getMessage());
    }

    @Test
    void rowsForOtherNamesAndIllFormedNamesAreIgnored() throws Exception {
        names("find-things", row("other", NP + OTHER_ID), row("Find-Things", NP + OTHER_ID), row("find-things", NP + ID));
        assertEquals(ID, QueryNames.resolve(SPACE, "find-things", query));
    }

    @Test
    void queryThatIsNotAnsweredFails() {
        ShortNames.NotResolvedException ex = assertThrows(ShortNames.NotResolvedException.class, () -> QueryNames.resolve(SPACE, "find-things", query));
        assertTrue(ex.getMessage().contains("cannot be looked up"), ex.getMessage());
    }

    @Test
    void allNamesOfASpaceAreListed() throws Exception {
        names(null, row("find-claims", NP + OTHER_ID), row("find-things", NP + ID));
        List<ShortNames.Entry> entries = QueryNames.list(SPACE, null, query);
        assertEquals(List.of("find-claims", "find-things"), entries.stream().map(ShortNames.Entry::name).toList());
        assertEquals(NP + OTHER_ID, entries.get(0).target());
    }

}
