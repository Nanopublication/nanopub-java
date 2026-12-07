package org.nanopub.templates;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.nanopub.templates.TemplateComplianceCheckerTest.RESOURCES;

/**
 * Tests for {@link TemplateParams}.
 */
class TemplateParamsTest {

    private static final String QUERY_TEMPLATE = "RAEFAt-QcFK0ZhqfvlsmS10BnzGJA0xwOICZXkO-ai87k";
    private static final String CITATION_TEMPLATE = "RAiTfCYCViuGzC_g3oe1xqtAwv4_I0SeOVwG9wIELTrD4";
    private static final String TEMPLATE_TEMPLATE = "RAgeON_vGgJCt5E4DPMi0eOPaGwNv9tbfFTRZtBwdQL0w";

    private static Map<String, TemplateParams.Param> paramsOf(String template) throws Exception {
        return TemplateParams.of(new Template(template, RESOURCES)).stream().collect(Collectors.toMap(TemplateParams.Param::name, p -> p));
    }

    @Test
    void parametersAreListedInTheOrderOfTheTemplate() throws Exception {
        List<String> names = TemplateParams.of(new Template(QUERY_TEMPLATE, RESOURCES)).stream().map(TemplateParams.Param::name).toList();

        assertEquals(List.of("query", "title", "description", "endpoint", "license", "sparql"), names);
    }

    @Test
    void parameterIsRequiredIfAStatementNeedsItAndItHasNoDefault() throws Exception {
        Map<String, TemplateParams.Param> params = paramsOf(QUERY_TEMPLATE);

        assertTrue(params.get("title").required());
        assertNull(params.get("title").defaultValue());
        assertEquals("", params.get("title").skeletonValue());
        assertEquals("title of the query", params.get("title").label());
        // A default value stands in for one that is not given:
        assertFalse(params.get("endpoint").required());
        assertEquals("https://w3id.org/np/l/nanopub-query-1.1/repo/full", params.get("endpoint").defaultValue());
        assertEquals("https://w3id.org/np/l/nanopub-query-1.1/repo/full", params.get("endpoint").skeletonValue());
    }

    @Test
    void kindSaysWhatTheTextOfAValueStandsFor() throws Exception {
        Map<String, TemplateParams.Param> params = paramsOf(QUERY_TEMPLATE);

        assertTrue(params.get("query").kind().startsWith("a name for a resource"), params.get("query").kind());
        assertEquals("a text", params.get("title").kind());
        assertEquals("a text, which can be long", params.get("description").kind());
        assertEquals("a SPARQL query", params.get("sparql").kind());
        assertEquals("an IRI", params.get("endpoint").kind());
    }

    @Test
    void valuesOfARestrictedChoiceAreListedWithTheirLabels() throws Exception {
        TemplateParams.Param license = paramsOf(TemplateFiller.LICENSE_PUBINFO_TEMPLATE).get("license");

        assertEquals("one of the listed values", license.kind());
        assertEquals(3, license.possibleValues().size());
        assertEquals("Attribution 4.0 International (CC BY 4.0)", license.possibleValues().get("https://creativecommons.org/licenses/by/4.0/"));
        assertEquals("https://creativecommons.org/licenses/by/4.0/", license.defaultValue());
        assertFalse(license.required());
    }

    @Test
    void valuesOfARestrictedChoiceAreAlsoThoseOfTheNanopublicationsNamed() throws Exception {
        TemplateParams.Param cites = paramsOf(CITATION_TEMPLATE).get("cites");

        // The label goes on after the dash to say what the relation means.
        assertEquals("cites", cites.possibleValues().get("http://purl.org/spar/cito/cites"));
        assertTrue(cites.possibleValues().size() > 10);
        assertTrue(cites.required());
        assertTrue(cites.repeatable());
    }

    @Test
    void parameterOfAStatementThatIsNotRepeatedIsNotRepeatable() throws Exception {
        Map<String, TemplateParams.Param> params = paramsOf(CITATION_TEMPLATE);

        assertFalse(params.get("work").repeatable());
        assertTrue(params.get("citing").repeatable());
    }

    @Test
    void defaultThatIsNotATextIsSaidInWords() throws Exception {
        TemplateParams.Param agent = paramsOf(TemplateFiller.DEFAULT_PROVENANCE_TEMPLATE).get("agent");

        assertEquals("the creator", agent.defaultNote());
        assertNull(agent.defaultValue());
        assertFalse(agent.required());
        // Given as an empty text, the default would not be taken:
        assertNull(agent.skeletonValue());
    }

    @Test
    void sourcesAFormLooksValuesUpAtAreNamed() throws Exception {
        Map<String, TemplateParams.Param> params = paramsOf(TEMPLATE_TEMPLATE);

        assertEquals(1, params.get("governingSpace").lookupApis().size());
        assertTrue(params.get("governingSpace").kind().contains("a form offers a search"), params.get("governingSpace").kind());
        assertTrue(params.get("tlabel").lookupApis().isEmpty());
        assertFalse(params.get("governingSpace").required());
        assertTrue(params.get("templateKind").kind().contains("introduces the resource"), params.get("templateKind").kind());
    }

    @Test
    void templateWithoutPlaceholdersHasNoParameters() throws Exception {
        assertTrue(TemplateParams.of(new Template(TemplateFiller.CREATOR_PUBINFO_TEMPLATE, RESOURCES)).isEmpty());
    }

}
