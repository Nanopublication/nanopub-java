package org.nanopub.templates;

import net.trustyuri.TrustyUriUtils;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.vocabulary.DCTERMS;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.nanopub.extra.services.ApiResponse;
import org.nanopub.extra.services.GovernedVersions;
import org.nanopub.extra.services.QueryRef;
import org.nanopub.MultiNanopubRdfHandler;
import org.nanopub.Nanopub;
import org.nanopub.NanopubImpl;
import org.nanopub.NanopubUtils;
import org.nanopub.extra.security.MakeKeys;
import org.nanopub.extra.security.ProfileKeyCheck;
import org.nanopub.extra.security.SignatureAlgorithm;
import org.nanopub.extra.security.SignatureUtils;
import org.nanopub.extra.server.GetNanopub;
import org.nanopub.extra.server.NanopubServerUtils;
import org.nanopub.extra.server.PublishNanopub;
import org.nanopub.trusty.MakeTrustyNanopub;
import org.nanopub.vocabulary.NPX;
import org.nanopub.vocabulary.NTEMPLATE;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.nanopub.templates.TemplateComplianceCheckerTest.RESOURCES;
import static org.nanopub.templates.TemplateComplianceCheckerTest.resourceFile;

/**
 * Tests for the {@link FillTemplate} command.
 */
class FillTemplateTest {

    private static final String QUERY_TEMPLATE = "RAEFAt-QcFK0ZhqfvlsmS10BnzGJA0xwOICZXkO-ai87k";
    private static final String ME = "https://orcid.org/0000-0000-0000-0001";

    private static final String REQUEST = """
            {
              "template": "https://w3id.org/np/RAEFAt-QcFK0ZhqfvlsmS10BnzGJA0xwOICZXkO-ai87k",
              "param_query": "get-things",
              "param_title": "Get things",
              "param_description": "Returns three things.",
              "param_endpoint": "https://w3id.org/np/l/nanopub-query-1.1/repo/full",
              "param_license": "http://www.apache.org/licenses/LICENSE-2.0",
              "param_sparql": "select * where { ?s ?p ?o } limit 3"%s
            }
            """;

    @TempDir
    Path tempDir;

    private final ByteArrayOutputStream output = new ByteArrayOutputStream();
    private final ByteArrayOutputStream errors = new ByteArrayOutputStream();

    private FillTemplate command(NanopubResolver resolver, List<String> requests, List<String> templateFiles) {
        FillTemplate command = new FillTemplate(requests, templateFiles);
        command.setOutput(output);
        command.setErrorOutput(new PrintStream(errors, true));
        command.setResolver(resolver);
        // Not the profile of whoever runs the tests:
        command.setProfileFile(tempDir.resolve("no-profile.yaml").toFile());
        return command;
    }

    private String requestFile(String name, String more) throws Exception {
        Path file = tempDir.resolve(name);
        Files.writeString(file, REQUEST.formatted(more));
        return file.toString();
    }

    private static String creatorOf(Nanopub np) {
        return np.getPubinfo().stream().filter(st -> st.getPredicate().equals(DCTERMS.CREATOR)).map(st -> st.getObject().stringValue()).findFirst().orElse(null);
    }

