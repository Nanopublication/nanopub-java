package org.nanopub.templates;

import com.beust.jcommander.ParameterException;
import com.google.gson.GsonBuilder;
import net.trustyuri.TrustyUriException;
import net.trustyuri.TrustyUriUtils;
import org.eclipse.rdf4j.common.exception.RDF4JException;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.nanopub.CliRunner;
import org.nanopub.MalformedNanopubException;
import org.nanopub.MultiNanopubRdfHandler;
import org.nanopub.Nanopub;
import org.nanopub.NanopubProfile;
import org.nanopub.NanopubUtils;
import org.nanopub.extra.security.ProfileKeyCheck;
import org.nanopub.extra.security.SignNanopub;
import org.nanopub.extra.security.SignatureUtils;
import org.nanopub.extra.security.TransformContext;
import org.nanopub.extra.server.NanopubServerUtils;
import org.nanopub.extra.server.PublishNanopub;
import org.nanopub.extra.services.GovernedVersions;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Command-line tool that makes nanopublications from templates and values, with a
 * {@link TemplateFiller}. The nanopublications are not signed, unless this is asked for with
 * {@code --sign}. It can also print the request of an existing nanopublication, to make a new
 * version from, and the parameters that a template takes, to write a request for it.
 */
public class FillTemplate extends CliRunner {

    @com.beust.jcommander.Parameter(description = "requests")
    private List<String> requests = new ArrayList<>();

    @com.beust.jcommander.Parameter(names = "--request-of", description = "Print the request of an existing nanopub instead of filling one: its URI, or a file that holds it")
    private String requestOf;

    @com.beust.jcommander.Parameter(names = "--params-of", description = "Print the parameters of a template instead of filling one, and a request to fill in: the URI of the template, or a file that holds it")
    private String paramsOf;

    @com.beust.jcommander.Parameter(names = "--names-of", description = "Print the short names that a space gives to templates instead of filling a request: the IRI of the space, or its path after https://w3id.org/spaces/")
    private String namesOf;

    @com.beust.jcommander.Parameter(names = "--import-space", description = "The space whose short names can be used for templates, such as evidence-item: its IRI, or its path after https://w3id.org/spaces/. Overrides 'import-space' of the request; the profile can give a default as import_space")
    private String importSpace;

    @com.beust.jcommander.Parameter(names = "-o", description = "Output file; standard output if not given. With --sign, the URI of each nanopub that is written to the file is printed")
    private File outputFile;

    @com.beust.jcommander.Parameter(names = "-t", description = "File with nanopubs to use instead of retrieving them: a template that is not published yet, or the nanopub named by supersede, override or derive; can be given several times")
    private List<String> templateFiles = new ArrayList<>();

    @com.beust.jcommander.Parameter(names = "-u", description = "Registry URL to retrieve templates and other nanopubs from, instead of the default registries; can be given several times")
    private List<String> registryUrls = new ArrayList<>();

    @com.beust.jcommander.Parameter(names = "--test", description = "Retrieve nanopubs from the test registry (" + PublishNanopub.TEST_SERVER_URL + ") too; it is asked after the default registries or those of -u")
    private boolean testRegistry;

    @com.beust.jcommander.Parameter(names = "-c", description = "The IRI of the creator, typically an ORCID IRI; overrides the one of the request")
    private String creator;

    @com.beust.jcommander.Parameter(names = "--profile", description = "Profile file for the creator IRI if neither -c nor the request gives one, and with --sign for the signer IRI and the key files; defaults to ~/.nanopub/profile.yaml")
    private File profileFile;

    @com.beust.jcommander.Parameter(names = "--sign", description = "Sign the nanopubs, as the sign command does")
    private boolean sign = false;

    @com.beust.jcommander.Parameter(names = "-k", description = "With --sign: path and file name of key files, instead of those of the profile")
    private String keyFilename;

    @com.beust.jcommander.Parameter(names = "-s", description = "With --sign: the IRI of the signer, instead of the one of the profile")
    private String signer;

