package org.nanopub.templates;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.nanopub.Nanopub;
import org.nanopub.extra.server.GetNanopub;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;

/**
 * Tests for the resolvers that {@link NanopubResolver} gives.
 */
class NanopubResolverTest {

    private static final String CODE = "RAEFAt-QcFK0ZhqfvlsmS10BnzGJA0xwOICZXkO-ai87k";

    private final Nanopub nanopub = mock(Nanopub.class);

    private Nanopub retrieve(String id) {
        try (MockedStatic<GetNanopub> network = mockStatic(GetNanopub.class)) {
            network.when(() -> GetNanopub.get(CODE)).thenReturn(nanopub);
            return NanopubResolver.DEFAULT.getNanopub(id);
        }
    }

    @Test
    void nanopublicationIsRetrievedByItsUriOrArtifactCode() {
        assertSame(nanopub, retrieve("https://w3id.org/np/" + CODE));
        assertSame(nanopub, retrieve("http://purl.org/np/" + CODE));
        assertSame(nanopub, retrieve(CODE));
    }

    @Test
    void nanopublicationIsRetrievedByAnIriWithinIt() {
        // A template is named by its node where it has one of its own:
        assertSame(nanopub, retrieve("https://w3id.org/np/" + CODE + "/template"));
        assertSame(nanopub, retrieve("https://w3id.org/np/" + CODE + "/templateVersion"));
        assertSame(nanopub, retrieve("http://purl.org/np/" + CODE + "#assertion"));
    }

    @Test
    void nothingIsRetrievedWithoutAnArtifactCode() {
        try (MockedStatic<GetNanopub> network = mockStatic(GetNanopub.class)) {
            assertNull(NanopubResolver.DEFAULT.getNanopub("https://example.org/not-a-nanopub"));
            assertNull(NanopubResolver.DEFAULT.getNanopub("RAtooShort"));
            assertNull(NanopubResolver.DEFAULT.getNanopub(null));
            network.verifyNoInteractions();
        }
    }

    @Test
    void givenRegistriesAreAskedInPlaceOfTheDefaultOnes() {
        List<String> registries = List.of("https://registry.example.org/");
        try (MockedStatic<GetNanopub> network = mockStatic(GetNanopub.class)) {
            network.when(() -> GetNanopub.get(CODE, registries)).thenReturn(nanopub);
            NanopubResolver resolver = NanopubResolver.forRegistries(registries);

            assertSame(nanopub, resolver.getNanopub("https://w3id.org/np/" + CODE + "/template"));
            assertNull(resolver.getNanopub("https://example.org/not-a-nanopub"));
            network.verify(() -> GetNanopub.get(CODE), never());
        }
    }

    // ---------- nanopublications at hand ----------

    private static final String LOCAL_CODE = TemplateComplianceCheckerTest.QUERY;

    @Test
    void nanopublicationAtHandIsFoundWithoutAskingForIt() throws Exception {
        Nanopub local = TemplateComplianceCheckerTest.load(LOCAL_CODE);
        List<String> askedFor = new ArrayList<>();
        NanopubResolver resolver = NanopubResolver.forNanopubs(List.of(local), id -> {
            askedFor.add(id);
            return nanopub;
        });

        String uri = local.getUri().stringValue();
        assertSame(local, resolver.getNanopub(uri));
        // By an IRI within it, as a template is named by its node, and by its artifact code:
        assertSame(local, resolver.getNanopub(uri + "/template"));
        assertSame(local, resolver.getNanopub(uri + "#assertion"));
        assertSame(local, resolver.getNanopub(LOCAL_CODE));
        assertSame(local, resolver.getNanopub("http://purl.org/np/" + LOCAL_CODE));
        assertTrue(askedFor.isEmpty(), askedFor.toString());

        // All others are asked for:
        assertSame(nanopub, resolver.getNanopub("https://w3id.org/np/" + CODE));
        assertEquals(List.of("https://w3id.org/np/" + CODE), askedFor);
    }

    @Test
    void nothingElseIsRetrievedWithNoneAsTheFallback() throws Exception {
        NanopubResolver resolver = NanopubResolver.forNanopubs(List.of(TemplateComplianceCheckerTest.load(LOCAL_CODE)), NanopubResolver.NONE);
        assertNull(resolver.getNanopub("https://w3id.org/np/" + CODE));
        assertNull(resolver.getNanopub(null));
    }

    @Test
    void nanopublicationsOfFilesAreFound() throws Exception {
        File file = TemplateComplianceCheckerTest.resourceFile(LOCAL_CODE);
        NanopubResolver resolver = NanopubResolver.forFiles(List.of(file), NanopubResolver.NONE);

        Nanopub found = resolver.getNanopub(LOCAL_CODE);
        assertEquals(TemplateComplianceCheckerTest.load(LOCAL_CODE).getUri(), found.getUri());
        assertNull(resolver.getNanopub("https://w3id.org/np/" + CODE));
    }

    @Test
    void fileThatCannotBeReadIsReported() {
        File missing = new File("no-such-file.trig");
        assertThrows(IOException.class, () -> NanopubResolver.forFiles(List.of(missing), NanopubResolver.NONE));
    }

}