    @Test
    void requestFileGivesANanopublication() throws Exception {
        int failed = command(RESOURCES, List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\"")), List.of()).run();

        assertEquals(0, failed, errors.toString());
        Nanopub np = new NanopubImpl(output.toString(), RDFFormat.TRIG);
        assertEquals(6, np.getAssertion().size());
        assertEquals(ME, creatorOf(np));
        assertTrue(new TemplateComplianceChecker(RESOURCES).check(np).isCompliant());
        assertEquals("", errors.toString());
    }

    @Test
    void linkAndSeveralRequestsAreTaken() throws Exception {
        String link = "https://nanodash.example.org/publish?template=https://w3id.org/np/" + QUERY_TEMPLATE
                + "&param_query=other&param_title=Other&param_description=Another+one.&param_endpoint=https://example.org/sparql"
                + "&param_license=http://www.apache.org/licenses/LICENSE-2.0&param_sparql=select+*+where+%7B%7D";
        FillTemplate command = command(RESOURCES, List.of(requestFile("request.json", ""), link), List.of());
        command.setCreator(ME);

        assertEquals(0, command.run(), errors.toString());
        File out = tempDir.resolve("out.trig").toFile();
        Files.writeString(out.toPath(), output.toString());
        List<Nanopub> nanopubs = new ArrayList<>();
        MultiNanopubRdfHandler.process(out, nanopubs::add);
        assertEquals(2, nanopubs.size());
        assertEquals(ME, creatorOf(nanopubs.get(1)));
    }

    @Test
    void creatorOfTheCommandLineOverridesTheOneOfTheRequest() throws Exception {
        FillTemplate command = command(RESOURCES, List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\"")), List.of());
        command.setCreator("https://orcid.org/0000-0000-0000-0002");
        assertEquals(0, command.run(), errors.toString());
        assertEquals("https://orcid.org/0000-0000-0000-0002", creatorOf(new NanopubImpl(output.toString(), RDFFormat.TRIG)));
    }

    @Test
    void creatorIsTakenFromTheProfile() throws Exception {
        Path profile = tempDir.resolve("profile.yaml");
        Files.writeString(profile, "orcid_id: https://orcid.org/0000-0000-0000-0003\n");
        FillTemplate command = command(RESOURCES, List.of(requestFile("request.json", "")), List.of());
        command.setProfileFile(profile.toFile());
        assertEquals(0, command.run(), errors.toString());
        assertEquals("https://orcid.org/0000-0000-0000-0003", creatorOf(new NanopubImpl(output.toString(), RDFFormat.TRIG)));
    }

    @Test
    void problemsAreListedAndNothingIsWritten() throws Exception {
        String bad = "template=https://w3id.org/np/" + QUERY_TEMPLATE + "&param_query=get-things&param_titel=x";
        int failed = command(RESOURCES, List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\""), bad), List.of()).run();

        assertEquals(1, failed);
        assertEquals("", output.toString());
        String text = errors.toString();
        assertTrue(text.contains("CANNOT FILL: request 2"), text);
        assertTrue(text.contains("- No placeholder of the assertion template answers to 'param_titel'; its placeholders are: description, endpoint, license, query, sparql, title"), text);
        assertTrue(text.contains("- The statement st1 of the assertion template lacks a value for 'param_title' (title of the query)"), text);
        assertTrue(text.contains("lacks the creator (creator)"), text);
    }

    // ---------- the request of an existing nanopublication ----------

    private static final String QUERY_URI = "https://w3id.org/np/" + TemplateComplianceCheckerTest.QUERY;

    private FillTemplate requestOf(String nanopub) {
        FillTemplate command = command(RESOURCES, List.of(), List.of());
        command.setRequestOf(nanopub);
        return command;
    }

    @Test
    void requestOfAPublishedNanopublicationIsPrinted() throws Exception {
        assertEquals(0, requestOf(QUERY_URI).run(), errors.toString());

        FillRequest request = FillRequest.fromJson(output.toString());
        assertEquals("https://w3id.org/np/" + QUERY_TEMPLATE, request.getTemplate());
        assertEquals("html-test", request.getValues().get("query").text());
        assertEquals("HTML test", request.getValues().get("title").text());
        assertNull(request.getMode());
        assertEquals("", errors.toString());
    }

    @Test
    void printedRequestMakesANewVersion() throws Exception {
        assertEquals(0, requestOf(resourceFile(TemplateComplianceCheckerTest.QUERY).getPath()).run(), errors.toString());
        // Change the title and say what the new nanopublication is a version of.
        String edited = output.toString().replace("\"HTML test\"", "\"HTML test, improved\"")
                .replaceFirst("\\{", "{\n  \"supersede\": \"" + QUERY_URI + "\",");
        Path file = tempDir.resolve("edited.json");
        Files.writeString(file, edited);
        output.reset();

        assertEquals(0, command(RESOURCES, List.of(file.toString()), List.of()).run(), errors.toString());

        Nanopub np = new NanopubImpl(output.toString(), RDFFormat.TRIG);
        assertTrue(np.getAssertion().stream().anyMatch(st -> st.getObject().stringValue().equals("HTML test, improved")));
        assertEquals(List.of(QUERY_URI), np.getPubinfo().stream().filter(st -> st.getPredicate().equals(NPX.SUPERSEDES)).map(st -> st.getObject().stringValue()).toList());
        assertTrue(new TemplateComplianceChecker(RESOURCES).check(np).isCompliant());
    }

    @Test
    void printedRequestKeepsTheLabelsOfValuesChosenFromAList() throws Exception {
        Nanopub view = new NanopubImpl(resourceFile(TemplateComplianceCheckerTest.VIEW));
        List<Statement> labels = view.getPubinfo().stream().filter(st -> st.getPredicate().equals(NTEMPLATE.HAS_LABEL_FROM_API)).toList();
        assertEquals(2, labels.size());

        assertEquals(0, requestOf(resourceFile(TemplateComplianceCheckerTest.VIEW).getPath()).run(), errors.toString());

        // Each label is given along with the value it is the label of:
        String json = output.toString();
        Map<String, String> params = FillRequest.fromJson(json).toParams();
        for (Statement label : labels) {
            String name = params.entrySet().stream().filter(e -> e.getValue().equals(label.getSubject().stringValue())).map(Map.Entry::getKey).findFirst().orElseThrow();
            assertEquals(label.getObject().stringValue(), params.get(name + TemplateValues.LABEL_SUFFIX), name);
        }
        // So a new version made from the request states them again:
        Path file = tempDir.resolve("request.json");
        Files.writeString(file, json.replaceFirst("\\{", "{\n  \"supersede\": \"https://w3id.org/np/" + TemplateComplianceCheckerTest.VIEW + "\","));
        output.reset();
        assertEquals(0, command(RESOURCES, List.of(file.toString()), List.of()).run(), errors.toString());

        Nanopub np = new NanopubImpl(output.toString(), RDFFormat.TRIG);
        assertEquals(Set.copyOf(labels.stream().map(st -> st.getSubject() + " " + st.getObject()).toList()),
                np.getPubinfo().stream().filter(st -> st.getPredicate().equals(NTEMPLATE.HAS_LABEL_FROM_API)).map(st -> st.getSubject() + " " + st.getObject()).collect(Collectors.toSet()));
    }

    @Test
    void requestOfANewVersionDoesNotCarryTheLinkToTheOldOne() throws Exception {
        // A second version, as it would be published:
        FillRequest second = FillRequest.of(new TemplateComplianceChecker(RESOURCES).check(new NanopubImpl(resourceFile(TemplateComplianceCheckerTest.QUERY))));
        second.setSource(FillRequest.Mode.SUPERSEDE, QUERY_URI);
        Nanopub published = MakeTrustyNanopub.transform(new TemplateFiller(RESOURCES).fill(second));
        Path file = tempDir.resolve("second.trig");
        Files.writeString(file, NanopubUtils.writeToString(published, RDFFormat.TRIG));

        assertEquals(0, requestOf(file.toString()).run(), errors.toString());

        // Neither the link nor its template: adding 'supersede' is what makes a third version.
        String json = output.toString();
        assertFalse(json.contains(TemplateComplianceCheckerTest.QUERY), json);
        assertFalse(json.contains(TemplateFiller.SUPERSEDES_PUBINFO_TEMPLATE), json);
        assertEquals(2, FillRequest.fromJson(json).getPubinfoTemplates().size());
    }

    @Test
    void requestThatCannotBeFilledAgainIsPrintedWithAWarning() throws Exception {
        // The templates the request needs are there for the check, but not all for a fill.
        NanopubResolver withoutLicense = id -> id.contains("RACJ58Gvyn91LqCKIO9zu1eijDQIeEff28iyDrJgjSJF8") ? null : RESOURCES.getNanopub(id);
        FillTemplate command = command(withoutLicense, List.of(), List.of());
        command.setRequestOf(QUERY_URI);

        assertEquals(0, command.run());

        assertEquals("html-test", FillRequest.fromJson(output.toString()).getValues().get("query").text());
        String text = errors.toString();
        assertTrue(text.contains("WARNING: this request cannot be filled as it is"), text);
        assertTrue(text.contains("RACJ58Gvyn91LqCKIO9zu1eijDQIeEff28iyDrJgjSJF8> cannot be used"), text);
    }

    @Test
    void noRequestForANanopublicationThatDoesNotComply() throws Exception {
        // The query without its description, which its template requires.
        Nanopub np = new NanopubImpl(resourceFile(TemplateComplianceCheckerTest.QUERY));
        List<Statement> statements = new ArrayList<>();
        for (Statement st : NanopubUtils.getStatements(np)) {
            if (!(st.getContext().equals(np.getAssertionUri()) && st.getPredicate().equals(DCTERMS.DESCRIPTION))) statements.add(st);
        }
        Path file = tempDir.resolve("changed.trig");
        Files.writeString(file, NanopubUtils.writeToString(new NanopubImpl(statements), RDFFormat.TRIG));

        assertEquals(1, requestOf(file.toString()).run());

        assertEquals("", output.toString());
        String text = errors.toString();
        assertTrue(text.startsWith("NO REQUEST: " + QUERY_URI + " does not comply with its templates"), text);
        assertTrue(text.contains("- ERROR: Nothing matches the statement st2"), text);
    }

    @Test
    void nanopublicationToReadTheRequestOfHasToBeThere() throws Exception {
        assertEquals(1, requestOf("https://w3id.org/np/RANoSuchNanopubNoSuchNanopubNoSuchNanopub000").run());
        assertTrue(errors.toString().startsWith("NO REQUEST: there is no file"), errors.toString());

        Path two = tempDir.resolve("two.trig");
        Files.writeString(two, Files.readString(resourceFile(TemplateComplianceCheckerTest.QUERY).toPath())
                + "\n" + Files.readString(resourceFile(TemplateComplianceCheckerTest.VIEW).toPath()));
        errors.reset();
        assertEquals(1, requestOf(two.toString()).run());
        assertTrue(errors.toString().contains("holds 2 nanopublications; one is needed"), errors.toString());
    }

    @Test
    void eitherRequestsOrARequestToPrint() throws Exception {
        FillTemplate both = command(RESOURCES, List.of("template=x"), List.of());
        both.setRequestOf(QUERY_URI);
        assertEquals(1, both.run());
        assertTrue(errors.toString().contains("Give either requests to fill or --request-of, not both"), errors.toString());

        errors.reset();
        assertEquals(1, command(RESOURCES, List.of(), List.of()).run());
        assertTrue(errors.toString().startsWith("No request given"), errors.toString());
    }

    private FillTemplate paramsOf(String template) {
        FillTemplate command = command(RESOURCES, List.of(), List.of());
        command.setParamsOf(template);
        return command;
    }

    @Test
    void parametersOfATemplateArePrintedWithARequestToFillIn() throws Exception {
        assertEquals(0, paramsOf("https://w3id.org/np/" + QUERY_TEMPLATE).run(), errors.toString());

        String printed = output.toString();
        assertTrue(printed.startsWith("Template: Defining a grlc query"), printed);
        assertTrue(printed.contains("  param_title  (required)\n      title of the query\n      Value: a text\n"), printed);
        assertTrue(printed.contains("  param_endpoint  (optional; default: https://w3id.org/np/l/nanopub-query-1.1/repo/full)"), printed);
        // The templates used along with it:
        assertTrue(printed.contains("  prparam_agent  (optional; default: the creator; further values as prparam_agent__1, prparam_agent__2, ...)"), printed);
        assertTrue(printed.contains("\"pitemplate2\": \"" + TemplateFiller.LICENSE_PUBINFO_TEMPLATE + "\""), printed);
        assertTrue(printed.contains("  piparam2_license  (optional; default: https://creativecommons.org/licenses/by/4.0/)"), printed);
        assertTrue(printed.contains("        https://creativecommons.org/publicdomain/zero/1.0/  (CC0 1.0 Universal (CC0 1.0) Public Domain Dedication)"), printed);
        // The request has the parameters of the assertion, and names no other template, as none has to be given a value:
        FillRequest request = FillRequest.fromJson(printed.substring(printed.indexOf("Request to fill in:") + "Request to fill in:".length()));
        assertEquals("https://w3id.org/np/" + QUERY_TEMPLATE, request.getTemplate());
        assertEquals(List.of("query", "title", "description", "endpoint", "license", "sparql"), List.copyOf(request.getValues().getNames()));
        assertEquals("", request.getValues().get("title").text());
        assertEquals("http://www.apache.org/licenses/LICENSE-2.0", request.getValues().get("license").text());
        assertNull(request.getProvenanceTemplate());
        assertTrue(request.getPubinfoTemplates().isEmpty());
        assertEquals("", errors.toString());
    }

    @Test
    void requestToFillInIsWrittenToTheOutputFile() throws Exception {
        Path file = tempDir.resolve("request.json");
        FillTemplate command = paramsOf(QUERY_TEMPLATE);
        command.setOutputFile(file.toFile());

        assertEquals(0, command.run(), errors.toString());

        assertFalse(output.toString().contains("\"template\""), output.toString());
        assertTrue(output.toString().contains("The request to fill in is written to " + file), output.toString());
        // Filled in, it gives a nanopublication:
        String filledIn = Files.readString(file).replace("\"param_query\": \"\"", "\"param_query\": \"get-things\"")
                .replace("\"param_title\": \"\"", "\"param_title\": \"Get things\"")
                .replace("\"param_description\": \"\"", "\"param_description\": \"Returns three things.\"")
                .replace("\"param_sparql\": \"\"", "\"param_sparql\": \"select * where { ?s ?p ?o } limit 3\"")
                .replace("\"creator\": \"\"", "\"creator\": \"" + ME + "\"");
        Path filledInFile = tempDir.resolve("filled-in.json");
        Files.writeString(filledInFile, filledIn);
        output.reset();

        assertEquals(0, command(RESOURCES, List.of(filledInFile.toString()), List.of()).run(), errors.toString());

        Nanopub np = new NanopubImpl(output.toString(), RDFFormat.TRIG);
        assertEquals(ME, creatorOf(np));
        assertTrue(new TemplateComplianceChecker(RESOURCES).check(np).isCompliant());
    }

    @Test
    void requestToFillInLacksOnlyWhatHasToBeGiven() throws Exception {
        Path file = tempDir.resolve("request.json");
        FillTemplate command = paramsOf(QUERY_TEMPLATE);
        command.setOutputFile(file.toFile());
        assertEquals(0, command.run(), errors.toString());

        assertEquals(1, command(RESOURCES, List.of(file.toString()), List.of()).run());

        String problems = errors.toString();
        for (String required : List.of("param_query", "param_title", "param_description", "param_sparql")) {
            assertTrue(problems.contains("lacks a value for '" + required + "'") || problems.contains("and a value for '" + required + "'"), problems);
        }
        assertFalse(problems.contains("No placeholder"), problems);
        assertFalse(problems.contains("Unknown parameter"), problems);
    }

    @Test
    void parametersOfATemplateForAnotherGraphArePrintedWithoutARequest() throws Exception {
        assertEquals(0, paramsOf(TemplateFiller.DEFAULT_PROVENANCE_TEMPLATE).run(), errors.toString());

        String printed = output.toString();
        assertTrue(printed.contains("This is a template for the provenance. A request names it as 'prtemplate'"), printed);
        assertTrue(printed.contains("  prparam_agent  (optional; default: the creator;"), printed);
        assertFalse(printed.contains("Request to fill in"), printed);

        output.reset();
        assertEquals(0, paramsOf(TemplateFiller.LICENSE_PUBINFO_TEMPLATE).run(), errors.toString());

        assertTrue(output.toString().contains("This is a template for the publication info. A request names it as 'pitemplate1'"), output.toString());
        assertTrue(output.toString().contains("  piparam1_license  (optional;"), output.toString());
    }

    @Test
    void parametersOfATemplateInAFileArePrinted() throws Exception {
        assertEquals(0, paramsOf(resourceFile(QUERY_TEMPLATE).getPath()).run(), errors.toString());

        assertTrue(output.toString().contains("  param_title  (required)"), output.toString());
        assertTrue(output.toString().contains("give that file with -t"), output.toString());
    }

    @Test
    void templateToPrintTheParametersOfHasToBeThere() throws Exception {
        assertEquals(1, paramsOf("https://w3id.org/np/RA0000000000000000000000000000000000000000000").run());
        assertTrue(errors.toString().startsWith("NO PARAMETERS: "), errors.toString());
        assertEquals("", output.toString());

        // A nanopublication that is no template:
        errors.reset();
        assertEquals(1, paramsOf(QUERY_URI).run());
        assertTrue(errors.toString().startsWith("NO PARAMETERS: The template <" + QUERY_URI + "> cannot be used: "), errors.toString());
    }

    @Test
    void eitherRequestsOrParametersToPrint() throws Exception {
        FillTemplate command = command(RESOURCES, List.of(requestFile("request.json", "")), List.of());
        command.setParamsOf(QUERY_TEMPLATE);
        assertEquals(1, command.run());
        assertTrue(errors.toString().contains("Give either requests to fill or --params-of, not both"), errors.toString());

        errors.reset();
        command = paramsOf(QUERY_TEMPLATE);
        command.setRequestOf(QUERY_URI);
        assertEquals(1, command.run());
        assertTrue(errors.toString().contains("Give either --request-of or --params-of, not both"), errors.toString());
    }

    // The query nanopublication of the resources, as a file of its own.
    private String queryFile() throws Exception {
        return resourceFile(TemplateComplianceCheckerTest.QUERY).getPath();
    }

    // A resolver that has the templates, but not the query nanopublication.
    private static final NanopubResolver TEMPLATES_ONLY = id -> id.contains(TemplateComplianceCheckerTest.QUERY) ? null : RESOURCES.getNanopub(id);

    private static List<String> supersededBy(Nanopub np) {
        return np.getPubinfo().stream().filter(st -> st.getPredicate().equals(NPX.SUPERSEDES)).map(st -> st.getObject().stringValue()).toList();
    }

    @Test
    void newVersionOfANanopublicationThatCannotBeRetrievedFails() throws Exception {
        List<String> requests = List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\", \"supersede\": \"" + QUERY_URI + "\""));

        assertEquals(1, command(TEMPLATES_ONLY, requests, List.of()).run());

        assertTrue(errors.toString().contains("The nanopublication <" + QUERY_URI + "> cannot be retrieved"), errors.toString());
    }

    @Test
    void nanopublicationOfANewVersionIsTakenFromTheGivenFiles() throws Exception {
        List<String> requests = List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\", \"supersede\": \"" + QUERY_URI + "\""));

        assertEquals(0, command(TEMPLATES_ONLY, requests, List.of(queryFile())).run(), errors.toString());

        assertEquals(List.of(QUERY_URI), supersededBy(new NanopubImpl(output.toString(), RDFFormat.TRIG)));
    }

    @Test
    void nanopublicationOfANewVersionCanBeNamedByItsFile() throws Exception {
        for (String param : List.of("supersede", "override", "derive")) {
            output.reset();
            List<String> requests = List.of(requestFile(param + ".json", ", \"creator\": \"" + ME + "\", \"" + param + "\": \"" + queryFile().replace("\\", "\\\\") + "\""));

            assertEquals(0, command(TEMPLATES_ONLY, requests, List.of()).run(), errors.toString());

            Nanopub np = new NanopubImpl(output.toString(), RDFFormat.TRIG);
            String link = np.getPubinfo().stream().filter(st -> st.getObject().stringValue().equals(QUERY_URI)).map(st -> st.getPredicate().getLocalName()).findFirst().orElse(null);
            assertEquals(param.equals("supersede") ? "supersedes" : "wasDerivedFrom", link, param);
        }
    }

    @Test
    void fileOfANewVersionHasToHoldAFinalNanopublication() throws Exception {
        // What a fill gives is not signed, and has no trusty URI to refer to.
        assertEquals(0, command(RESOURCES, List.of(requestFile("first.json", ", \"creator\": \"" + ME + "\"")), List.of()).run(), errors.toString());
        Path unsigned = tempDir.resolve("unsigned.trig");
        Files.writeString(unsigned, output.toString());
        output.reset();
        List<String> requests = List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\", \"supersede\": \"" + unsigned.toString().replace("\\", "\\\\") + "\""));

        assertEquals(1, command(RESOURCES, requests, List.of()).run());

        assertTrue(errors.toString().contains("has no trusty URI yet"), errors.toString());
        assertEquals("", output.toString());
    }

    @Test
    void fileOfANewVersionHasToBeThere() throws Exception {
        List<String> requests = List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\", \"supersede\": \"no-such-file.trig\""));

        assertEquals(1, command(RESOURCES, requests, List.of()).run());

        assertTrue(errors.toString().contains("For 'supersede', there is no file no-such-file.trig, and it is not the URI of a nanopublication"), errors.toString());
    }

    @Test
    void fileOfANewVersionHasToHoldANanopublication() throws Exception {
        String notANanopub = requestFile("other.json", "");
        List<String> requests = List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\", \"supersede\": \"" + notANanopub.replace("\\", "\\\\") + "\""));

        assertEquals(1, command(RESOURCES, requests, List.of()).run());

        assertTrue(errors.toString().contains("For 'supersede', the file " + notANanopub + " cannot be read"), errors.toString());
    }

    @Test
    void givenRegistriesAreAskedInPlaceOfTheNetwork() throws Exception {
        List<String> registries = List.of("https://registry.example.org/", "https://other.example.org/");
        List<String> requests = List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\""));
        FillTemplate command = command(NanopubResolver.NONE, requests, List.of());
        command.setRegistryUrls(registries);

        try (MockedStatic<GetNanopub> network = mockStatic(GetNanopub.class)) {
            network.when(() -> GetNanopub.get(anyString(), eq(registries))).thenAnswer(call -> RESOURCES.getNanopub(call.getArgument(0)));

            assertEquals(0, command.run(), errors.toString());

            network.verify(() -> GetNanopub.get(QUERY_TEMPLATE, registries));
            network.verify(() -> GetNanopub.get(anyString()), never());
        }
    }

    @Test
    void testRegistryIsAskedAfterTheGivenRegistries() throws Exception {
        List<String> all = List.of("https://registry.example.org/", PublishNanopub.TEST_SERVER_URL);
        List<String> requests = List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\""));
        FillTemplate command = command(NanopubResolver.NONE, requests, List.of());
        command.setRegistryUrls(List.of("https://registry.example.org/"));
        command.setTestRegistry(true);

        try (MockedStatic<GetNanopub> network = mockStatic(GetNanopub.class)) {
            network.when(() -> GetNanopub.get(anyString(), eq(all))).thenAnswer(call -> RESOURCES.getNanopub(call.getArgument(0)));

            assertEquals(0, command.run(), errors.toString());

            network.verify(() -> GetNanopub.get(QUERY_TEMPLATE, all));
        }
    }

    @Test
    void testRegistryIsAskedAfterTheDefaultRegistries() throws Exception {
        List<String> all = List.of("https://default.example.org/", PublishNanopub.TEST_SERVER_URL);
        List<String> requests = List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\""));
        FillTemplate command = command(NanopubResolver.NONE, requests, List.of());
        command.setTestRegistry(true);

        try (MockedStatic<GetNanopub> network = mockStatic(GetNanopub.class);
             MockedStatic<NanopubServerUtils> registries = mockStatic(NanopubServerUtils.class)) {
            registries.when(NanopubServerUtils::getRegistryServerList).thenReturn(List.of("https://default.example.org/"));
            network.when(() -> GetNanopub.get(anyString(), eq(all))).thenAnswer(call -> RESOURCES.getNanopub(call.getArgument(0)));

            assertEquals(0, command.run(), errors.toString());

            network.verify(() -> GetNanopub.get(QUERY_TEMPLATE, all));
        }
    }

    @Test
    void templateFilesAreUsedBeforeAnythingIsRetrieved() throws Exception {
        List<String> asked = new ArrayList<>();
        NanopubResolver resolver = id -> {
            asked.add(id);
            return id.contains(QUERY_TEMPLATE) ? null : RESOURCES.getNanopub(id);
        };
        List<String> requests = List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\""));

        assertEquals(1, command(resolver, requests, List.of()).run());
        assertTrue(errors.toString().contains("cannot be used: nanopublication could not be retrieved"), errors.toString());

        asked.clear();
        assertEquals(0, command(resolver, requests, List.of(resourceFile(QUERY_TEMPLATE).getPath())).run(), errors.toString());
        assertFalse(asked.stream().anyMatch(id -> id.contains(QUERY_TEMPLATE)));
    }

    // ---------- short names ----------

    private static final String SPACE = "https://w3id.org/spaces/example";
    private static final String TEMPLATE_IRI = "https://w3id.org/np/" + QUERY_TEMPLATE;

    // The answers to the queries for the short names of a space, by the URL of the query.
    private final Map<String, ApiResponse> nameAnswers = new HashMap<>();

    private FillTemplate commandWithNames(List<String> requests) {
        FillTemplate command = command(RESOURCES, requests, List.of());
        command.setVersionLookups(new GovernedVersions.Lookups() {

            @Override
            public ApiResponse query(QueryRef ref) {
                ApiResponse response = nameAnswers.get(ref.getAsUrlString());
                if (response == null) throw new GovernedVersions.LookupFailedException("The query " + ref.getQueryId() + " was not answered: no instance reachable");
                return response;
            }

            @Override
            public Nanopub nanopub(String npId) {
                return RESOURCES.getNanopub(npId);
            }

        });
        return command;
    }

    private String namedRequestFile(String more) throws Exception {
        Path file = tempDir.resolve("named.json");
        Files.writeString(file, REQUEST.formatted(", \"creator\": \"" + ME + "\"" + more).replace(TEMPLATE_IRI, "query"));
        return file.toString();
    }

    @Test
    void templateIsNamedByAShortNameOfASpace() throws Exception {
        nameAnswers.put(TemplateNames.getQueryRef(SPACE, "query").getAsUrlString(),
                TemplateNamesTest.answer(TemplateNamesTest.row("query", TEMPLATE_IRI, "pinned")));
        FillTemplate command = commandWithNames(List.of(namedRequestFile(", \"import-space\": \"example\"")));

        assertEquals(0, command.run(), errors.toString());
        Nanopub np = new NanopubImpl(output.toString(), RDFFormat.TRIG);
        // The nanopublication names the template by its IRI, as for any other request.
        assertTrue(output.toString().contains("wasCreatedFromTemplate <" + TEMPLATE_IRI + ">"), output.toString());
        assertTrue(new TemplateComplianceChecker(RESOURCES).check(np).isCompliant());
        assertEquals("Template 'query' of the space <" + SPACE + ">: <" + TEMPLATE_IRI + ">", errors.toString().strip());
    }

    @Test
    void spaceOfTheCommandLineOverridesTheOneOfTheRequestAndTheProfileGivesADefault() throws Exception {
        nameAnswers.put(TemplateNames.getQueryRef(SPACE, "query").getAsUrlString(),
                TemplateNamesTest.answer(TemplateNamesTest.row("query", TEMPLATE_IRI, "pinned")));
        FillTemplate overriding = commandWithNames(List.of(namedRequestFile(", \"import-space\": \"other\"")));
        overriding.setImportSpace(SPACE);
        assertEquals(0, overriding.run(), errors.toString());

        output.reset();
        errors.reset();
        Path profile = tempDir.resolve("profile.yaml");
        Files.writeString(profile, "orcid_id: " + ME + "\nimport_space: example\n");
        FillTemplate byProfile = commandWithNames(List.of(namedRequestFile("")));
        byProfile.setProfileFile(profile.toFile());
        assertEquals(0, byProfile.run(), errors.toString());
        assertTrue(output.toString().contains("wasCreatedFromTemplate <" + TEMPLATE_IRI + ">"), output.toString());
    }

    @Test
    void shortNameWithoutASpaceOrWithoutATemplateIsAProblemOfTheRequest() throws Exception {
        assertEquals(1, commandWithNames(List.of(namedRequestFile(""))).run());
        assertTrue(errors.toString().contains("no space is given to look it up in"), errors.toString());
        assertEquals("", output.toString());

        errors.reset();
        nameAnswers.put(TemplateNames.getQueryRef(SPACE, "query").getAsUrlString(), new ApiResponse());
        assertEquals(1, commandWithNames(List.of(namedRequestFile(", \"import-space\": \"example\""))).run());
        assertTrue(errors.toString().contains("gives the short name 'query' to no template"), errors.toString());
        assertEquals("", output.toString());
    }

    @Test
    void shortNamesOfASpaceArePrinted() throws Exception {
        nameAnswers.put(TemplateNames.getQueryRef(SPACE, null).getAsUrlString(),
                TemplateNamesTest.answer(TemplateNamesTest.row("claim", TemplateNamesTest.KIND, "listed"), TemplateNamesTest.row("query", TEMPLATE_IRI, "pinned")));
        FillTemplate command = commandWithNames(List.of());
        command.setNamesOf("example");

        assertEquals(0, command.run(), errors.toString());
        assertEquals(List.of("Short names of the space <" + SPACE + ">:",
                "  claim  <" + TemplateNamesTest.KIND + ">  (listed)",
                "  query  <" + TEMPLATE_IRI + ">  (pinned)"), output.toString().lines().toList());
    }

    @Test
    void parametersOfATemplateArePrintedForItsShortName() throws Exception {
        nameAnswers.put(TemplateNames.getQueryRef(SPACE, "query").getAsUrlString(),
                TemplateNamesTest.answer(TemplateNamesTest.row("query", TEMPLATE_IRI, "pinned")));
        FillTemplate command = commandWithNames(List.of());
        command.setParamsOf("query");
        command.setImportSpace("example");

        assertEquals(0, command.run(), errors.toString());
        assertTrue(output.toString().contains("<" + TEMPLATE_IRI + ">"), output.toString());
        assertTrue(output.toString().contains("param_sparql"), output.toString());
    }

    // ---------- signing ----------

    // Signing checks the key against the network first. Nothing here is about what the network
    // says, so the check is answered by the test.
    private int runWithKeyCheck(FillTemplate command, ProfileKeyCheck.Status status) throws Exception {
        try (MockedStatic<ProfileKeyCheck> keyCheck = mockStatic(ProfileKeyCheck.class)) {
            keyCheck.when(() -> ProfileKeyCheck.check(any(IRI.class), anyString()))
                    .thenReturn(new ProfileKeyCheck.Result(status, "Key check answered by the test: " + status));
            return command.run();
        }
    }

    private String newKey(String name) throws Exception {
        String prefix = tempDir.resolve(name).toString();
        MakeKeys.make(prefix, SignatureAlgorithm.RSA);
        return prefix + "_rsa";
    }

    private static String signerOf(Nanopub np) {
        return np.getPubinfo().stream().filter(st -> st.getPredicate().equals(NPX.SIGNED_BY)).map(st -> st.getObject().stringValue()).findFirst().orElse(null);
    }

    @Test
    void nanopublicationIsSignedWithTheGivenKeyAndSigner() throws Exception {
        FillTemplate command = command(RESOURCES, List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\"")), List.of());
        command.setSigning(newKey("id"), ME);

        assertEquals(0, runWithKeyCheck(command, ProfileKeyCheck.Status.NOT_CHECKED), errors.toString());
        Nanopub np = new NanopubImpl(output.toString(), RDFFormat.TRIG);
        assertTrue(TrustyUriUtils.isPotentialTrustyUri(np.getUri()), np.getUri().stringValue());
        assertTrue(SignatureUtils.hasValidSignature(SignatureUtils.getSignatureElement(np)));
        assertEquals(ME, signerOf(np));
        assertEquals(ME, creatorOf(np));
        assertTrue(new TemplateComplianceChecker(RESOURCES).check(np).isCompliant());
        assertEquals("", errors.toString());
    }

    @Test
    void urisOfSignedNanopublicationsArePrintedWithAnOutputFile() throws Exception {
        Path file = tempDir.resolve("signed.trig");
        String one = requestFile("one.json", ", \"creator\": \"" + ME + "\"");
        Path two = tempDir.resolve("two.json");
        Files.writeString(two, Files.readString(Path.of(one)).replace("Get things", "Get other things"));
        FillTemplate command = command(RESOURCES, List.of(one, two.toString()), List.of());
        command.setOutputFile(file.toFile());
        command.setSigning(newKey("id"), ME);

        assertEquals(0, runWithKeyCheck(command, ProfileKeyCheck.Status.NOT_CHECKED), errors.toString());
        List<String> written = new ArrayList<>();
        MultiNanopubRdfHandler.process(file.toFile(), np -> written.add(np.getUri().stringValue()));
        assertEquals(2, written.size());
        assertTrue(TrustyUriUtils.isPotentialTrustyUri(written.get(0)), written.get(0));
        // One line for each nanopublication, in their order, and nothing else.
        assertEquals(written, output.toString().lines().toList());
    }

    @Test
    void noUriIsPrintedWithoutASignature() throws Exception {
        // What is not signed has a temporary URI, which names nothing.
        FillTemplate command = command(RESOURCES, List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\"")), List.of());
        command.setOutputFile(tempDir.resolve("unsigned.trig").toFile());

        assertEquals(0, command.run(), errors.toString());
        assertEquals("", output.toString());
    }

    @Test
    void keyAndSignerAreTakenFromTheProfile() throws Exception {
        Path profile = tempDir.resolve("profile.yaml");
        Files.writeString(profile, "orcid_id: https://orcid.org/0000-0000-0000-0003\nprivate_key: " + newKey("mine") + "\n");
        FillTemplate command = command(RESOURCES, List.of(requestFile("request.json", "")), List.of());
        command.setProfileFile(profile.toFile());
        command.setSigning(null, null);

        assertEquals(0, runWithKeyCheck(command, ProfileKeyCheck.Status.NOT_CHECKED), errors.toString());
        Nanopub np = new NanopubImpl(output.toString(), RDFFormat.TRIG);
        assertTrue(SignatureUtils.hasValidSignature(SignatureUtils.getSignatureElement(np)));
        assertEquals("https://orcid.org/0000-0000-0000-0003", signerOf(np));
        assertEquals("https://orcid.org/0000-0000-0000-0003", creatorOf(np));
    }

    @Test
    void keyThatTheNetworkDoesNotKnowGivesAWarning() throws Exception {
        FillTemplate command = command(RESOURCES, List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\"")), List.of());
        command.setSigning(newKey("id"), ME);

        assertEquals(0, runWithKeyCheck(command, ProfileKeyCheck.Status.KEY_NOT_DECLARED), errors.toString());
        assertTrue(errors.toString().startsWith("WARNING: Key check answered by the test"), errors.toString());
        assertTrue(SignatureUtils.seemsToHaveSignature(new NanopubImpl(output.toString(), RDFFormat.TRIG)));
    }

    @Test
    void nothingIsWrittenWithoutAKeyOrASigner() throws Exception {
        FillTemplate noKey = command(RESOURCES, List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\"")), List.of());
        noKey.setSigning(tempDir.resolve("none_rsa").toString(), ME);
        assertEquals(1, runWithKeyCheck(noKey, ProfileKeyCheck.Status.NOT_CHECKED));
        assertTrue(errors.toString().startsWith("CANNOT SIGN: "), errors.toString());
        assertEquals("", output.toString());

        errors.reset();
        FillTemplate noSigner = command(RESOURCES, List.of(requestFile("request.json", ", \"creator\": \"" + ME + "\"")), List.of());
        noSigner.setSigning(newKey("id"), null);
        assertEquals(1, runWithKeyCheck(noSigner, ProfileKeyCheck.Status.NOT_CHECKED));
        assertTrue(errors.toString().contains("No valid signer specified"), errors.toString());
        assertEquals("", output.toString());
    }

    @Test
    void sentenceOfARequestGivesTheIriOfTheAidaScheme() throws Exception {
        // The endpoint is the one value of this template that takes any IRI.
        String request = REQUEST.formatted(", \"creator\": \"" + ME + "\"")
                .replace("\"param_endpoint\": \"https://w3id.org/np/l/nanopub-query-1.1/repo/full\"", "\"param_endpoint__aida\": \"Quizzes improve retention.\"");
        assertTrue(request.contains("param_endpoint__aida"));

        assertEquals(0, command(RESOURCES, List.of(request), List.of()).run(), errors.toString());
        Nanopub np = new NanopubImpl(output.toString(), RDFFormat.TRIG);
        assertTrue(np.getAssertion().stream().anyMatch(st -> st.getObject().stringValue().equals("http://purl.org/aida/Quizzes+improve+retention.")),
                np.getAssertion().toString());
    }

}