    /**
     * Runs the tool.
     *
     * @param args the requests, and options
     */
    public static void main(String[] args) {
        try {
            FillTemplate obj = CliRunner.initJc(new FillTemplate(), args);
            int failed = obj.run();
            if (failed > 0) System.exit(1);
        } catch (ParameterException ex) {
            System.exit(1);
        } catch (Exception ex) {
            ex.printStackTrace();
            System.exit(1);
        }
    }

    private PrintStream err = System.err;
    private OutputStream out;
    private NanopubResolver networkResolver = NanopubResolver.DEFAULT;
    private GovernedVersions.Lookups versionLookups;

    /**
     * Creates the tool without requests, for {@link #main(String[])}.
     */
    public FillTemplate() {
    }

    /**
     * Creates the tool for the given requests.
     *
     * @param requests      the requests: each a link to the publishing form of Nanodash, the
     *                      query string of one, or a JSON object, or the name of a file that
     *                      holds one of these
     * @param templateFiles files with nanopublications to use instead of retrieving them: for
     *                      templates that are not published yet, and for a nanopublication
     *                      that is not published yet and that a new one is a version of or is
     *                      derived from
     */
    public FillTemplate(List<String> requests, List<String> templateFiles) {
        this.requests = new ArrayList<>(requests);
        this.templateFiles = new ArrayList<>(templateFiles);
    }

    /**
     * Sets where the nanopublications are written to; the output file, or else standard
     * output, if not set.
     *
     * @param out the stream to write to
     */
    public void setOutput(OutputStream out) {
        this.out = out;
    }

    /**
     * Sets where the problems of a request are written to; standard error if not set.
     *
     * @param err the stream to write to
     */
    public void setErrorOutput(PrintStream err) {
        this.err = err;
    }

    /**
     * Sets how nanopublications are retrieved that are not among the given template files;
     * from the nanopublication network if not set.
     *
     * @param resolver the resolver for templates and for the nanopublication a new one is a
     *                 version of
     */
    public void setResolver(NanopubResolver resolver) {
        this.networkResolver = resolver;
    }

    /**
     * Sets how the latest version of a template is looked up, for a template that is named
     * by its version-independent IRI; by the query services of the nanopublication network
     * if not set.
     *
     * @param versionLookups answers the lookups of
     *                       {@link GovernedVersions#resolve(Nanopub, GovernedVersions.Lookups)}
     */
    public void setVersionLookups(GovernedVersions.Lookups versionLookups) {
        this.versionLookups = versionLookups;
    }

    /**
     * Sets the registries that nanopublications are retrieved from, in place of the default
     * registries of the network. A resolver set with {@link #setResolver(NanopubResolver)} is
     * not asked then.
     *
     * @param registryUrls the URLs of the registries; none for the default registries
     */
    public void setRegistryUrls(List<String> registryUrls) {
        this.registryUrls = new ArrayList<>(registryUrls);
    }

    /**
     * Sets whether nanopublications are retrieved from the test registry too. It is asked
     * after the default registries, or after those set with {@link #setRegistryUrls(List)},
     * so the templates still come from the network. This is how a nanopublication on the test
     * registry gets a new version. A resolver set with {@link #setResolver(NanopubResolver)} is
     * not asked then.
     *
     * @param testRegistry true to ask the test registry too
     */
    public void setTestRegistry(boolean testRegistry) {
        this.testRegistry = testRegistry;
    }

    /**
     * Sets the creator of the nanopublications, overriding the one of a request.
     *
     * @param creator the IRI of the creator, or null to take it from the request
     */
    public void setCreator(String creator) {
        this.creator = creator;
    }

    /**
     * Makes the tool print the request of an existing nanopublication instead of filling one:
     * the templates it names and the values of their placeholders, as a JSON object. That
     * request, changed and with a {@code supersede} parameter added, makes a new version.
     *
     * @param requestOf the URI of the nanopublication, or the name of a file that holds it;
     *                  null to fill requests
     */
    public void setRequestOf(String requestOf) {
        this.requestOf = requestOf;
    }

