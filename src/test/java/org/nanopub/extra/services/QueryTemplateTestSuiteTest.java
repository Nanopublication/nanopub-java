package org.nanopub.extra.services;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.vocabulary.DCTERMS;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.eclipse.rdf4j.query.parser.sparql.SPARQLParser;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.nanopub.NanopubCreator;
import org.nanopub.testsuite.NanopubTestSuite;
import org.nanopub.testsuite.QueryTestCase;
import org.nanopub.vocabulary.KPXL_GRLC;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the query cases of the nanopublication test suite with {@link QueryTemplate}: the
 * placeholders a query has, what their names say about them, and what the query expands to
 * for given parameter values. The format of the cases is described in the {@code queries}
 * folder of the test suite.
 */
class QueryTemplateTestSuiteTest {

    private static final ValueFactory vf = SimpleValueFactory.getInstance();
    private static final String NANOPUB_URI = "https://w3id.org/np/RAaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";

    private static JsonObject read(QueryTestCase queryCase) {
        try {
            return JsonParser.parseString(queryCase.readText()).getAsJsonObject();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    static Stream<Arguments> queries() {
        return NanopubTestSuite.getLatest().getQueryCases().stream().map(c -> Arguments.of(c.getName(), read(c)));
    }

    static Stream<Arguments> expansions() {
        List<Arguments> expansions = new ArrayList<>();
        for (QueryTestCase queryCase : NanopubTestSuite.getLatest().getQueryCases()) {
            JsonObject json = read(queryCase);
            JsonArray array = json.getAsJsonArray("expansions");
            for (int i = 0; i < array.size(); i++) {
                JsonObject expansion = array.get(i).getAsJsonObject();
                String description = expansion.has("description") ? expansion.get("description").getAsString() : "";
                expansions.add(Arguments.of(queryCase.getName() + " " + (i + 1) + ": " + description, json.get("sparql").getAsString(), expansion));
            }
        }
        return expansions.stream();
    }

    // A query template for the given SPARQL, in a nanopublication made for it.
    private static QueryTemplate query(String sparql) throws Exception {
        NanopubCreator creator = new NanopubCreator(NANOPUB_URI);
        IRI query = vf.createIRI(NANOPUB_URI + "/query");
        creator.addAssertionStatement(query, RDF.TYPE, KPXL_GRLC.GRLC_QUERY);
        creator.addAssertionStatement(query, KPXL_GRLC.SPARQL, vf.createLiteral(sparql));
        creator.addProvenanceStatement(DCTERMS.CREATOR, vf.createIRI("https://example.org/creator"));
        creator.addPubinfoStatement(DCTERMS.CREATED, vf.createLiteral("2026-01-01"));
        return new QueryTemplate(creator.finalizeNanopub());
    }

    // The test suite compares queries after each run of white space is made one space.
    private static String normalize(String sparql) {
        return sparql.replaceAll("\\s+", " ").strip();
    }

    @ParameterizedTest(name = "placeholders: {0}")
    @MethodSource("queries")
    void queryHasThePlaceholdersOfTheCase(String name, JsonObject json) throws Exception {
        QueryTemplate query = query(json.get("sparql").getAsString());

        Set<String> expected = new HashSet<>();
        for (JsonElement element : json.getAsJsonArray("placeholders")) {
            JsonObject placeholder = element.getAsJsonObject();
            String placeholderName = placeholder.get("name").getAsString();
            expected.add(placeholderName);
            assertEquals(placeholder.get("param").getAsString(), QueryTemplate.getParamName(placeholderName), placeholderName);
            assertEquals(placeholder.get("optional").getAsBoolean(), QueryTemplate.isOptionalPlaceholder(placeholderName), placeholderName);
            assertEquals(placeholder.get("multi").getAsBoolean(), QueryTemplate.isMultiPlaceholder(placeholderName), placeholderName);
            assertEquals(placeholder.get("iri").getAsBoolean(), QueryTemplate.isIriPlaceholder(placeholderName), placeholderName);
        }
        assertEquals(expected, new HashSet<>(query.getPlaceholdersList()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("expansions")
    void queryExpandsAsTheCaseSays(String name, String sparql, JsonObject expansion) throws Exception {
        QueryTemplate query = query(sparql);
        Map<String, List<String>> params = new HashMap<>();
        Multimap<String, String> given = ArrayListMultimap.create();
        for (Map.Entry<String, JsonElement> param : expansion.getAsJsonObject("params").entrySet()) {
            List<String> values = new ArrayList<>();
            for (JsonElement value : param.getValue().getAsJsonArray()) values.add(value.getAsString());
            params.put(param.getKey(), values);
            given.putAll(param.getKey(), values);
        }

        if (expansion.has("expanded")) {
            String expanded = query.expandQuery(params);
            assertEquals(normalize(expansion.get("expanded").getAsString()), normalize(expanded));
            // What a query expands to is a query:
            new SPARQLParser().parseQuery(expanded, null);
            assertDoesNotThrow(() -> QueryRequest.complete(query, given, null));
        } else {
            Set<String> missing = new HashSet<>();
            for (JsonElement element : expansion.getAsJsonArray("missing")) missing.add(element.getAsString());
            assertFalse(missing.isEmpty(), "a case has an expanded query or missing parameters");

            assertThrows(IllegalArgumentException.class, () -> query.expandQuery(params));
            MissingParameterException ex = assertThrows(MissingParameterException.class, () -> QueryRequest.complete(query, given, null));
            assertEquals(missing, new HashSet<>(ex.getMissingParams()));
        }
    }

}
