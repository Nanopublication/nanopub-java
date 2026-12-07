package org.nanopub.extra.services;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.nanopub.Nanopub;
import org.nanopub.NanopubImpl;
import org.nanopub.extra.server.GetNanopub;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

/**
 * Tests for the resolution of a definition reference in {@link GovernedVersions}: it follows
 * the governance a version declares, including a hand-over along a supersedes chain — from no
 * governance to a space, or from a space that doesn't maintain the version-independent IRI (any more) to another.
 * <p>
 * The rule ({@link GovernedVersions#resolve(Nanopub, GovernedVersions.Lookups)}) is tested
 * against lookups given by the test. The tests at the end are about the lookups that the
 * network answers ({@link GovernedVersions#NETWORK}), with the access to the query services
 * and the registries replaced, so that nothing is asked of the network.
 */
class GovernedVersionsResolveTest {

    private static final String KIND = "https://example.org/kind";
    private static final String SPACE_A = "https://example.org/space-a";
    private static final String SPACE_B = "https://example.org/space-b";

    private static final String NP_1 = np("01");
    private static final String NP_2 = np("02");
    private static final String NP_3 = np("03");

    private static String np(String suffix) {
        return "https://w3id.org/np/RA" + "H".repeat(41) + suffix;
    }

    private static String def(String npId) {
        return npId + "/def";
    }

    /**
     * A version of the definition {@link #KIND}, embedded as {@code <np>/def}, governed by the
     * given space or by none.
     */
    private static Nanopub version(String npId, String space) throws Exception {
        String trig = """
                @prefix this: <%1$s> .
                @prefix sub: <%1$s/> .
                @prefix np: <http://www.nanopub.org/nschema#> .
                @prefix dct: <http://purl.org/dc/terms/> .
                @prefix npx: <http://purl.org/nanopub/x/> .
                @prefix gen: <https://w3id.org/kpxl/gen/terms/> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix prov: <http://www.w3.org/ns/prov#> .
                @prefix xsd: <http://www.w3.org/2001/XMLSchema#> .

                sub:Head {
                  this: a np:Nanopublication ;
                    np:hasAssertion sub:assertion ;
                    np:hasProvenance sub:provenance ;
                    np:hasPublicationInfo sub:pubinfo .
                }
                sub:assertion {
                  sub:def rdfs:label "A definition" ; dct:isVersionOf <%2$s> %3$s.
                }
                sub:provenance {
                  sub:assertion prov:wasAttributedTo <https://orcid.org/0000-0000-0000-0000> .
                }
                sub:pubinfo {
                  this: dct:created "2026-11-11T00:00:00Z"^^xsd:dateTime ; npx:embeds sub:def .
                }
                """.formatted(npId, KIND, space == null ? "" : "; gen:governedBy <" + space + "> ");
        return new NanopubImpl(trig, RDFFormat.TRIG);
    }

    private static ApiResponse response(String npId, String mode) {
        ApiResponse response = new ApiResponse();
        ApiResponseEntry entry = new ApiResponseEntry();
        entry.add("version", def(npId));
        entry.add("np", npId);
        entry.add("mode", mode);
        response.getData().add(entry);
        return response;
    }

    /**
     * A response of the supersedes query with one row for each of the given heads.
     */
    private static ApiResponse heads(String... npIds) {
        ApiResponse response = new ApiResponse();
        for (String npId : npIds) {
            ApiResponseEntry entry = new ApiResponseEntry();
            entry.add("latest", npId);
            response.getData().add(entry);
        }
        return response;
    }

    /**
     * Lookups answered from what a test has put in. A query without a response and a
     * nanopublication that was not put in give null.
     */
    private static class TestLookups implements GovernedVersions.Lookups {

        private final Map<String, ApiResponse> responses = new HashMap<>();
        private final Map<String, Nanopub> nanopubs = new HashMap<>();
        private final List<QueryRef> queries = new ArrayList<>();

        TestLookups supersedes(String npId, ApiResponse response) {
            responses.put(GovernedVersions.getSupersedesQueryRef(npId).getAsUrlString(), response);
            return this;
        }

        TestLookups governed(String space, String pinId, ApiResponse response) {
            responses.put(GovernedVersions.getQueryRef(KIND, space, pinId).getAsUrlString(), response);
            return this;
        }

        TestLookups nanopub(Nanopub np) {
            nanopubs.put(np.getUri().stringValue(), np);
            return this;
        }

        @Override
        public ApiResponse query(QueryRef ref) {
            queries.add(ref);
            return responses.get(ref.getAsUrlString());
        }

        @Override
        public Nanopub nanopub(String npId) {
            return nanopubs.get(npId);
        }