    /**
     * Makes the tool print the parameters of a template instead of filling one: for each
     * placeholder that takes a value, the name of its parameter, its label, what kind of value
     * it takes, and whether a value has to be given. This is followed by a request with these
     * parameters as a JSON object, to fill in; with an output file, the request is written
     * there instead.
     *
     * @param paramsOf the URI of the template, or the name of a file that holds it; null to
     *                 fill requests
     */
    public void setParamsOf(String paramsOf) {
        this.paramsOf = paramsOf;
    }

    /**
     * Makes the tool print the short names that a space gives to templates instead of filling
     * a request: each name with the IRI it stands for (see {@link TemplateNames}).
     *
     * @param namesOf the IRI of the space, or its path in the namespace of spaces; null to
     *                fill requests
     */
    public void setNamesOf(String namesOf) {
        this.namesOf = namesOf;
    }

    /**
     * Sets the space whose short names can be used for templates, overriding the one of a
     * request. Without it and without one in the request, the one of
     * the profile is used.
     *
     * @param importSpace the IRI of the space, or its path in the namespace of spaces; or
     *                      null to take it from the request or the profile
     */
    public void setImportSpace(String importSpace) {
        this.importSpace = importSpace;
    }

    /**
     * Sets the file the output is written to, in place of standard output or the stream set
     * with {@link #setOutput(OutputStream)}. The URIs of the nanopublications that are signed
     * and written to the file are then printed there, one on each line.
     *
     * @param outputFile the file, or null for none
     */
    public void setOutputFile(File outputFile) {
        this.outputFile = outputFile;
    }

    /**
     * Sets the profile file the creator is read from if nothing else gives one.
     *
     * @param profileFile the profile file, or null for the default one
     */
    public void setProfileFile(File profileFile) {
        this.profileFile = profileFile;
    }

    /**
     * Makes the tool sign the nanopublications it makes, as {@link SignNanopub} does. The key
     * files and the signer are the given ones, or else those of the profile.
     *
     * @param keyFilename the path and file name of the key files, or null for those of the profile
     * @param signer      the IRI of the signer, or null for the one of the profile
     */
    public void setSigning(String keyFilename, String signer) {
        this.sign = true;
        this.keyFilename = keyFilename;
        this.signer = signer;
    }

