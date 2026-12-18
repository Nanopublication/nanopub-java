package org.nanopub.templates;

import org.junit.jupiter.api.Test;
import org.nanopub.Nanopub;
import org.nanopub.extra.services.ApiResponse;
import org.nanopub.extra.services.ApiResponseEntry;
import org.nanopub.extra.services.GovernedVersions;
import org.nanopub.extra.services.QueryRef;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for {@link TemplateNames}: what a short name is, and how a request that names a
 * template by one gets the IRI it stands for.
 */
class TemplateNamesTest {

    static final String SPACE = "https://w3id.org/spaces/example";
    static final String KIND = "https://w3id.org/np/RA0000000000000000000000000000000000000000001/evidence-item";
    static final String VERSION = "https://w3id.org/np/RA0000000000000000000000000000000000000000002";

    /**
     * A row of the answer of the query for the short names of a space.
     */
    static ApiResponseEntry row(String name, String template, String source) {
        ApiResponseEntry entry = new ApiResponseEntry();
        entry.add("name", name);
        entry.add("template", template);
        entry.add("source", source);
        entry.add("np", "https://w3id.org/np/RA0000000000000000000000000000000000000000009");
        return entry;
    }

    static ApiResponse answer(ApiResponseEntry... rows) {
        ApiResponse response = new ApiResponse();
        for (ApiResponseEntry row : rows) response.getData().add(row);
        return response;
    }

    // The answers to the queries, by the URL of the query; a query without an answer fails.
    private final Map<String, ApiResponse> responses = new HashMap<>();
    private final List<QueryRef> asked = new ArrayList<>();
    private final GovernedVersions.Lookups lookups = new GovernedVersions.Lookups() {

        @Override
        public ApiResponse query(QueryRef ref) {
            asked.add(ref);
            ApiResponse response = responses.get(ref.getAsUrlString());
            if (response == null) throw new GovernedVersions.LookupFailedException("The query " + ref.getQueryId() + " was not answered: no instance reachable");
            return response;
        }

        @Override
        public Nanopub nanopub(String npId) {
            throw new GovernedVersions.LookupFailedException("The nanopublication <" + npId + "> could not be retrieved");
        }

    };

    private void names(String name, ApiResponseEntry... rows) {
        responses.put(TemplateNames.getQueryRef(SPACE, name).getAsUrlString(), answer(rows));
    }

    private final List<String> reported = new ArrayList<>();

    @Test
    void nameHasLowercaseLettersDigitsAndSingleHyphens() {
        for (String name : List.of("claim", "evidence-item", "study-2-claims", "a", "x".repeat(40))) {
            assertTrue(TemplateNames.isName(name), name);
        }
        for (String other : List.of("", "Evidence-Item", "reported_claim", "2-claims", "claim.v2", "ex:claim", "ex/claim",
                "-claim", "claim-", "evidence--item", "claim ", "clаim", "x".repeat(41),
                "https://w3id.org/np/RA0000000000000000000000000000000000000000001", "RA0000000000000000000000000000000000000000001")) {
            assertFalse(TemplateNames.isName(other), other);
        }
        assertFalse(TemplateNames.isName(null));
    }

    @Test
    void spaceIsGivenByItsIriOrByItsPath() {
        assertEquals(SPACE, TemplateNames.getSpaceIri(SPACE));
        assertEquals(SPACE, TemplateNames.getSpaceIri("example"));
        assertEquals("https://w3id.org/spaces/example/group", TemplateNames.getSpaceIri("/example/group"));
        assertEquals("https://example.org/space", TemplateNames.getSpaceIri(" https://example.org/space "));
    }

    @Test
    void nameStandsForTheTemplateTheSpaceGivesItTo() throws Exception {
        names("evidence-item", row("evidence-item", KIND, "listed"));
        assertEquals(KIND, TemplateNames.resolve(SPACE, "evidence-item", lookups));
    }

    @Test
    void sameTemplateListedAndPinnedIsOneTemplate() throws Exception {
        names("evidence-item", row("evidence-item", KIND, "listed"), row("evidence-item", KIND, "pinned"));
        assertEquals(KIND, TemplateNames.resolve(SPACE, "evidence-item", lookups));
    }

    @Test
    void nameOfNoTemplateFails() {
        names("evidence-item");
        TemplateFillException ex = assertThrows(TemplateFillException.class, () -> TemplateNames.resolve(SPACE, "evidence-item", lookups));
        assertTrue(ex.getMessage().contains("gives the short name 'evidence-item' to no template"), ex.getMessage());
    }

    @Test
    void nameOfTwoTemplatesFailsAndNamesBoth() {
        names("evidence-item", row("evidence-item", KIND, "listed"), row("evidence-item", VERSION, "pinned"));
        TemplateFillException ex = assertThrows(TemplateFillException.class, () -> TemplateNames.resolve(SPACE, "evidence-item", lookups));
        assertTrue(ex.getMessage().contains("to more than one template"), ex.getMessage());
        assertTrue(ex.getMessage().contains(KIND) && ex.getMessage().contains(VERSION), ex.getMessage());
    }