        long count(String queryId) {
            return queries.stream().filter(ref -> queryId.equals(ref.getQueryId())).count();
        }

        long governedQueries() {
            return count(GovernedVersions.GET_LATEST_GOVERNED_VERSION);
        }

        long supersedesQueries() {
            return count(GovernedVersions.GET_LATEST_VERSION_OF_NP);
        }

    }

    @Test
    void ungovernedPinFollowsItsSupersedesChain() throws Exception {
        TestLookups lookups = new TestLookups()
                .supersedes(NP_1, heads(NP_2))
                .nanopub(version(NP_2, null));

        GovernedVersions.Resolution resolution = GovernedVersions.resolve(version(NP_1, null), lookups);

        assertEquals(new GovernedVersions.Resolution(NP_2, null), resolution);
        assertEquals(0, lookups.governedQueries());
    }

    @Test
    void ungovernedPinThatIsItsOwnHeadStays() throws Exception {
        TestLookups lookups = new TestLookups().supersedes(NP_1, heads(NP_1));

        assertTrue(GovernedVersions.resolve(version(NP_1, null), lookups).staysAt(NP_1));
    }

    @Test
    void ungovernedPinWithoutAnswerStays() throws Exception {
        assertTrue(GovernedVersions.resolve(version(NP_1, null), new TestLookups()).staysAt(NP_1));
        assertTrue(GovernedVersions.resolve(version(NP_1, null),
                new TestLookups().supersedes(NP_1, new ApiResponse())).staysAt(NP_1));
    }

    /**
     * A chain that forked has several heads. None of them is the one the pin stands for.
     */
    @Test
    void ungovernedPinWithSeveralHeadsStays() throws Exception {
        TestLookups lookups = new TestLookups().supersedes(NP_1, heads(NP_2, NP_3));

        assertTrue(GovernedVersions.resolve(version(NP_1, null), lookups).staysAt(NP_1));
    }

    @Test
    void handOverToASpaceIsFollowedIntoThatSpacesVersions() throws Exception {
        // V1 is ungoverned; its key superseded it with V2, which declares space A; the
        // newest version of (kind, A) by a member of A is V3, from another key.
        TestLookups lookups = new TestLookups()
                .supersedes(NP_1, heads(NP_2))
                .nanopub(version(NP_2, SPACE_A))
                .governed(SPACE_A, NP_2, response(NP_3, "governed"));

        GovernedVersions.Resolution resolution = GovernedVersions.resolve(version(NP_1, null), lookups);

        assertEquals(new GovernedVersions.Resolution(NP_3, def(NP_3)), resolution);
    }

    @Test
    void handOverToASpaceNotMaintainingTheKindStopsAtTheHead() throws Exception {
        // Space A doesn't maintain the version-independent IRI: the query follows V2's own supersedes chain,
        // of which V2 is the head.
        TestLookups lookups = new TestLookups()
                .supersedes(NP_1, heads(NP_2))
                .nanopub(version(NP_2, SPACE_A))
                .governed(SPACE_A, NP_2, response(NP_2, "supersedes"));

        GovernedVersions.Resolution resolution = GovernedVersions.resolve(version(NP_1, null), lookups);

        assertEquals(NP_2, resolution.nanopubId());
        assertEquals(1, lookups.governedQueries());
    }

    @Test
    void handOverToASpaceWithoutVersionsKeepsTheHandingOverVersion() throws Exception {
        TestLookups lookups = new TestLookups()
                .supersedes(NP_1, heads(NP_2))
                .nanopub(version(NP_2, SPACE_A))
                .governed(SPACE_A, NP_2, new ApiResponse());

        GovernedVersions.Resolution resolution = GovernedVersions.resolve(version(NP_1, null), lookups);

        assertEquals(new GovernedVersions.Resolution(NP_2, null), resolution);
    }

    /**
     * Without the version that was reached, it cannot be told whether it hands the definition
     * over, and resolution stays at it.
     */
    @Test
    void headThatCannotBeLoadedEndsResolution() throws Exception {
        TestLookups lookups = new TestLookups().supersedes(NP_1, heads(NP_2));

        GovernedVersions.Resolution resolution = GovernedVersions.resolve(version(NP_1, null), lookups);

        assertEquals(new GovernedVersions.Resolution(NP_2, null), resolution);
        assertEquals(0, lookups.governedQueries());
    }

    @Test
    void governedPinWithoutCandidateStaysAtThePin() throws Exception {
        TestLookups lookups = new TestLookups().governed(SPACE_A, NP_1, new ApiResponse());

        assertTrue(GovernedVersions.resolve(version(NP_1, SPACE_A), lookups).staysAt(NP_1));
        assertEquals(0, lookups.supersedesQueries());
    }