    /**
     * Makes the nanopublications and writes them; or, if the request of an existing
     * nanopublication is asked for, writes that.
     *
     * @return the number of requests that no nanopublication could be made from; 1 if the
     * request of an existing nanopublication could not be given
     * @throws IOException if a file cannot be read or written
     */
    public int run() throws IOException {
        NanopubResolver network;
        if (testRegistry) {
            // One lookup over all of them: a nanopublication that only the test registry has
            // is then not reported as missing first.
            List<String> urls = new ArrayList<>(registryUrls.isEmpty() ? NanopubServerUtils.getRegistryServerList() : registryUrls);
            urls.add(PublishNanopub.TEST_SERVER_URL);
            network = NanopubResolver.forRegistries(urls);
        } else {
            network = registryUrls.isEmpty() ? networkResolver : NanopubResolver.forRegistries(registryUrls);
        }
        NanopubResolver local = LocalNanopubs.resolver(templateFiles, network);
        // The nanopublications that requests name by a file, by their URIs.
        Map<String, Nanopub> named = new HashMap<>();
        NanopubResolver resolver = id -> named.containsKey(id) ? named.get(id) : local.getNanopub(id);
        if ((requestOf != null || paramsOf != null) && !requests.isEmpty()) {
            err.println("Give either requests to fill or " + (requestOf != null ? "--request-of" : "--params-of") + ", not both");
            return 1;
        }
        if (requestOf != null && paramsOf != null) {
            err.println("Give either --request-of or --params-of, not both");
            return 1;
        }
        if (namesOf != null && (requestOf != null || paramsOf != null || !requests.isEmpty())) {
            err.println("Give --names-of on its own, without requests to fill, --request-of or --params-of");
            return 1;
        }
        if (requestOf != null) return printRequestOf(resolver);
        // The queries for the latest version of a template and for the short names of a space
        // go to the query services, whatever the registries are; the nanopublications along
        // the way are retrieved as all others.
        GovernedVersions.Lookups lookups = versionLookups != null ? versionLookups : GovernedVersions.lookups(resolver::getNanopub);
        if (namesOf != null) return printNamesOf(lookups);
        TemplateFiller filler = new TemplateFiller(resolver, lookups);
        if (paramsOf != null) return printParamsOf(resolver, filler, lookups);
        if (requests.isEmpty()) {
            err.println("No request given: a link, a query string, a JSON object, or a file with one of these");
            return 1;
        }
        if (!sign && (keyFilename != null || signer != null)) {
            err.println("-k and -s say how to sign: give them with --sign");
            return 1;
        }
        // The key is loaded before anything is filled, so that a key that cannot be used is
        // said first.
        TransformContext signing = null;
        if (sign) {
            try {
                signing = SignNanopub.makeContext(profileFile, keyFilename, signer, false, false, false);
            } catch (Exception ex) {
                err.println("CANNOT SIGN: " + ex.getMessage());
                return 1;
            }
            // A signature made with a key that the network does not know for the signer is
            // valid but cannot be attributed, so this is said, as the sign command says it.
            ProfileKeyCheck.Result keyCheck = ProfileKeyCheck.check(signing.getSigner(), SignatureUtils.encodePublicKey(signing.getKey().getPublic()));
            if (!keyCheck.isAcceptable()) err.println("WARNING: " + keyCheck.message());
        }
        List<Nanopub> nanopubs = new ArrayList<>();
        Set<String> reported = new HashSet<>();
        int failed = 0;
        for (String given : requests) {
            File file = new File(given);
            String text = file.isFile() ? Files.readString(file.toPath(), StandardCharsets.UTF_8) : given;
            try {
                FillRequest request = FillRequest.parse(text);
                useSourceFile(request, named);
                if (importSpace != null && !importSpace.isBlank()) request.setImportSpace(importSpace);
                // A short name is replaced by the IRI it stands for, and this is said, so that
                // it is clear which template a nanopublication was made from.
                TemplateNames.resolve(request, getProfileImportSpace(), lookups, err::println);
                IRI creatorIri = getCreator();
                if (creatorIri != null) {
                    request.setCreator(creatorIri);
                } else if (request.getCreator() == null) {
                    request.setCreator(getProfileCreator());
                }
                nanopubs.add(filler.fill(request));
                reportLatestVersion(filler, request.getTemplate(), request.usesLatestTemplateVersion(), reported);
                reportLatestVersion(filler, request.getProvenanceTemplate(), false, reported);
                for (String pubinfoTemplate : request.getPubinfoTemplates()) reportLatestVersion(filler, pubinfoTemplate, false, reported);
            } catch (TemplateFillException ex) {
                failed++;
                err.println("CANNOT FILL: " + (file.isFile() ? given : "request " + (requests.indexOf(given) + 1)));
                for (String problem : ex.getProblems()) err.println("- " + problem);
            }
        }
        if (failed > 0) return failed;
        if (signing != null) {
            // All are signed before any is written, so that nothing is written if one cannot be.
            List<Nanopub> signed = new ArrayList<>();
            for (Nanopub np : nanopubs) {
                try {
                    signed.add(SignNanopub.signAndTransform(np, signing));
                } catch (TrustyUriException | GeneralSecurityException | RuntimeException ex) {
                    err.println("CANNOT SIGN: " + ex.getMessage());
                    return 1;
                }
            }
            nanopubs = signed;
        }
        OutputStream target = openOutput();
        try {
            for (Nanopub np : nanopubs) {
                NanopubUtils.writeToStream(np, target, RDFFormat.TRIG);
                target.write('\n');
            }
            target.flush();
        } finally {
            closeOutput(target);
        }
        if (signing != null && outputFile != null) {
            // The URI of a signed nanopublication is what the next step takes: to publish it,
            // to retrieve it, or to refer to it. With an output file it is not on the screen
            // otherwise. One line each, and nothing else, so that a script can take it as it is.
            PrintStream uris = new PrintStream(out != null ? out : System.out, true, StandardCharsets.UTF_8);
            for (Nanopub np : nanopubs) uris.println(np.getUri().stringValue());
        }
        return 0;
    }

