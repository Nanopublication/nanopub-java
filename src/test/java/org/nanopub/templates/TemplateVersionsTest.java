package org.nanopub.templates;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.nanopub.Nanopub;
import org.nanopub.NanopubImpl;
import org.nanopub.extra.services.ApiResponse;
import org.nanopub.extra.services.ApiResponseEntry;
import org.nanopub.extra.services.GovernedVersions;
import org.nanopub.extra.services.QueryRef;
import org.nanopub.vocabulary.NTEMPLATE;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.nanopub.templates.TemplateComplianceCheckerTest.RESOURCES;

/**
 * Tests for the version a template is used at: the version a request names, or the latest
 * version if it names the version-independent IRI of the template. The lookups for the
 * latest version are given by the tests, so nothing is asked of the network.
 */
class TemplateVersionsTest {

    private static final String SPACE = "https://example.org/space";
    private static final String ME = "https://orcid.org/0000-0000-0000-0001";

    private static final String V1 = np("01");
    private static final String V2 = np("02");
    private static final String V3 = np("03");
    // The version-independent IRI is minted in the nanopublication of the first version.
    private static final String KIND = V1 + "/templateKind";

    private static String np(String suffix) {
        return "https://w3id.org/np/RA" + "V".repeat(41) + suffix;
    }

    private static String node(String npId) {
        return npId + "/template";
    }

    /**
     * A version of a template with one placeholder, {@code name}. The predicate of its one
     * statement tells the versions apart in what is filled. Its subject is what the graph
     * of the template has to be about.
     */
    private static Nanopub version(String npId, String type, String kind, String space) throws Exception {
        String trig = """
                @prefix this: <%1$s> .
                @prefix sub: <%1$s/> .
                @prefix np: <http://www.nanopub.org/nschema#> .
                @prefix dct: <http://purl.org/dc/terms/> .
                @prefix npx: <http://purl.org/nanopub/x/> .
                @prefix nt: <https://w3id.org/np/o/ntemplate/> .
                @prefix gen: <https://w3id.org/kpxl/gen/terms/> .
                @prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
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
                  sub:template a nt:%2$s ; rdfs:label "A template" ; nt:hasStatement sub:st1 %3$s%4$s.
                  sub:st1 rdf:subject %6$s ; rdf:predicate <http://example.com/in-%5$s> ; rdf:object sub:name .
                  sub:name a nt:LiteralPlaceholder ; rdfs:label "the name" .
                }
                sub:provenance {
                  sub:assertion prov:wasAttributedTo <https://orcid.org/0000-0000-0000-0000> .
                }
                sub:pubinfo {
                  this: dct:created "2026-11-11T00:00:00Z"^^xsd:dateTime ; npx:embeds sub:template .
                }
                """.formatted(npId, type, kind == null ? "" : "; dct:isVersionOf <" + kind + "> ", space == null ? "" : "; gen:governedBy <" + space + "> ",
                npId.substring(npId.length() - 2),
                type.equals("ProvenanceTemplate") ? "nt:ASSERTION" : type.equals("PubinfoTemplate") ? "nt:NANOPUB" : "<http://example.com/subject>");
        return new NanopubImpl(trig, RDFFormat.TRIG);
    }

    private static ApiResponse governed(String npId, String mode) {
        ApiResponse response = new ApiResponse();
        ApiResponseEntry entry = new ApiResponseEntry();
        entry.add("version", node(npId));
        entry.add("np", npId);
        entry.add("mode", mode);
        response.getData().add(entry);
        return response;
    }

    private static ApiResponse head(String npId) {
        ApiResponse response = new ApiResponse();
        ApiResponseEntry entry = new ApiResponseEntry();
        entry.add("latest", npId);
        response.getData().add(entry);
        return response;
    }

