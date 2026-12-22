package org.nanopub.templates;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.nanopub.NanopubImpl;
import org.nanopub.templates.ComplianceIssue.Kind;
import org.nanopub.testsuite.NanopubTestSuite;
import org.nanopub.testsuite.TestSuiteEntry;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static java.util.Map.entry;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the template cases of the nanopublication test suite with
 * {@link TemplateComplianceChecker}: every nanopublication of its {@code templates/compliant}
 * folder complies with the templates it names, and none of {@code templates/noncompliant}
 * does. The test suite says no more than that, so that it holds for any implementation.
 * <p>
 * For the cases that were there when this test was written, the test also pins down what
 * this implementation reports. A case that the test suite gains later is checked for
 * whether it complies only.
 */
class TemplateComplianceTestSuiteTest {

    /**
     * Retrieves the nanopublications of the {@code templates/nanopubs} folder of the test
     * suite: the templates, and what they take possible values from. Any other
     * nanopublication cannot be retrieved.
     */
    static final NanopubResolver TEST_SUITE = id -> {
        TestSuiteEntry found = NanopubTestSuite.getLatest().getTemplateNanopub(id).orElse(null);
        if (found == null) return null;
        try {
            return new NanopubImpl(found.toFile());
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    };

    // The errors reported for each nanopublication that does not comply.
    private static final Map<String, List<Kind>> ERRORS = Map.ofEntries(
            entry("assertion-template-named-for-provenance", List.of(Kind.WRONG_TEMPLATE_KIND)),
            entry("iri-for-literal-placeholder", List.of(Kind.MISSING_STATEMENT, Kind.UNMATCHED_TRIPLE)),
            entry("literal-for-iri-placeholder", List.of(Kind.UNMATCHED_TRIPLE)),
            entry("nanopub-type-missing", List.of(Kind.MISSING_TYPE)),
            entry("pubinfo-template-statement-missing", List.of(Kind.MISSING_STATEMENT)),
            entry("required-statement-missing", List.of(Kind.MISSING_STATEMENT)),
            entry("second-value-for-single-statement", List.of(Kind.UNMATCHED_TRIPLE)),
            entry("template-not-available", List.of(Kind.TEMPLATE_UNAVAILABLE)),
            entry("triple-not-in-assertion-template", List.of(Kind.UNMATCHED_TRIPLE)),
            entry("triple-not-in-provenance-template", List.of(Kind.UNMATCHED_TRIPLE)),
            entry("value-not-among-choices", List.of(Kind.UNMATCHED_TRIPLE)),
            entry("value-not-among-values-of-other-nanopub", List.of(Kind.MISSING_STATEMENT, Kind.UNMATCHED_TRIPLE)),
            entry("value-not-matching-pattern", List.of(Kind.MISSING_STATEMENT, Kind.UNMATCHED_TRIPLE)),
            entry("value-of-other-datatype", List.of(Kind.VIOLATION, Kind.VIOLATION)));

    // The warnings reported for each nanopublication that complies.
    private static final Map<String, List<Kind>> WARNINGS = Map.ofEntries(
            entry("basic", List.of()),
            entry("no-templates-named", List.of(Kind.NO_TEMPLATE, Kind.NO_TEMPLATE, Kind.NO_TEMPLATE)),
            entry("optional-statements-given", List.of()),
            entry("pubinfo-template-statement-given", List.of()),
            entry("published-grlc-query", List.of()),
            entry("published-view", List.of()),
            entry("triple-not-in-pubinfo-templates", List.of(Kind.UNMATCHED_TRIPLE)),
            entry("two-pubinfo-templates-for-one-triple", List.of()),
            entry("value-among-values-of-other-nanopub", List.of()));

    static Stream<Arguments> compliant() {
        return NanopubTestSuite.getLatest().getCompliant().stream().map(e -> Arguments.of(e, getCaseName(e)));
    }

    static Stream<Arguments> noncompliant() {
        return NanopubTestSuite.getLatest().getNoncompliant().stream().map(e -> Arguments.of(e, getCaseName(e)));
    }

    private static String getCaseName(TestSuiteEntry entry) {
        return entry.getName().replaceFirst("\\.[^.]+$", "");
    }

    private static ComplianceReport check(TestSuiteEntry entry) throws Exception {
        return new TemplateComplianceChecker(TEST_SUITE).check(new NanopubImpl(entry.toFile()));
    }

    private static List<Kind> kinds(List<ComplianceIssue> issues) {
        return issues.stream().map(ComplianceIssue::kind).toList();
    }

    @ParameterizedTest(name = "compliant: {1}")
    @MethodSource("compliant")
    void nanopubOfTheCompliantFolderComplies(TestSuiteEntry entry, String name) throws Exception {
        ComplianceReport report = check(entry);

        assertTrue(report.isCompliant(), () -> name + " should comply, but: " + report.getErrors());
        if (WARNINGS.containsKey(name)) {
            assertEquals(WARNINGS.get(name), kinds(report.getWarnings()), () -> report.getWarnings().toString());
        }
    }

    @ParameterizedTest(name = "noncompliant: {1}")
    @MethodSource("noncompliant")
    void nanopubOfTheNoncompliantFolderDoesNotComply(TestSuiteEntry entry, String name) throws Exception {
        ComplianceReport report = check(entry);

        assertFalse(report.isCompliant(), () -> name + " should not comply");
        if (ERRORS.containsKey(name)) {
            assertEquals(ERRORS.get(name), kinds(report.getErrors()), () -> report.getErrors().toString());
            // Each case has one thing wrong with it, and nothing else to remark on:
            assertEquals(List.of(), report.getWarnings());
        }
    }

}