    // A request can name the nanopublication the new one is a version of or is derived from by
    // a file that holds it, as that nanopublication need not be published yet. The request
    // then gets its URI, and the nanopublication is found under it.
    private void useSourceFile(FillRequest request, Map<String, Nanopub> named) throws IOException, TemplateFillException {
        String source = request.getSource();
        if (source == null) return;
        if (!new File(source).isFile()) {
            if (source.contains(":") || LocalNanopubs.getArtifactCode(source) != null) return;
            throw new TemplateFillException("For '" + request.getMode().getParam() + "', there is no file " + source
                    + ", and it is not the URI of a nanopublication");
        }
        Nanopub np;
        try {
            np = readNanopubFile(source);
        } catch (TemplateFillException ex) {
            throw new TemplateFillException("For '" + request.getMode().getParam() + "', " + ex.getMessage());
        }
        if (!TrustyUriUtils.isPotentialTrustyUri(np.getUri())) {
            throw new TemplateFillException("The nanopublication in the file " + source + " has no trusty URI yet, so '"
                    + request.getMode().getParam() + "' cannot refer to it: sign it first, and give the signed file");
        }
        named.put(np.getUri().stringValue(), np);
        request.setSource(request.getMode(), np.getUri().stringValue());
    }

    private OutputStream openOutput() throws IOException {
        return outputFile != null ? new FileOutputStream(outputFile) : out != null ? out : System.out;
    }

    private void closeOutput(OutputStream target) throws IOException {
        if (outputFile != null) target.close();
    }

    // Says which version a template was used at, if the request did not say it: the template
    // was named by its version-independent IRI, or the latest version was asked for.
    private void reportLatestVersion(TemplateFiller filler, String given, boolean latest, Set<String> reported) throws TemplateFillException {
        if (given == null || (!latest && filler.namesVersion(given))) return;
        if (!reported.add(given)) return;
        err.println("Template <" + given + ">: its latest version is used, <" + filler.getTemplate(given, latest).getId() + ">");
    }

    // ---------- the parameters of a template ----------

    private static final int MAX_LISTED_VALUES = 50;