    private final Map<String, Nanopub> nanopubs = new HashMap<>();
    private final NanopubResolver resolver = id -> {
        String code = LocalNanopubs.getArtifactCode(id);
        return nanopubs.containsKey(code) ? nanopubs.get(code) : RESOURCES.getNanopub(id);
    };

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
            Nanopub np = resolver.getNanopub(npId);
            if (np == null) throw new GovernedVersions.LookupFailedException("The nanopublication <" + npId + "> could not be retrieved");
            return np;
        }

    };

    private void put(Nanopub np) {
        nanopubs.put(LocalNanopubs.getArtifactCode(np.getUri().stringValue()), np);
    }

    // Two governed versions of an assertion template, the second one being the latest.
    private void governedVersions() throws Exception {
        put(version(V1, "AssertionTemplate", KIND, SPACE));
        put(version(V2, "AssertionTemplate", KIND, SPACE));
        responses.put(GovernedVersions.getQueryRef(KIND, SPACE, V1).getAsUrlString(), governed(V2, "governed"));
        responses.put(GovernedVersions.getQueryRef(KIND, SPACE, V2).getAsUrlString(), governed(V2, "governed"));
    }

    private TemplateFiller filler() {
        return new TemplateFiller(resolver, lookups);
    }

    private static FillRequest request(String template) {
        return new FillRequest(template).setCreator(SimpleValueFactory.getInstance().createIRI(ME)).setCreationTime(new Date(0)).set("name", "Apple");
    }

    private List<String> problems(FillRequest request) {
        return assertThrows(TemplateFillException.class, () -> filler().fill(request)).getProblems();
    }

    private static Set<String> links(Nanopub np, IRI predicate) {
        Set<String> links = new TreeSet<>();
        for (Statement st : np.getPubinfo()) {
            if (st.getPredicate().equals(predicate)) links.add(st.getObject().stringValue());
        }
        return links;
    }

    private static Set<String> predicates(Set<Statement> statements) {
        Set<String> predicates = new TreeSet<>();
        for (Statement st : statements) predicates.add(st.getPredicate().stringValue());
        return predicates;
    }

    @Test
    void versionThatIsNamedIsUsedAlsoIfThereIsALaterOne() throws Exception {
        governedVersions();
        for (String named : List.of(node(V1), V1)) {
            Nanopub np = filler().fill(request(named));

            assertEquals(Set.of(node(V1)), links(np, NTEMPLATE.WAS_CREATED_FROM_TEMPLATE));
            assertEquals(Set.of("http://example.com/in-01"), predicates(np.getAssertion()));
        }
        // Nothing is looked up for a version.
        assertEquals(List.of(), asked);
        assertTrue(filler().namesVersion(node(V1)));
        assertTrue(filler().namesVersion(V1));
    }

    @Test
    void versionIndependentIriGivesTheLatestVersion() throws Exception {
        governedVersions();

        Nanopub np = filler().fill(request(KIND));

        assertEquals(Set.of(node(V2)), links(np, NTEMPLATE.WAS_CREATED_FROM_TEMPLATE));
        assertEquals(Set.of("http://example.com/in-02"), predicates(np.getAssertion()));
        assertEquals(1, asked.size());
        assertEquals(GovernedVersions.GET_LATEST_GOVERNED_VERSION, asked.get(0).getQueryId());
        assertFalse(filler().namesVersion(KIND));
    }

    @Test
    void latestVersionIsLookedUpOnceByAFiller() throws Exception {
        governedVersions();
        TemplateFiller filler = filler();

        filler.fill(request(KIND));
        filler.fill(request(KIND));

        assertEquals(1, asked.size());
        assertEquals(node(V2), filler.getTemplate(KIND, false).getId());
    }

    @Test
    void versionThatIsNotGovernedFollowsItsSupersedesChain() throws Exception {
        put(version(V1, "AssertionTemplate", KIND, null));
        put(version(V2, "AssertionTemplate", KIND, null));
        responses.put(GovernedVersions.getSupersedesQueryRef(V1).getAsUrlString(), head(V2));

        Nanopub np = filler().fill(request(KIND));

        // The query names the nanopublication only: the template is the one it has.
        assertEquals(Set.of(node(V2)), links(np, NTEMPLATE.WAS_CREATED_FROM_TEMPLATE));
    }

    @Test
    void handOverToASpaceIsFollowed() throws Exception {
        put(version(V1, "AssertionTemplate", KIND, null));
        put(version(V2, "AssertionTemplate", KIND, SPACE));
        put(version(V3, "AssertionTemplate", KIND, SPACE));
        responses.put(GovernedVersions.getSupersedesQueryRef(V1).getAsUrlString(), head(V2));
        responses.put(GovernedVersions.getQueryRef(KIND, SPACE, V2).getAsUrlString(), governed(V3, "governed"));

        assertEquals(Set.of(node(V3)), links(filler().fill(request(KIND)), NTEMPLATE.WAS_CREATED_FROM_TEMPLATE));
    }

    @Test
    void versionWithoutALaterOneIsTheLatest() throws Exception {
        put(version(V1, "AssertionTemplate", KIND, SPACE));
        // An answer without a candidate:
        responses.put(GovernedVersions.getQueryRef(KIND, SPACE, V1).getAsUrlString(), new ApiResponse());

        assertEquals(Set.of(node(V1)), links(filler().fill(request(KIND)), NTEMPLATE.WAS_CREATED_FROM_TEMPLATE));
    }

    @Test
    void latestVersionCanBeAskedForByARequestThatNamesAVersion() throws Exception {
        governedVersions();

        Nanopub np = filler().fill(request(node(V1)).setLatestTemplateVersion(true));

        assertEquals(Set.of(node(V2)), links(np, NTEMPLATE.WAS_CREATED_FROM_TEMPLATE));
        // A filler that has looked it up still gives the version named to a request that names it.
        TemplateFiller filler = filler();
        filler.fill(request(node(V1)).setLatestTemplateVersion(true));
        assertEquals(Set.of(node(V1)), links(filler.fill(request(node(V1))), NTEMPLATE.WAS_CREATED_FROM_TEMPLATE));
    }

    @Test
    void lookupThatFailsGivesNoNanopublication() throws Exception {
        put(version(V1, "AssertionTemplate", KIND, SPACE));
        put(version(V2, "AssertionTemplate", KIND, SPACE));
        // No answer to the query: the version at hand is not used in the place of the latest.

        assertEquals(List.of("The latest version of the template <" + KIND + "> cannot be looked up: The query "
                + GovernedVersions.GET_LATEST_GOVERNED_VERSION + " was not answered: no instance reachable"), problems(request(KIND)));
        assertEquals(1, problems(request(node(V1)).setLatestTemplateVersion(true)).size());
        // The version itself can still be used.
        assertEquals(Set.of(node(V1)), links(filler().fill(request(node(V1))), NTEMPLATE.WAS_CREATED_FROM_TEMPLATE));
    }

    @Test
    void versionAlongAHandOverThatCannotBeRetrievedIsAFailure() throws Exception {
        put(version(V1, "AssertionTemplate", KIND, null));
        responses.put(GovernedVersions.getSupersedesQueryRef(V1).getAsUrlString(), head(V2));

        assertEquals(List.of("The latest version of the template <" + KIND + "> cannot be looked up: The nanopublication <" + V2 + "> could not be retrieved"),
                problems(request(KIND)));
    }

    @Test
    void latestVersionThatCannotBeRetrievedIsAFailure() throws Exception {
        put(version(V1, "AssertionTemplate", KIND, SPACE));
        responses.put(GovernedVersions.getQueryRef(KIND, SPACE, V1).getAsUrlString(), governed(V2, "governed"));

        List<String> problems = problems(request(KIND));
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).startsWith("The latest version of the template <" + KIND + "> is <" + node(V2) + ">, which cannot be used"), problems.get(0));
    }

    @Test
    void iriThatNamesNeitherAVersionNorTheTemplateIsRefused() throws Exception {
        governedVersions();

        assertEquals(List.of("There is no template <" + V1 + "/nonsense>: the nanopublication <" + V1 + "> has the template <" + node(V1) + ">, a version of <" + KIND + ">"),
                problems(request(V1 + "/nonsense")));
        // The version-independent IRI of another template, in the nanopublication of this one:
        put(version(V3, "AssertionTemplate", null, null));
        assertEquals(List.of("There is no template <" + V3 + "/templateKind>: the nanopublication <" + V3 + "> has the template <" + node(V3) + ">"),
                problems(request(V3 + "/templateKind")));
        assertEquals(List.of(), asked);
    }

    @Test
    void versionIndependentIriWithoutAnArtifactCodeIsRefused() throws Exception {
        List<String> problems = problems(request("https://example.org/templates/thing"));

        assertEquals(List.of("The template <https://example.org/templates/thing> cannot be found by this IRI: it has no artifact code, and so does not say"
                + " which nanopublication the template is in. Name a version of the template instead"), problems);
    }

    @Test
    void provenanceAndPublicationInfoTemplatesAreUsedAtTheirLatestVersionToo() throws Exception {
        governedVersions();
        String pr1 = np("11"), pr2 = np("12"), pi1 = np("21"), pi2 = np("22");
        String prKind = pr1 + "/templateKind", piKind = pi1 + "/templateKind";
        put(version(pr1, "ProvenanceTemplate", prKind, SPACE));
        put(version(pr2, "ProvenanceTemplate", prKind, SPACE));
        put(version(pi1, "PubinfoTemplate", piKind, null));
        put(version(pi2, "PubinfoTemplate", piKind, null));
        responses.put(GovernedVersions.getQueryRef(prKind, SPACE, pr1).getAsUrlString(), governed(pr2, "governed"));
        responses.put(GovernedVersions.getSupersedesQueryRef(pi1).getAsUrlString(), head(pi2));

        FillRequest request = request(node(V1)).setProvenanceTemplate(prKind);
        request.getProvenanceValues().set("name", "Pear");
        request.addPubinfoTemplate(piKind).set("name", "Plum");
        Nanopub np = filler().fill(request);

        assertEquals(Set.of(node(V1)), links(np, NTEMPLATE.WAS_CREATED_FROM_TEMPLATE));
        assertEquals(Set.of(node(pr2)), links(np, NTEMPLATE.WAS_CREATED_FROM_PROVENANCE_TEMPLATE));
        assertTrue(links(np, NTEMPLATE.WAS_CREATED_FROM_PUBINFO_TEMPLATE).contains(node(pi2)), links(np, NTEMPLATE.WAS_CREATED_FROM_PUBINFO_TEMPLATE).toString());
        assertFalse(links(np, NTEMPLATE.WAS_CREATED_FROM_PUBINFO_TEMPLATE).contains(node(pi1)));
        assertEquals(Set.of("http://example.com/in-12"), predicates(np.getProvenance()));
        // The value given as piparam1_name is the one of the latest version.
        assertTrue(predicates(np.getPubinfo()).contains("http://example.com/in-22"), predicates(np.getPubinfo()).toString());

        // A value that is missing is named by the number the template has in the request.
        FillRequest incomplete = request(node(V1));
        incomplete.addPubinfoTemplate(piKind);
        assertTrue(problems(incomplete).stream().anyMatch(p -> p.contains("piparam1_name")), problems(incomplete).toString());
    }

    // ---------- the command ----------

    @TempDir
    Path tempDir;

    private final ByteArrayOutputStream output = new ByteArrayOutputStream();
    private final ByteArrayOutputStream errors = new ByteArrayOutputStream();

    private FillTemplate command(String... requests) {
        FillTemplate command = new FillTemplate(List.of(requests), List.of());
        command.setOutput(output);
        command.setErrorOutput(new PrintStream(errors, true));
        command.setResolver(resolver);
        command.setVersionLookups(lookups);
        command.setProfileFile(tempDir.resolve("no-profile.yaml").toFile());
        command.setCreator(ME);
        return command;
    }

    @Test
    void commandSaysWhichVersionItUsed() throws Exception {
        governedVersions();
        String request = "{\"template\": \"" + KIND + "\", \"param_name\": \"Apple\"}";

        assertEquals(0, command(request, request).run(), errors.toString());

        assertEquals("Template <" + KIND + ">: its latest version is used, <" + node(V2) + ">\n", errors.toString().replace("\r\n", "\n"));
        assertTrue(output.toString().contains("VV02/template"), output.toString());
        assertFalse(output.toString().contains("VV01/template>"), output.toString());
    }

    @Test
    void commandSaysNothingAboutAVersionThatIsNamed() throws Exception {
        governedVersions();

        assertEquals(0, command("{\"template\": \"" + node(V1) + "\", \"param_name\": \"Apple\"}").run(), errors.toString());
        assertEquals("", errors.toString());

        assertEquals(0, command("{\"template\": \"" + node(V1) + "\", \"template-version\": \"latest\", \"param_name\": \"Apple\"}").run(), errors.toString());
        assertEquals("Template <" + node(V1) + ">: its latest version is used, <" + node(V2) + ">\n", errors.toString().replace("\r\n", "\n"));
    }

    @Test
    void commandStopsIfTheLatestVersionCannotBeLookedUp() throws Exception {
        put(version(V1, "AssertionTemplate", KIND, SPACE));

        assertEquals(1, command("{\"template\": \"" + KIND + "\", \"param_name\": \"Apple\"}").run());

        assertEquals("", output.toString());
        assertTrue(errors.toString().contains("- The latest version of the template <" + KIND + "> cannot be looked up: "), errors.toString());
    }

    @Test
    void parametersAreThoseOfTheLatestVersion() throws Exception {
        governedVersions();
        FillTemplate command = command();
        command.setParamsOf(KIND);

        assertEquals(0, command.run(), errors.toString());

        String text = output.toString();
        assertTrue(text.contains("<" + node(V2) + ">"), text);
        assertTrue(text.contains("This is the latest version of <" + KIND + ">."), text);
        // The request to fill in names the template as it was named, and so stays with the latest version.
        assertTrue(text.contains("\"template\": \"" + KIND + "\""), text);

        output.reset();
        FillTemplate ofVersion = command();
        ofVersion.setParamsOf(node(V1));
        assertEquals(0, ofVersion.run(), errors.toString());
        assertTrue(output.toString().contains("\"template\": \"" + node(V1) + "\""), output.toString());
        assertFalse(output.toString().contains("latest version"), output.toString());

        FillTemplate ofNothing = command();
        ofNothing.setParamsOf(V1 + "/nonsense");
        assertEquals(1, ofNothing.run());
        assertTrue(errors.toString().startsWith("NO PARAMETERS: There is no template <" + V1 + "/nonsense>"), errors.toString());
    }

}
