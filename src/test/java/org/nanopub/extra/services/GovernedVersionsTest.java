package org.nanopub.extra.services;

import org.eclipse.rdf4j.rio.RDFFormat;
import org.junit.jupiter.api.Test;
import org.nanopub.MalformedNanopubException;
import org.nanopub.Nanopub;
import org.nanopub.NanopubImpl;

import java.io.File;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class GovernedVersionsTest {

    /**
     * The two fixtures are hand-built, unsigned, and carry placeholder artifact codes: they are
     * there to exercise the reading of a governance declaration, not to be valid
     * nanopublications of the network.
     */
    private static Nanopub load(String fileName) throws MalformedNanopubException, IOException {
        return new NanopubImpl(new File("src/test/resources/" + fileName), RDFFormat.TRIG);
    }

    private static String urlEncode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    @Test
    void findsGovernedRefOfEmbeddedDefinition() throws Exception {
        GovernedVersions.GovernedRef ref = GovernedVersions.findGovernedRef(load("np-governed-definition.trig"));

        assertNotNull(ref);
        assertEquals("https://w3id.org/np/RAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA/templateKind", ref.getVersionIndependentIri());
        assertEquals("https://w3id.org/spaces/knowledgepixels/nanoarguments", ref.getSpace());
        assertEquals("https://w3id.org/np/RAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA", ref.getNanopubId());
    }

    @Test
    void findsNoGovernedRefWithoutGovernedBy() throws Exception {
        assertNull(GovernedVersions.findGovernedRef(load("np-nongoverned-definition.trig")));
    }

    @Test
    void findsNoGovernedRefForNullNanopub() {
        assertNull(GovernedVersions.findGovernedRef(null));
    }

    @Test
    void queryRefCarriesVersionIndependentIriSpaceAndPin() {
        String url = GovernedVersions.getQueryRef("https://example.org/kind", "https://example.org/space",
                "https://example.org/np/RAp").getAsUrlString();

        assertTrue(url.contains(GovernedVersions.GET_LATEST_GOVERNED_VERSION));
        assertTrue(url.contains("kind=" + urlEncode("https://example.org/kind")));
        assertTrue(url.contains("space=" + urlEncode("https://example.org/space")));
        assertTrue(url.contains("pin=" + urlEncode("https://example.org/np/RAp")));
    }

    @Test
    void queryRefOfGovernedRefIsPinnedAtItsNanopub() throws Exception {
        GovernedVersions.GovernedRef ref = GovernedVersions.findGovernedRef(load("np-governed-definition.trig"));

        String url = GovernedVersions.getQueryRef(ref).getAsUrlString();
        assertEquals(GovernedVersions.getQueryRef(ref.getVersionIndependentIri(), ref.getSpace(), ref.getNanopubId()).getAsUrlString(), url);
        assertTrue(url.contains("pin=" + urlEncode("https://w3id.org/np/RAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA")));
    }

    @Test
    void readsVersionAndNanopubOffResponse() {
        ApiResponse response = new ApiResponse();
        ApiResponseEntry entry = new ApiResponseEntry();
        entry.add("version", "https://example.org/np/RAe/template");
        entry.add("np", "https://example.org/np/RAe");
        response.getData().add(entry);

        assertEquals("https://example.org/np/RAe/template", GovernedVersions.getVersionIri(response));
        assertEquals("https://example.org/np/RAe", GovernedVersions.getVersionNanopubIri(response));
    }

    @Test
    void readsNothingOffEmptyOrMissingResponse() {
        assertNull(GovernedVersions.getVersionIri(null));
        assertNull(GovernedVersions.getVersionNanopubIri(null));
        assertNull(GovernedVersions.getVersionIri(new ApiResponse()));
        assertNull(GovernedVersions.getVersionNanopubIri(new ApiResponse()));
    }

}