    // Writes what a request can give for a template: the parameters of the template itself,
    // and those of the templates that are used along with it. The description is for a person
    // to read; the request that follows it is to be filled in and given back to this tool.
    private int printParamsOf(NanopubResolver resolver, TemplateFiller filler, GovernedVersions.Lookups lookups) throws IOException {
        boolean fromFile = new File(paramsOf).isFile();
        if (!fromFile && TemplateNames.isName(paramsOf)) {
            // The template is named by a short name: the parameters are those of what it stands for.
            String space = importSpace != null && !importSpace.isBlank() ? importSpace : getProfileImportSpace();
            if (space == null || space.isBlank()) {
                err.println("NO PARAMETERS: '" + paramsOf + "' is a short name, and no space is given to look it up in: give --import-space");
                return 1;
            }
            try {
                String spaceIri = TemplateNames.getSpaceIri(space);
                String iri = TemplateNames.resolve(spaceIri, paramsOf, lookups);
                err.println("Template '" + paramsOf + "' of the space <" + spaceIri + ">: <" + iri + ">");
                paramsOf = iri;
            } catch (TemplateFillException ex) {
                err.println("NO PARAMETERS: " + ex.getMessage());
                return 1;
            }
        }
        Template template;
        // A template that is named by its version-independent IRI is described at its latest
        // version, which is the one a request for it is filled with.
        boolean latestVersion = false;
        try {
            template = fromFile ? new Template(readNanopubFile(paramsOf), resolver) : filler.getTemplate(paramsOf, false);
            latestVersion = !fromFile && !filler.namesVersion(paramsOf);
        } catch (TemplateFillException ex) {
            err.println("NO PARAMETERS: " + ex.getMessage());
            return 1;
        } catch (MalformedTemplateException ex) {
            err.println("NO PARAMETERS: " + (fromFile ? "the file " + paramsOf : "<" + paramsOf + ">") + " cannot be used as a template: " + ex.getMessage());
            return 1;
        } catch (RuntimeException ex) {
            err.println("NO PARAMETERS: the template <" + paramsOf + "> cannot be retrieved: " + ex);
            return 1;
        }
        PrintStream text = new PrintStream(out != null ? out : System.out, true, StandardCharsets.UTF_8);
        Map<String, String> skeleton = new LinkedHashMap<>();
        text.println("Template: " + template.getLabel());
        text.println("<" + template.getId() + ">");
        if (template.getDescription() != null && !template.getDescription().isBlank()) {
            // A description is written for a form, and can have markup.
            text.println(template.getDescription().replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ").trim());
        }
        if (fromFile) text.println("The template is read from a file: give that file with -t when filling a request for it.");
        if (latestVersion) {
            text.println("This is the latest version of <" + paramsOf + ">. A request that names that IRI is filled with the version");
            text.println("that is the latest one then; one that names the version above is filled with that version.");
        }
        text.println();
        if (template.isProvenanceTemplate() || template.isPubinfoTemplate()) {
            // Such a template is used along with an assertion template, which the request is for.
            boolean provenance = template.isProvenanceTemplate();
            text.println("This is a template for the " + (provenance ? "provenance" : "publication info") + ". A request names it as '"
                    + (provenance ? "prtemplate" : "pitemplate1") + "', next to the 'template' of the assertion, and gives these parameters for it:");
            text.println();
            printParams(text, TemplateParams.of(template), provenance ? "prparam_" : "piparam1_", null);
            return 0;
        }
        skeleton.put("template", latestVersion ? paramsOf : template.getId());
        text.println("Parameters of the assertion:");
        text.println();
        printParams(text, TemplateParams.of(template), "param_", skeleton);

        IRI defaultProvenance = template.getDefaultProvenance();
        String provenanceId = defaultProvenance != null ? defaultProvenance.stringValue() : TemplateFiller.DEFAULT_PROVENANCE_TEMPLATE;
        Template provenanceTemplate = getOtherTemplate(provenanceId, filler, text);
        if (provenanceTemplate != null) {
            text.println();
            text.println("Parameters of the provenance, for the template that is used unless 'prtemplate' names another:");
            text.println(provenanceTemplate.getLabel() + " <" + provenanceId + ">");
            text.println();
            List<TemplateParams.Param> params = TemplateParams.of(provenanceTemplate);
            // The template is named only where it has to be given a value.
            Map<String, String> named = params.stream().anyMatch(TemplateParams.Param::required) ? skeleton : null;
            if (named != null) named.put("prtemplate", provenanceId);
            printParams(text, params, "prparam_", named);
        }

        List<String> pubinfoIds = new ArrayList<>(List.of(TemplateFiller.CREATOR_PUBINFO_TEMPLATE, TemplateFiller.LICENSE_PUBINFO_TEMPLATE));
        for (IRI required : template.getRequiredPubInfoElements()) {
            if (!pubinfoIds.contains(required.stringValue())) pubinfoIds.add(required.stringValue());
        }
        text.println();
        text.println("Parameters of the publication info, for the templates that are used in any case. To give a value");
        text.println("for one of them, name the template as shown:");
        int number = 0;
        for (String pubinfoId : pubinfoIds) {
            Template pubinfoTemplate = getOtherTemplate(pubinfoId, filler, text);
            if (pubinfoTemplate == null) continue;
            number++;
            text.println();
            text.println(pubinfoTemplate.getLabel());
            text.println("\"pitemplate" + number + "\": \"" + pubinfoId + "\"");
            text.println();
            List<TemplateParams.Param> params = TemplateParams.of(pubinfoTemplate);
            Map<String, String> named = params.stream().anyMatch(TemplateParams.Param::required) ? skeleton : null;
            if (named != null) named.put("pitemplate" + number, pubinfoId);
            printParams(text, params, "piparam" + number + "_", named);
        }
        // Without a value, the creator is taken from the profile.
        skeleton.put("creator", "");

        String json = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(skeleton) + "\n";
        text.println();
        if (outputFile != null) {
            Files.writeString(outputFile.toPath(), json, StandardCharsets.UTF_8);
            text.println("The request to fill in is written to " + outputFile + ".");
        } else {
            text.println("Request to fill in:");
            text.println();
            text.print(json);
        }
        text.flush();
        return 0;
    }

    // A template that is used along with the one that is described. That it cannot be had is
    // said, but does not keep the rest from being described.
    private static Template getOtherTemplate(String id, TemplateFiller filler, PrintStream text) {
        try {
            return filler.getTemplate(id, false);
        } catch (TemplateFillException ex) {
            text.println();
            text.println("The template <" + id + "> is used too, but cannot be read: " + ex.getMessage());
            return null;
        }
    }

    // Writes the parameters of one template, and adds them to the request to fill in, if
    // there is one.
    private static void printParams(PrintStream text, List<TemplateParams.Param> params, String prefix, Map<String, String> skeleton) {
        if (params.isEmpty()) text.println("  (none)");
        for (TemplateParams.Param param : params) {
            String name = prefix + param.name();
            String status = param.required() ? "required" : "optional";
            if (param.defaultValue() != null) status += "; default: " + param.defaultValue();
            if (param.defaultNote() != null) status += "; default: " + param.defaultNote();
            if (param.repeatable()) status += "; further values as " + name + "__1, " + name + "__2, ...";
            text.println("  " + name + "  (" + status + ")");
            if (param.label() != null && !param.label().isBlank()) text.println("      " + param.label().replaceAll("\\s+", " ").trim());
            text.println("      Value: " + param.kind());
            int listed = 0;
            for (Map.Entry<String, String> value : param.possibleValues().entrySet()) {
                if (++listed > MAX_LISTED_VALUES) break;
                text.println("        " + value.getKey() + (value.getValue() == null ? "" : "  (" + value.getValue() + ")"));
            }
            if (listed > MAX_LISTED_VALUES) text.println("        ... and " + (param.possibleValues().size() - MAX_LISTED_VALUES) + " more");
            for (String api : param.lookupApis()) text.println("      Looked up by a form at: " + api);
            if (skeleton != null && param.skeletonValue() != null) skeleton.put(name, param.skeletonValue());
        }
    }

    // Writes the request of an existing nanopublication. It is read out of the way the
    // nanopublication matches its templates, so one that does not comply with them has no
    // request that would give it again: content would go missing from a new version.
    private int printRequestOf(NanopubResolver resolver) throws IOException {
        Nanopub np;
        try {
            np = getExistingNanopub(resolver);
        } catch (TemplateFillException ex) {
            err.println("NO REQUEST: " + ex.getMessage());
            return 1;
        }
        ComplianceReport report = new TemplateComplianceChecker(resolver).check(np);
        FillRequest request = null;
        String problem = null;
        if (report.isCompliant()) {
            try {
                request = FillRequest.of(report);
            } catch (IllegalArgumentException ex) {
                problem = ex.getMessage();
            }
        }
        if (request == null) {
            err.println("NO REQUEST: " + np.getUri() + " does not comply with its templates, so a request would not give it again");
            if (problem != null) err.println("- " + problem);
            for (ComplianceIssue issue : report.getIssues()) err.println("- " + issue.severity() + ": " + issue.message());
            return 1;
        }
        // What the templates say nothing about is not in the request.
        for (ComplianceIssue issue : report.getWarnings()) err.println("WARNING: " + issue.message());
        // The request is meant to be filled again as a new version, so say now if it cannot be.
        try {
            FillRequest newVersion = FillRequest.fromParams(request.toParams()).setSource(FillRequest.Mode.SUPERSEDE, np.getUri().stringValue());
            new TemplateFiller(id -> id.equals(np.getUri().stringValue()) ? np : resolver.getNanopub(id)).fill(newVersion);
        } catch (TemplateFillException ex) {
            err.println("WARNING: this request cannot be filled as it is, also not as a new version of the nanopublication:");
            for (String p : ex.getProblems()) err.println("- " + p);
        }
        OutputStream target = openOutput();
        try {
            target.write((request.toJson() + "\n").getBytes(StandardCharsets.UTF_8));
            target.flush();
        } finally {
            closeOutput(target);
        }
        return 0;
    }

    private Nanopub getExistingNanopub(NanopubResolver resolver) throws IOException, TemplateFillException {
        File file = new File(requestOf);
        if (!file.isFile()) {
            Nanopub np;
            try {
                np = resolver.getNanopub(requestOf);
            } catch (RuntimeException ex) {
                throw new TemplateFillException("the nanopublication <" + requestOf + "> cannot be retrieved: " + ex);
            }
            if (np == null) throw new TemplateFillException("there is no file " + requestOf + ", and no nanopublication of that URI can be retrieved");
            return np;
        }
        return readNanopubFile(requestOf);
    }

    // Reads the one nanopublication of a file.
    private static Nanopub readNanopubFile(String fileName) throws IOException, TemplateFillException {
        List<Nanopub> found = new ArrayList<>();
        try {
            MultiNanopubRdfHandler.process(new File(fileName), found::add);
        } catch (RDF4JException | MalformedNanopubException ex) {
            throw new TemplateFillException("the file " + fileName + " cannot be read: " + ex.getMessage());
        }
        if (found.size() != 1) throw new TemplateFillException("the file " + fileName + " holds " + found.size() + " nanopublications; one is needed");
        return found.get(0);
    }

    private IRI getCreator() throws TemplateFillException {
        if (creator == null || creator.isBlank()) return null;
        try {
            return PlaceholderMatcher.createIri(creator);
        } catch (IllegalArgumentException ex) {
            throw new TemplateFillException("The creator is not an IRI: " + creator);
        }
    }

    // ---------- the short names of a space ----------

    // Writes the short names that a space gives to templates, each with the IRI it stands for.
    private int printNamesOf(GovernedVersions.Lookups lookups) throws IOException {
        String spaceIri = TemplateNames.getSpaceIri(namesOf);
        List<TemplateNames.Entry> entries;
        try {
            entries = TemplateNames.list(spaceIri, null, lookups);
        } catch (TemplateFillException ex) {
            err.println("NO NAMES: " + ex.getMessage());
            return 1;
        }
        OutputStream target = openOutput();
        try {
            PrintStream text = new PrintStream(target, true, StandardCharsets.UTF_8);
            if (entries.isEmpty()) {
                text.println("The space <" + spaceIri + "> gives no short names to templates.");
            } else {
                text.println("Short names of the space <" + spaceIri + ">:");
                int width = entries.stream().mapToInt(e -> e.name().length()).max().orElse(0);
                for (TemplateNames.Entry e : entries) {
                    text.println("  " + e.name() + " ".repeat(width - e.name().length()) + "  <" + e.template() + ">"
                            + (e.source() == null || e.source().isBlank() ? "" : "  (" + e.source() + ")"));
                }
            }
            text.flush();
        } finally {
            closeOutput(target);
        }
        return 0;
    }

    private String getProfileImportSpace() {
        return new NanopubProfile(profileFile != null ? profileFile.getPath() : NanopubProfile.IMPLICIT_PROFILE_FILE_NAME).getImportSpace();
    }

    private IRI getProfileCreator() {
        NanopubProfile profile = new NanopubProfile(profileFile != null ? profileFile.getPath() : NanopubProfile.IMPLICIT_PROFILE_FILE_NAME);
        String orcid = profile.getOrcidId();
        if (orcid == null || orcid.isBlank()) return null;
        try {
            return PlaceholderMatcher.createIri(orcid);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

}