    /**
     * A space that maintains the version-independent IRI keeps it: a member's version declaring another space is
     * not a hand-over, however new it is.
     */
    @Test
    void governedResultIsFinal() throws Exception {
        TestLookups lookups = new TestLookups()
                .governed(SPACE_A, NP_1, response(NP_2, "governed"))
                .nanopub(version(NP_2, SPACE_B));

        GovernedVersions.Resolution resolution = GovernedVersions.resolve(version(NP_1, SPACE_A), lookups);

        assertEquals(new GovernedVersions.Resolution(NP_2, def(NP_2)), resolution);
        assertEquals(1, lookups.governedQueries());
    }

    @Test
    void spaceThatLetGoHandsOverToAnotherSpace() throws Exception {
        // Space A no longer maintains the version-independent IRI, so the query follows V1's
        // supersedes chain to V2, which declares space B; B maintains it, its newest version is V3.
        TestLookups lookups = new TestLookups()
                .governed(SPACE_A, NP_1, response(NP_2, "supersedes"))
                .nanopub(version(NP_2, SPACE_B))
                .governed(SPACE_B, NP_2, response(NP_3, "governed"));

        GovernedVersions.Resolution resolution = GovernedVersions.resolve(version(NP_1, SPACE_A), lookups);

        assertEquals(new GovernedVersions.Resolution(NP_3, def(NP_3)), resolution);
    }

    @Test
    void headOfTheSameUnmaintainedPairIsNotQueriedAgain() throws Exception {
        TestLookups lookups = new TestLookups()
                .governed(SPACE_A, NP_1, response(NP_2, "supersedes"))
                .nanopub(version(NP_2, SPACE_A));

        GovernedVersions.Resolution resolution = GovernedVersions.resolve(version(NP_1, SPACE_A), lookups);

        assertEquals(new GovernedVersions.Resolution(NP_2, def(NP_2)), resolution);
        assertEquals(1, lookups.governedQueries());
    }

    @Test
    void headThatDropsGovernanceEndsResolution() throws Exception {
        TestLookups lookups = new TestLookups()
                .governed(SPACE_A, NP_1, response(NP_2, "supersedes"))
                .nanopub(version(NP_2, null));

        GovernedVersions.Resolution resolution = GovernedVersions.resolve(version(NP_1, SPACE_A), lookups);

        assertEquals(NP_2, resolution.nanopubId());
        assertEquals(0, lookups.supersedesQueries());
    }

    @Test
    void handOversThatLoopBackTerminate() throws Exception {
        Nanopub v1 = version(NP_1, SPACE_A);
        TestLookups lookups = new TestLookups()
                .nanopub(v1)
                .nanopub(version(NP_2, SPACE_B))
                .governed(SPACE_A, NP_1, response(NP_2, "supersedes"))
                .governed(SPACE_B, NP_2, response(NP_1, "supersedes"));

        GovernedVersions.Resolution resolution = GovernedVersions.resolve(v1, lookups);

        assertEquals(NP_1, resolution.nanopubId());
        assertEquals(2, lookups.governedQueries());
    }