    @Test
    void rowsForOtherNamesAndIllFormedNamesAreIgnored() throws Exception {
        // An answer is not trusted to hold only what was asked for.
        names("evidence-item", row("claim", VERSION, "pinned"), row("Evidence-Item", VERSION, "pinned"), row("evidence-item", KIND, "listed"));
        assertEquals(KIND, TemplateNames.resolve(SPACE, "evidence-item", lookups));
    }

    @Test
    void whatIsNoNameIsNotLookedUp() {
        TemplateFillException ex = assertThrows(TemplateFillException.class, () -> TemplateNames.resolve(SPACE, "Evidence-Item", lookups));
        assertTrue(ex.getMessage().contains("is not a short name"), ex.getMessage());
        assertTrue(asked.isEmpty());
    }

    @Test
    void queryThatIsNotAnsweredFails() {
        TemplateFillException ex = assertThrows(TemplateFillException.class, () -> TemplateNames.resolve(SPACE, "evidence-item", lookups));
        assertTrue(ex.getMessage().contains("cannot be looked up"), ex.getMessage());
    }

    @Test
    void allNamesOfASpaceAreListed() throws Exception {
        names(null, row("claim", VERSION, "pinned"), row("evidence-item", KIND, "listed"));
        List<TemplateNames.Entry> entries = TemplateNames.list(SPACE, null, lookups);
        assertEquals(List.of("claim", "evidence-item"), entries.stream().map(TemplateNames.Entry::name).toList());
        assertEquals("pinned", entries.get(0).source());
    }

    @Test
    void namesOfARequestAreReplacedByTheirIris() throws Exception {
        names("evidence-item", row("evidence-item", KIND, "listed"));
        names("license", row("license", VERSION, "pinned"));
        FillRequest request = new FillRequest("evidence-item").setImportSpace("example");
        request.getValues().set("claim", "http://example.com/claim");
        request.setProvenanceTemplate("https://w3id.org/np/RA0000000000000000000000000000000000000000003");
        request.addPubinfoTemplate("license").set("license", "https://creativecommons.org/licenses/by/4.0/");

        TemplateNames.resolve(request, null, lookups, reported::add);

        assertEquals(KIND, request.getTemplate());
        assertEquals("https://w3id.org/np/RA0000000000000000000000000000000000000000003", request.getProvenanceTemplate());
        assertEquals(List.of(VERSION), request.getPubinfoTemplates());
        // The values stay with their template.
        assertEquals("http://example.com/claim", request.toParams().get("param_claim"));
        assertEquals("https://creativecommons.org/licenses/by/4.0/", request.toParams().get("piparam1_license"));
        assertEquals(List.of("Template 'evidence-item' of the space <" + SPACE + ">: <" + KIND + ">",
                "Template 'license' of the space <" + SPACE + ">: <" + VERSION + ">"), reported);
    }

    @Test
    void spaceOfTheRequestGoesBeforeTheDefaultOne() throws Exception {
        names("evidence-item", row("evidence-item", KIND, "listed"));
        FillRequest request = new FillRequest("evidence-item").setImportSpace(SPACE);
        TemplateNames.resolve(request, "https://w3id.org/spaces/other", lookups, reported::add);
        assertEquals(KIND, request.getTemplate());

        FillRequest byDefault = new FillRequest("evidence-item");
        TemplateNames.resolve(byDefault, "example", lookups, reported::add);
        assertEquals(KIND, byDefault.getTemplate());
    }

    @Test
    void nameWithoutASpaceFails() {
        FillRequest request = new FillRequest("evidence-item");
        TemplateFillException ex = assertThrows(TemplateFillException.class, () -> TemplateNames.resolve(request, null, lookups, reported::add));
        assertTrue(ex.getMessage().contains("no space is given to look it up in"), ex.getMessage());
        assertTrue(asked.isEmpty());
    }

    @Test
    void requestWithoutNamesIsLeftAsItIsAndNothingIsAsked() throws Exception {
        FillRequest request = new FillRequest(VERSION).setImportSpace(SPACE);
        TemplateNames.resolve(request, null, lookups, reported::add);
        assertEquals(VERSION, request.getTemplate());
        assertTrue(asked.isEmpty());
        assertTrue(reported.isEmpty());
    }

    @Test
    void importSpaceIsAParameterOfARequest() throws Exception {
        FillRequest request = FillRequest.fromParams(Map.of("template", "evidence-item", "import-space", "example"));
        assertEquals("example", request.getImportSpace());
        assertEquals("example", request.toParams().get("import-space"));
    }

}
