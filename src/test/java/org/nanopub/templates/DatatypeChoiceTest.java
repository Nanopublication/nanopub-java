package org.nanopub.templates;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.vocabulary.XSD;
import org.junit.jupiter.api.Test;
import org.nanopub.vocabulary.NTEMPLATE;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for literal placeholders that list several datatypes with nt:hasDatatype: a literal of
 * any of them fits, and filling in takes the one chosen, or the default.
 */
class DatatypeChoiceTest {

    private static final ValueFactory vf = SimpleValueFactory.getInstance();
    private static final String NS = "http://purl.org/nanopub/temp/np001/";
    private static final IRI CREATOR = vf.createIRI("https://orcid.org/0000-0000-0000-0001");

    private static Template template(IRI... datatypes) throws Exception {
        return template(new IRI[]{NTEMPLATE.LITERAL_PLACEHOLDER}, datatypes);
    }

    private static Template template(IRI[] types, IRI... datatypes) throws Exception {
        TemplateBuilder b = new TemplateBuilder();
        IRI p = b.placeholder("value", types);
        for (IRI datatype : datatypes) b.add(p, NTEMPLATE.HAS_DATATYPE, datatype);
        return b.build();
    }

    private static IRI value() {
        return TemplateBuilder.local("value");
    }

    private static BindingContext context(Template template) {
        return BindingContext.forNewNanopub(template, NS, CREATOR);
    }

    private static List<Violation> violations(Template t, Value value) {
        return PlaceholderMatcher.of(t, value()).match(value, context(t)).violations();
    }

    // ---------- reading the template ----------

    @Test
    void severalDatatypesAreAChoiceWithStringAsDefault() throws Exception {
        Template t = template(XSD.INTEGER, XSD.STRING, XSD.DECIMAL);
        assertTrue(t.isDatatypeSelectable(value()));
        assertEquals(List.of(XSD.STRING, XSD.DECIMAL, XSD.INTEGER), t.getPossibleDatatypes(value()));
        assertEquals(XSD.STRING, t.getDatatype(value()));
    }

    @Test
    void withoutStringTheDefaultIsTheFirstInIriOrder() throws Exception {
        Template t = template(XSD.INTEGER, XSD.BOOLEAN, XSD.DATE);
        assertEquals(List.of(XSD.BOOLEAN, XSD.DATE, XSD.INTEGER), t.getPossibleDatatypes(value()));
        assertEquals(XSD.BOOLEAN, t.getDatatype(value()));
    }

    @Test
    void oneDatatypeIsNoChoice() throws Exception {
        Template t = template(XSD.INTEGER, XSD.INTEGER);
        assertFalse(t.isDatatypeSelectable(value()));
        assertNull(t.getPossibleDatatypes(value()));
        assertEquals(XSD.INTEGER, t.getDatatype(value()));
        assertNull(template().getPossibleDatatypes(value()));
    }

    @Test
    void datePlaceholderListsPrecisionsNotChoices() throws Exception {
        Template t = template(new IRI[]{NTEMPLATE.DATE_PLACEHOLDER}, XSD.DATE, XSD.GYEAR);
        assertFalse(t.isDatatypeSelectable(value()));
        assertNull(t.getDatatype(value()));
    }

    @Test
    void languageTagChoiceWins() throws Exception {
        Template t = template(new IRI[]{NTEMPLATE.LITERAL_PLACEHOLDER, NTEMPLATE.LANGUAGE_TAGGED_LITERAL_PLACEHOLDER}, XSD.STRING, XSD.INTEGER);
        assertFalse(t.isDatatypeSelectable(value()));
        assertNull(t.getDatatype(value()));
    }

    // ---------- matching ----------

    @Test
    void aLiteralOfAnyListedDatatypeFits() throws Exception {
        Template t = template(XSD.STRING, XSD.INTEGER, XSD.DECIMAL);
        assertEquals(List.of(), violations(t, vf.createLiteral("Alice")));
        assertEquals(List.of(), violations(t, vf.createLiteral("5", XSD.INTEGER)));
        assertEquals(List.of(), violations(t, vf.createLiteral("2.5", XSD.DECIMAL)));
        // A lexical form is checked against the literal's own datatype:
        assertEquals(List.of(), violations(t, vf.createLiteral("abc")));
    }