    /**
     * A lookup that fails is not taken for one without a candidate: the failure reaches the
     * caller, who decides what to do without an answer.
     */
    @Test
    void failingLookupIsPassedOnToTheCaller() throws Exception {
        IllegalStateException failure = new IllegalStateException("query service not reachable");
        GovernedVersions.Lookups failing = new GovernedVersions.Lookups() {
            @Override
            public ApiResponse query(QueryRef ref) {
                throw failure;
            }

            @Override
            public Nanopub nanopub(String npId) {
                return null;
            }
        };

        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> GovernedVersions.resolve(version(NP_1, null), failing)));
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> GovernedVersions.resolve(version(NP_1, SPACE_A), failing)));
    }

    // The tests below are about the lookups that the network answers.

    private static ApiResponse answerOf(MockedStatic<QueryAccess> queries, QueryRef ref, ApiResponse response) {
        queries.when(() -> QueryAccess.get(argThat(asked -> asked != null && ref.getAsUrlString().equals(asked.getAsUrlString())))).thenReturn(response);
        return response;
    }

    @Test
    void networkLookupsAskTheQueryServicesAndTheRegistries() throws Exception {
        Nanopub v2 = version(NP_2, SPACE_A);
        try (MockedStatic<QueryAccess> queries = mockStatic(QueryAccess.class);
             MockedStatic<GetNanopub> registries = mockStatic(GetNanopub.class)) {
            answerOf(queries, GovernedVersions.getSupersedesQueryRef(NP_1), heads(NP_2));
            answerOf(queries, GovernedVersions.getQueryRef(KIND, SPACE_A, NP_2), response(NP_3, "governed"));
            registries.when(() -> GetNanopub.get(NP_2)).thenReturn(v2);

            GovernedVersions.Resolution resolution = GovernedVersions.resolve(version(NP_1, null));

            assertEquals(new GovernedVersions.Resolution(NP_3, def(NP_3)), resolution);
            queries.verify(() -> QueryAccess.get(any()), times(2));
            registries.verify(() -> GetNanopub.get(anyString()), times(1));
        }
    }

    /**
     * An answer without a row is an answer: there is no candidate, and resolution stays.
     */
    @Test
    void networkLookupsTakeAnEmptyResponseForNoCandidate() throws Exception {
        try (MockedStatic<QueryAccess> queries = mockStatic(QueryAccess.class)) {
            answerOf(queries, GovernedVersions.getQueryRef(KIND, SPACE_A, NP_1), new ApiResponse());

            assertTrue(GovernedVersions.resolve(version(NP_1, SPACE_A)).staysAt(NP_1));
        }
    }

    @Test
    void networkLookupsReportAQueryThatIsNotAnswered() throws Exception {
        List<Exception> failures = List.of(new FailedApiCallException(new RuntimeException("status 500")),
                new APINotReachableException("no instance reachable"), new NotEnoughAPIInstancesException("no instances"),
                new IllegalStateException("unexpected"));
        for (Exception failure : failures) {
            try (MockedStatic<QueryAccess> queries = mockStatic(QueryAccess.class)) {
                queries.when(() -> QueryAccess.get(any())).thenThrow(failure);

                for (String space : new String[]{null, SPACE_A}) {
                    GovernedVersions.LookupFailedException reported = assertThrows(GovernedVersions.LookupFailedException.class,
                            () -> GovernedVersions.resolve(version(NP_1, space)));
                    assertSame(failure, reported.getCause());
                    assertTrue(reported.getMessage().startsWith("The query "), reported.getMessage());
                    assertTrue(reported.getMessage().contains(" was not answered"), reported.getMessage());
                }
            }
        }
    }

    @Test
    void networkLookupsReportAQueryWithoutAResponse() throws Exception {
        try (MockedStatic<QueryAccess> queries = mockStatic(QueryAccess.class)) {
            // The replaced query access gives null for a query nothing is set up for.
            assertThrows(GovernedVersions.LookupFailedException.class, () -> GovernedVersions.resolve(version(NP_1, null)));
        }
    }

    /**
     * Without the version that was reached it cannot be told whether it hands the definition
     * over. The lookups of the network do not take that for the end of the resolution.
     */
    @Test
    void networkLookupsReportANanopublicationThatCannotBeRetrieved() throws Exception {
        try (MockedStatic<QueryAccess> queries = mockStatic(QueryAccess.class);
             MockedStatic<GetNanopub> registries = mockStatic(GetNanopub.class)) {
            answerOf(queries, GovernedVersions.getSupersedesQueryRef(NP_1), heads(NP_2));

            GovernedVersions.LookupFailedException reported = assertThrows(GovernedVersions.LookupFailedException.class,
                    () -> GovernedVersions.resolve(version(NP_1, null)));
            assertEquals("The nanopublication <" + NP_2 + "> could not be retrieved", reported.getMessage());

            IllegalStateException failure = new IllegalStateException("registries not reachable");
            registries.when(() -> GetNanopub.get(NP_2)).thenThrow(failure);
            reported = assertThrows(GovernedVersions.LookupFailedException.class, () -> GovernedVersions.resolve(version(NP_1, null)));
            assertSame(failure, reported.getCause());
        }
    }

    @Test
    void lookupsCanTakeNanopublicationsFromElsewhere() throws Exception {
        Nanopub v2 = version(NP_2, null);
        List<String> asked = new ArrayList<>();
        GovernedVersions.Lookups lookups = GovernedVersions.lookups(npId -> {
            asked.add(npId);
            return v2;
        });
        try (MockedStatic<QueryAccess> queries = mockStatic(QueryAccess.class);
             MockedStatic<GetNanopub> registries = mockStatic(GetNanopub.class)) {
            answerOf(queries, GovernedVersions.getSupersedesQueryRef(NP_1), heads(NP_2));

            assertEquals(new GovernedVersions.Resolution(NP_2, null), GovernedVersions.resolve(version(NP_1, null), lookups));
            assertEquals(List.of(NP_2), asked);
            registries.verify(() -> GetNanopub.get(anyString()), never());
        }
    }

}