    @Test
    void anUnlistedDatatypeIsReported() throws Exception {
        Template t = template(XSD.STRING, XSD.INTEGER, XSD.DECIMAL);
        MatchResult result = PlaceholderMatcher.of(t, value()).match(vf.createLiteral("true", XSD.BOOLEAN), context(t));
        assertTrue(result.isBindable());
        assertEquals(1, result.violations().size());
        assertEquals(Violation.Kind.DATATYPE, result.violations().get(0).kind());
        assertEquals("The value of 'value' is of type xsd:boolean instead of one of xsd:string, xsd:decimal, xsd:integer",
                result.violations().get(0).message());
        // A language tag is not a datatype:
        assertEquals(Violation.Kind.LANGUAGE_TAG, violations(t, vf.createLiteral("Alice", "en")).get(0).kind());
    }

    @Test
    void anIllTypedValueOfAListedDatatypeIsReported() throws Exception {
        Template t = template(XSD.STRING, XSD.INTEGER);
        List<Violation> v = violations(t, vf.createLiteral("abc", XSD.INTEGER));
        assertEquals(1, v.size());
        assertEquals(Violation.Kind.ILL_TYPED, v.get(0).kind());
        assertEquals("Value 'abc' of 'value' is not a valid xsd:integer", v.get(0).message());
    }

    // ---------- filling in ----------

    @Test
    void fillingTakesTheChosenDatatypeOrTheDefault() throws Exception {
        Template t = template(XSD.STRING, XSD.INTEGER, XSD.DECIMAL);
        BindingContext c = context(t);
        PlaceholderMatcher m = PlaceholderMatcher.of(t, value());
        assertEquals(vf.createLiteral("5"), m.toValue(new RawValue("5"), c));
        assertEquals(vf.createLiteral("5", XSD.INTEGER), m.toValue(new RawValue("5", null, "xsd:integer"), c));
        assertEquals(vf.createLiteral("5", XSD.INTEGER), m.toValue(new RawValue("5", null, XSD.INTEGER.stringValue()), c));
        assertThrows(IllegalArgumentException.class, () -> m.toValue(new RawValue("true", null, "xsd:boolean"), c));
    }

    @Test
    void aMatchedLiteralKeepsItsDatatype() throws Exception {
        Template t = template(XSD.STRING, XSD.INTEGER, XSD.DECIMAL);
        BindingContext c = context(t);
        PlaceholderMatcher m = PlaceholderMatcher.of(t, value());
        for (Value v : List.of(vf.createLiteral("5", XSD.INTEGER), vf.createLiteral("2.5", XSD.DECIMAL), vf.createLiteral("Alice"))) {
            RawValue raw = m.toRaw(v, c);
            assertEquals(((org.eclipse.rdf4j.model.Literal) v).getDatatype().stringValue(), raw.datatype());
            assertEquals(v, m.toValue(raw, c));
        }
    }

    @Test
    void noDatatypeCanBeChosenWhereThereIsNoChoice() throws Exception {
        Template t = template(XSD.INTEGER);
        BindingContext c = context(t);
        PlaceholderMatcher m = PlaceholderMatcher.of(t, value());
        assertEquals(new RawValue("5"), m.toRaw(vf.createLiteral("5", XSD.INTEGER), c));
        // Choosing the datatype the placeholder has anyway is no choice, and fine:
        assertEquals(vf.createLiteral("5", XSD.INTEGER), m.toValue(new RawValue("5", null, "xsd:integer"), c));
        assertThrows(IllegalArgumentException.class, () -> m.toValue(new RawValue("5", null, "xsd:decimal"), c));
    }

    @Test
    void theChosenDatatypeTravelsAsAParameter() {
        TemplateValues values = new TemplateValues();
        values.set("value", new RawValue("5", null, "http://www.w3.org/2001/XMLSchema#integer"));
        Map<String, String> params = values.toParams();
        assertEquals("http://www.w3.org/2001/XMLSchema#integer", params.get("value" + TemplateValues.DATATYPE_SUFFIX));
        TemplateValues back = TemplateValues.fromParams(params);
        assertEquals(List.of("value"), List.copyOf(back.getNames()));
        assertEquals(new RawValue("5", null, "http://www.w3.org/2001/XMLSchema#integer"), back.get("value"));
    }

    @Test
    void paramsDescribeTheChoice() throws Exception {
        Template t = template(XSD.STRING, XSD.INTEGER);
        String kind = TemplateParams.of(t).stream().filter(p -> p.name().equals("value")).findFirst().orElseThrow().kind();
        assertEquals("a literal of one of the datatypes xsd:string, xsd:integer; the datatype is given under the same name followed by "
                + TemplateValues.DATATYPE_SUFFIX + ", and is xsd:string if none is given", kind);
    }

}
