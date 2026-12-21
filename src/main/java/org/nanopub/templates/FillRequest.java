package org.nanopub.templates;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.Value;
import org.nanopub.Nanopub;
import org.nanopub.extra.aida.AidaSentence;
import org.eclipse.rdf4j.model.vocabulary.FOAF;
import org.nanopub.vocabulary.NTEMPLATE;

import java.io.Serializable;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What is needed to make a nanopublication from templates: the templates, the values of
 * their placeholders, and who makes it. A {@link TemplateFiller} turns a request into a
 * nanopublication.
 * <p>
 * A request has the same parts as a link to the publishing form of Nanodash, and can be read
 * from and written as the parameters of such a link ({@link #fromParams(Map)},
 * {@link #fromUrl(String)}, {@link #fromJson(String)}):
 * <ul>
 *   <li>{@code template}, the template of the assertion; {@code prtemplate}, the template of
 *       the provenance; {@code pitemplate1}, {@code pitemplate2} and so on, templates of the
 *       publication info. A template is named by one of its versions, which is then the one
 *       used, or by its version-independent IRI, for which its latest version is used (see
 *       {@link TemplateFiller});</li>
 *   <li>{@code import-space}, the space whose short names can be used for templates in
 *       place of their IRIs, such as {@code evidence-item} (see {@link TemplateNames}). A
 *       form does not know this parameter, nor short names;</li>
 *   <li>{@code template-version=latest}, to use the latest version of the assertion template
 *       in place of the version that {@code template} names;</li>
 *   <li>{@code param_<name>}, the value of a placeholder of the assertion template;
 *       {@code prparam_<name>} and {@code piparam<N>_<name>} for the provenance template and
 *       for the publication info template of that number. See {@link TemplateValues} for the
 *       names, and for the parameters that give the language tag and the label of a
 *       value, {@code param_<name>__lang} and {@code param_<name>__label};</li>
 *   <li>{@code param_<name>__aida}, in place of {@code param_<name>}: a sentence, for a value
 *       that is the IRI of that sentence in the AIDA scheme
 *       ({@link org.nanopub.extra.aida.AidaSentence}). A form does not know this parameter. A
 *       request that is written out again gives the IRI as {@code param_<name>};</li>
 *   <li>{@code supersede}, {@code override} or {@code derive}, the nanopublication the new one
 *       is a version of or is derived from (see {@link Mode});</li>
 *   <li>{@code target-namespace}, the namespace the nanopublication gets its URI in.</li>
 * </ul>
 * A form takes the rest from the person who is logged in and from the page it was opened on.
 * A request names it: {@code creator}, the IRI of the creator, with {@code creator-name};
 * and {@code space} and {@code namespace}, the IRIs that the tokens {@code ~~SPACE~~} and
 * {@code ~~NAMESPACE~~} in the prefixes of a template stand for. What a form knows beyond
 * that, the labels it looked up and the site it runs at, can be given to a request too
 * ({@link #setLabelFromApi(String, String)}, {@link #setLabel(String, String)},
 * {@link #setCreationSite(String)}), but not as parameters. A label that a form looks up
 * for a value is given along with that value instead, as {@code param_<name>__label}
 * ({@link TemplateValues#setLabel(String, String)}).
 * <p>
 * Unlike the form, a request has to give all values: nothing is read from the
 * nanopublication that is superseded, overridden or derived from, except what
 * {@link Mode} says is kept.
 */
public class FillRequest implements Serializable {

    /**
     * How the nanopublication that is made relates to an existing one.
     */
    public enum Mode {

        /**
         * A new version of the same thing: the nanopublication is linked with
         * {@code npx:supersedes}, and the resources it introduces and its root definition are
         * kept.
         */
        SUPERSEDE("supersede"),

        /**
         * Another definition of the same thing: the nanopublication is linked with
         * {@code prov:wasDerivedFrom}, and the resources it introduces and its root
         * definition are kept.
         */
        OVERRIDE("override"),

        /**
         * A new thing made from an existing one: the nanopublication is linked with
         * {@code prov:wasDerivedFrom}, its resources are minted anew, and it is its own root
         * definition.
         */
        DERIVE("derive");

        private final String param;

        Mode(String param) {
            this.param = param;
        }

        /**
         * @return the name of the parameter that names the existing nanopublication
         */
        public String getParam() {
            return param;
        }

    }

    private static final Pattern PUBINFO_TEMPLATE_PARAM = Pattern.compile("pitemplate([1-9][0-9]*)");
    private static final Pattern PUBINFO_VALUE_PARAM = Pattern.compile("piparam([1-9][0-9]*)_(.+)");

    // Parameters of the form that say nothing about the nanopublication to make.
    private static final Set<String> IGNORED_PARAMS = Set.of("link-message", "postpub-redirect-url", "prtemplate-options",
            "refresh-upon-publish", "part", "context", "locked", "locked-statements");

    // Parameters of the form that would change the nanopublication in a way a request cannot.
    private static final Map<String, String> UNSUPPORTED_PARAMS = Map.ofEntries(
            Map.entry("use", "values are not read from an existing nanopublication; give them as parameters"),
            Map.entry("use-a", "values are not read from an existing nanopublication; give them as parameters"),
            Map.entry("partial", "values are not read from an existing nanopublication; give them as parameters"),
            Map.entry("partial-a", "values are not read from an existing nanopublication; give them as parameters"),
            Map.entry("fill", "values are not read from an existing nanopublication; give them as parameters"),
            Map.entry("fill-all", "values are not read from an existing nanopublication; give them as parameters"),
            Map.entry("improve", "values are not read from an existing nanopublication; give them as parameters"),
            Map.entry("fill-query", "values are not read from a query; give them as parameters"),
            Map.entry("fill-query-mapping", "values are not read from a query; give them as parameters"),
            Map.entry("values-from-query", "values are not read from a query; give them as parameters"),
            Map.entry("values-from-query-mapping", "values are not read from a query; give them as parameters"));

    private String template;
    private String importSpace;
    private boolean latestTemplateVersion;
    private final TemplateValues values = new TemplateValues();
    private String provenanceTemplate;
    private final TemplateValues provenanceValues = new TemplateValues();
    private final Map<String, TemplateValues> pubinfo = new LinkedHashMap<>();
    private IRI creator;
    private String creatorName;
    private Mode mode;
    private String source;
    private String targetNamespace;
    private String space;
    private String namespace;
    private Date creationTime;
    private String creationSite;
    private final Map<String, String> labels = new LinkedHashMap<>();
    private final Map<String, String> labelsFromApi = new LinkedHashMap<>();

    /**
     * Creates a request for the given assertion template.
     *
     * @param template the ID of the assertion template: the version to use, or the
     *                 version-independent IRI of the template, for its latest version
     */
    public FillRequest(String template) {
        if (template == null || template.isBlank()) throw new IllegalArgumentException("No template given");
        this.template = template;
    }

    /**
     * @return the ID of the assertion template
     */
    public String getTemplate() {
        return template;
    }

    /**
     * Sets the space whose short names the request can use for its templates in place of
     * their IRIs (see {@link TemplateNames}). A {@link TemplateFiller} replaces the names by
     * what they stand for in this space when it fills the request.
     *
     * @param importSpace the IRI of the space, or its path in the namespace of spaces; or
     *                      null for none
     * @return this object
     */
    public FillRequest setImportSpace(String importSpace) {
        this.importSpace = importSpace == null || importSpace.isBlank() ? null : importSpace;
        return this;
    }

    /**
     * @return the space whose short names the request can use, or null if not given
     */
    public String getImportSpace() {
        return importSpace;
    }

    /**
     * Replaces each template of the request, of the assertion, of the provenance and of the
     * publication info, by what the given function gives for its ID. The values that are
     * given for a template stay with it. This is how a short name is replaced by the IRI it
     * stands for ({@link TemplateNames}).
     *
     * @param replacement gives the new ID for the ID of a template, or the same ID to keep it
     * @return this object
     */
    public FillRequest replaceTemplates(UnaryOperator<String> replacement) {
        template = replacement.apply(template);
        if (provenanceTemplate != null) provenanceTemplate = replacement.apply(provenanceTemplate);
        Map<String, TemplateValues> replaced = new LinkedHashMap<>();
        for (Map.Entry<String, TemplateValues> e : pubinfo.entrySet()) {
            TemplateValues values = replaced.putIfAbsent(replacement.apply(e.getKey()), e.getValue());
            // Two templates that become the same one: their values go together.
            if (values != null) e.getValue().copyTo(values);
        }
        pubinfo.clear();
        pubinfo.putAll(replaced);
        return this;
    }

    /**
     * Sets whether the latest version of the assertion template is used in place of the
     * version the request names, as {@code template-version=latest} makes the publishing form
     * of Nanodash do. This has no effect on the templates of the provenance and the
     * publication info.
     *
     * @param latestTemplateVersion true to use the latest version of the assertion template
     * @return this object
     */
    public FillRequest setLatestTemplateVersion(boolean latestTemplateVersion) {
        this.latestTemplateVersion = latestTemplateVersion;
        return this;
    }

    /**
     * @return true if the latest version of the assertion template is used in place of the
     * version the request names
     */
    public boolean usesLatestTemplateVersion() {
        return latestTemplateVersion;
    }

    /**
     * @return the values for the placeholders of the assertion template, to add to
     */
    public TemplateValues getValues() {
        return values;
    }

    /**
     * Sets the value of a placeholder of the assertion template.
     *
     * @param name the name of the placeholder, with a {@code __N} suffix for a repetition
     * @param text the text of the value
     * @return this object
     */
    public FillRequest set(String name, String text) {
        values.set(name, text);
        return this;
    }

    /**
     * Sets the template of the provenance. Without one, the template that the assertion
     * template names as its default is used, or else
     * {@link TemplateFiller#DEFAULT_PROVENANCE_TEMPLATE}.
     *
     * @param provenanceTemplate the ID of the provenance template, or null for the default
     * @return this object
     */
    public FillRequest setProvenanceTemplate(String provenanceTemplate) {
        this.provenanceTemplate = provenanceTemplate;
        return this;
    }

    /**
     * @return the ID of the provenance template, or null if the default is to be used
     */
    public String getProvenanceTemplate() {
        return provenanceTemplate;
    }

    /**
     * @return the values for the placeholders of the provenance template, to add to
     */
    public TemplateValues getProvenanceValues() {
        return provenanceValues;
    }

    /**
     * Adds a template of the publication info. The templates a nanopublication always gets
     * need not be added: see {@link TemplateFiller}. Adding one of them, at this or another
     * version, is how values are given for it.
     *
     * @param pubinfoTemplate the ID of the publication info template
     * @return the values for the placeholders of that template, to add to
     */
    public TemplateValues addPubinfoTemplate(String pubinfoTemplate) {
        if (pubinfoTemplate == null || pubinfoTemplate.isBlank()) throw new IllegalArgumentException("No template given");
        return pubinfo.computeIfAbsent(pubinfoTemplate, k -> new TemplateValues());
    }

    /**
     * @return the IDs of the publication info templates that were added, in that order
     */
    public List<String> getPubinfoTemplates() {
        return List.copyOf(pubinfo.keySet());
    }

    /**
     * @param pubinfoTemplate the ID of a publication info template
     * @return the values for the placeholders of that template, or null if it was not added
     */
    public TemplateValues getPubinfoValues(String pubinfoTemplate) {
        return pubinfo.get(pubinfoTemplate);
    }

    /**
     * Sets the creator of the nanopublication, which {@code nt:CREATOR} stands for.
     *
     * @param creator the IRI of the creator
     * @return this object
     */
    public FillRequest setCreator(IRI creator) {
        this.creator = creator;
        return this;
    }

    /**
     * @return the IRI of the creator, or null if not given
     */
    public IRI getCreator() {
        return creator;
    }

    /**
     * Sets the name of the creator, which the publication info then states.
     *
     * @param creatorName the name, or null to leave it out
     * @return this object
     */
    public FillRequest setCreatorName(String creatorName) {
        this.creatorName = creatorName == null || creatorName.isBlank() ? null : creatorName;
        return this;
    }

    /**
     * @return the name of the creator, or null if not given
     */
    public String getCreatorName() {
        return creatorName;
    }

    /**
     * Makes the nanopublication a new version of an existing one, or one derived from it.
     *
     * @param mode   how the two relate
     * @param source the URI of the existing nanopublication
     * @return this object
     */
    public FillRequest setSource(Mode mode, String source) {
        if ((mode == null) != (source == null)) throw new IllegalArgumentException("A mode needs a nanopublication, and the other way round");
        this.mode = mode;
        this.source = source;
        return this;
    }

    /**
     * @return how the nanopublication relates to an existing one, or null if it does not
     */
    public Mode getMode() {
        return mode;
    }

    /**
     * @return the URI of the existing nanopublication, or null if there is none
     */
    public String getSource() {
        return source;
    }

    /**
     * Sets the namespace the nanopublication gets its URI in. Without one, the target
     * namespace of the assertion template is used, or else the namespace of the
     * nanopublication that is superseded, or else {@code https://w3id.org/np/}.
     *
     * @param targetNamespace the namespace, or null for the default
     * @return this object
     */
    public FillRequest setTargetNamespace(String targetNamespace) {
        this.targetNamespace = targetNamespace == null || targetNamespace.isBlank() ? null : targetNamespace;
        return this;
    }

    /**
     * @return the namespace the nanopublication gets its URI in, or null for the default
     */
    public String getTargetNamespace() {
        return targetNamespace;
    }

    /**
     * Sets the space the nanopublication is made for, which {@code ~~SPACE~~} stands for in
     * the prefixes of a template.
     *
     * @param space the IRI of the space, or null
     * @return this object
     */
    public FillRequest setSpace(String space) {
        this.space = space == null || space.isBlank() ? null : space;
        return this;
    }

    /**
     * @return the IRI of the space the nanopublication is made for, or null if not given
     */
    public String getSpace() {
        return space;
    }

    /**
     * Sets the namespace of the resource the nanopublication is made for, which
     * {@code ~~NAMESPACE~~} stands for in the prefixes of a template.
     *
     * @param namespace the namespace, ending in a slash or a hash, or null
     * @return this object
     */
    public FillRequest setNamespace(String namespace) {
        this.namespace = namespace == null || namespace.isBlank() ? null : namespace;
        return this;
    }

    /**
     * @return the namespace of the resource the nanopublication is made for, or null if not
     * given
     */
    public String getNamespace() {
        return namespace;
    }

    /**
     * Sets the time the nanopublication says it was created at. Without one, it is the time
     * at which the template is filled.
     *
     * @param creationTime the time, or null for the time of filling
     * @return this object
     */
    public FillRequest setCreationTime(Date creationTime) {
        this.creationTime = creationTime == null ? null : new Date(creationTime.getTime());
        return this;
    }

    /**
     * @return the time the nanopublication says it was created at, or null for the time of
     * filling
     */
    public Date getCreationTime() {
        return creationTime == null ? null : new Date(creationTime.getTime());
    }

    /**
     * Sets the site the nanopublication is made at, such as the address of the Nanodash
     * instance whose form was filled in. The publication info then states it with
     * {@code npx:wasCreatedAt}.
     *
     * @param creationSite the IRI of the site, or null to leave it out
     * @return this object
     * @throws IllegalArgumentException if it is not an IRI
     */
    public FillRequest setCreationSite(String creationSite) {
        if (creationSite == null || creationSite.isBlank()) {
            this.creationSite = null;
        } else {
            this.creationSite = PlaceholderMatcher.createIri(creationSite).stringValue();
        }
        return this;
    }

    /**
     * @return the IRI of the site the nanopublication is made at, or null if not given
     */
    public String getCreationSite() {
        return creationSite;
    }

    /**
     * Gives a label for an IRI that is the value of a placeholder, such as the name of a
     * person. It is used where the label pattern of the assertion template names that
     * placeholder, unless the publication info or the template give the IRI a label.
     *
     * @param iri   the IRI
     * @param label the label, or null to remove one given before
     * @return this object
     */
    public FillRequest setLabel(String iri, String label) {
        putLabel(labels, iri, label);
        return this;
    }

    /**
     * @return the labels given with {@link #setLabel(String, String)}, by IRI
     */
    public Map<String, String> getLabels() {
        return Collections.unmodifiableMap(labels);
    }

    /**
     * Gives the label that a value chosen from a list has at the source the template names
     * for the list ({@code nt:possibleValuesFromApi}), as a form looks it up. Where the IRI is
     * the value of a guided choice placeholder, the publication info states the label with
     * {@code nt:hasLabelFromApi}, shortened to 1,000 characters. It is also used as a label
     * given with {@link #setLabel(String, String)} is, where none is given that way.
     *
     * @param iri   the IRI of the value
     * @param label the label, or null to remove one given before
     * @return this object
     */
    public FillRequest setLabelFromApi(String iri, String label) {
        putLabel(labelsFromApi, iri, label);
        return this;
    }

    /**
     * @return the labels given with {@link #setLabelFromApi(String, String)}, by IRI
     */
    public Map<String, String> getLabelsFromApi() {
        return Collections.unmodifiableMap(labelsFromApi);
    }

    private static void putLabel(Map<String, String> map, String iri, String label) {
        if (iri == null || iri.isBlank()) throw new IllegalArgumentException("No IRI given");
        if (label == null || label.isBlank()) {
            map.remove(iri);
        } else {
            map.put(iri, label);
        }
    }

    /**
     * Reads the request back out of a nanopublication that was checked against its templates:
     * the templates it names, the values of their placeholders, and its creator. Filling the
     * request gives the nanopublication again, as far as it is what its templates describe,
     * under a new URI and with a new creation time.
     * <p>
     * This is the way to make a new version of a nanopublication: read its request, change
     * values, and say with {@link #setSource(Mode, String)} what the new nanopublication is
     * to the existing one. The request as read has no such link, and neither the link the
     * nanopublication itself has to the one it supersedes or is derived from.
     * <p>
     * The nanopublication is read with a {@link SourceReader}, for the templates it names and
     * with its creator, so the same holds as there. A publication info template that gives
     * nothing but the link to an earlier version is left out, and a transient one gets no
     * values. One that takes any triple, such as the one for statements written by hand, gets as
     * its values only what the other templates of the nanopublication leave, and nothing of what
     * a fill writes by itself: creation time, label, template links, introduced and embedded
     * resources, types, the names of the creators. It is left out if nothing remains for it. If
     * something remains for one of its statements but not for another that is not optional,
     * the request cannot be filled as it is. The labels the nanopublication states for values
     * chosen from a list are given with {@link #setLabelFromApi(String, String)}.
     *
     * @param report the findings of a {@link TemplateComplianceChecker} for the nanopublication
     * @return the request
     * @throws IllegalArgumentException if the nanopublication names no template for its
     *                                  assertion or its provenance, or one that could not be
     *                                  retrieved
     */
    public static FillRequest of(ComplianceReport report) {
        Objects.requireNonNull(report, "report");
        TemplateMatch assertion = report.getAssertionMatch();
        TemplateMatch provenance = report.getProvenanceMatch();
        if (assertion == null) throw new IllegalArgumentException("The nanopublication was not matched against an assertion template");
        if (provenance == null) throw new IllegalArgumentException("The nanopublication was not matched against a provenance template");
        Nanopub nanopub = report.getNanopub();
        // The creator is the one the templates took as such, or else the only one there is.
        IRI creator = null;
        List<TemplateMatch> all = new ArrayList<>(List.of(assertion, provenance));
        all.addAll(report.getPubinfoMatches());
        for (TemplateMatch match : all) {
            if (creator == null && match.getContext().get(NTEMPLATE.CREATOR_PLACEHOLDER) instanceof IRI c) creator = c;
        }
        Set<IRI> creators = assertion.getContext().getCreators();
        if (creator == null && creators.size() == 1) creator = creators.iterator().next();

        // The nanopublication is read again with that creator, so that what it says about
        // another creator is not taken as being about this one.
        SourceReader reader = new SourceReader(nanopub, creator);
        Map<String, String> labels = reader.getLabelsFromApi();
        FillRequest request = new FillRequest(assertion.getTemplate().getId());
        getValues(reader, reader.readAssertion(assertion.getTemplate()), labels).copyTo(request.values);
        request.setProvenanceTemplate(provenance.getTemplate().getId());
        getValues(reader, reader.readProvenance(provenance.getTemplate()), labels).copyTo(request.provenanceValues);
        request.creator = creator;
        if (creator != null) {
            for (Statement st : nanopub.getPubinfo()) {
                if (st.getSubject().equals(creator) && st.getPredicate().equals(FOAF.NAME)) request.setCreatorName(st.getObject().stringValue());
            }
        }
        List<Template> pubinfoTemplates = new ArrayList<>();
        for (TemplateMatch match : report.getPubinfoMatches()) pubinfoTemplates.add(match.getTemplate());
        for (Map.Entry<Template, TemplateMatch> e : reader.readPubinfo(pubinfoTemplates).entrySet()) {
            Template template = e.getKey();
            // The link to the nanopublication this one is a version of is not part of what it
            // says: a nanopublication made from the request is not a version of that one. A
            // transient template is kept, but what it says is about this nanopublication alone.
            if (SourceReader.isLinkTemplate(template)) continue;
            // A template that takes any triple is only there for what the others leave.
            if (SourceReader.isCatchAllTemplate(template, nanopub) && e.getValue().getMatches().isEmpty()) continue;
            getValues(reader, e.getValue(), labels).copyTo(request.addPubinfoTemplate(template.getId()));
        }
        labels.forEach(request::setLabelFromApi);
        return request;
    }

    // The values a match gives, each with the label the nanopublication states for it where
    // a nanopublication made from the values would state it again: for the value of a guided
    // choice placeholder. This is what keeps the label when the request is written as
    // parameters, which have no labels by IRI.
    private static TemplateValues getValues(SourceReader reader, TemplateMatch match, Map<String, String> labels) {
        TemplateValues values = reader.getValues(match);
        Template template = match.getTemplate();
        for (Map.Entry<IRI, Value> e : match.getContext().getBindings().entrySet()) {
            IRI key = e.getKey();
            if (!(e.getValue() instanceof IRI value) || !labels.containsKey(value.stringValue())) continue;
            if (!template.isGuidedChoicePlaceholder(key) || template.isAgentPlaceholder(key)) continue;
            String name = TemplateValues.getName(key);
            if (values.has(name) && !values.get(name).isEmpty()) values.setLabel(name, labels.get(value.stringValue()));
        }
        return values;
    }

    // ---------- as parameters ----------

    /**
     * Returns the request as parameters, named as in a link to the publishing form of
     * Nanodash. The creation time, the creation site and the labels given for IRIs
     * ({@link #setLabel(String, String)}, {@link #setLabelFromApi(String, String)}) are not
     * among them; the labels given along with values
     * ({@link TemplateValues#setLabel(String, String)}) are.
     *
     * @return the parameters
     */
    public Map<String, String> toParams() {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("template", template);
        if (importSpace != null) params.put("import-space", importSpace);
        if (latestTemplateVersion) params.put("template-version", "latest");
        values.toParams().forEach((name, text) -> params.put("param_" + name, text));
        if (provenanceTemplate != null) params.put("prtemplate", provenanceTemplate);
        provenanceValues.toParams().forEach((name, text) -> params.put("prparam_" + name, text));
        int n = 0;
        for (Map.Entry<String, TemplateValues> e : pubinfo.entrySet()) {
            String number = Integer.toString(++n);
            params.put("pitemplate" + number, e.getKey());
            e.getValue().toParams().forEach((name, text) -> params.put("piparam" + number + "_" + name, text));
        }
        if (mode != null) params.put(mode.getParam(), source);
        if (targetNamespace != null) params.put("target-namespace", targetNamespace);
        if (creator != null) params.put("creator", creator.stringValue());
        if (creatorName != null) params.put("creator-name", creatorName);
        if (space != null) params.put("space", space);
        if (namespace != null) params.put("namespace", namespace);
        return params;
    }

    /**
     * Reads a request from parameters, named as in a link to the publishing form of Nanodash.
     * Parameters of the form that say nothing about the nanopublication, such as
     * {@code link-message}, are ignored.
     *
     * @param params the parameters
     * @return the request
     * @throws TemplateFillException if a parameter is not known, or asks for something a
     *                               request cannot do, such as reading the values from an
     *                               existing nanopublication ({@code use})
     */
    public static FillRequest fromParams(Map<String, String> params) throws TemplateFillException {
        List<String> problems = new ArrayList<>();
        String template = params.get("template");
        if (template == null || template.isBlank()) throw new TemplateFillException("No template is given (parameter 'template')");
        FillRequest request = new FillRequest(template);
        Map<String, String> assertionParams = new LinkedHashMap<>();
        Map<String, String> provenanceParams = new LinkedHashMap<>();
        Map<Integer, String> pubinfoTemplates = new TreeMap<>();
        Map<Integer, Map<String, String>> pubinfoParams = new TreeMap<>();
        for (Map.Entry<String, String> e : params.entrySet()) {
            String key = e.getKey();
            String value = e.getValue() == null ? "" : e.getValue();
            Matcher pubinfoTemplate = PUBINFO_TEMPLATE_PARAM.matcher(key);
            Matcher pubinfoValue = PUBINFO_VALUE_PARAM.matcher(key);
            if (key.equals("template")) {
                continue;
            } else if (key.startsWith("param_") && key.length() > 6) {
                assertionParams.put(key.substring(6), value);
            } else if (key.startsWith("prparam_") && key.length() > 8) {
                provenanceParams.put(key.substring(8), value);
            } else if (pubinfoValue.matches()) {
                pubinfoParams.computeIfAbsent(Integer.parseInt(pubinfoValue.group(1)), k -> new LinkedHashMap<>()).put(pubinfoValue.group(2), value);
            } else if (value.isBlank()) {
                // A parameter of the request itself that has no value is one that is not given.
                continue;
            } else if (pubinfoTemplate.matches()) {
                pubinfoTemplates.put(Integer.parseInt(pubinfoTemplate.group(1)), value);
            } else if (key.equals("prtemplate")) {
                request.setProvenanceTemplate(value);
            } else if (getMode(key) != null) {
                if (request.mode != null) {
                    problems.add("Only one of 'supersede', 'override' and 'derive' can be given, not both '" + request.mode.getParam() + "' and '" + key + "'");
                } else {
                    request.setSource(getMode(key), value);
                }
            } else if (key.equals("target-namespace")) {
                request.setTargetNamespace(value);
            } else if (key.equals("creator")) {
                try {
                    request.setCreator(PlaceholderMatcher.createIri(value));
                } catch (IllegalArgumentException ex) {
                    problems.add("The creator is not an IRI: " + value);
                }
            } else if (key.equals("creator-name")) {
                request.setCreatorName(value);
            } else if (key.equals("space")) {
                request.setSpace(value);
            } else if (key.equals("import-space")) {
                request.setImportSpace(value);
            } else if (key.equals("namespace")) {
                request.setNamespace(value);
            } else if (key.equals("template-version")) {
                // Any other value leaves the template at the version named, as in the form.
                request.setLatestTemplateVersion(value.equals("latest"));
            } else if (UNSUPPORTED_PARAMS.containsKey(key)) {
                problems.add("The parameter '" + key + "' is not supported: " + UNSUPPORTED_PARAMS.get(key));
            } else if (!IGNORED_PARAMS.contains(key)) {
                problems.add("Unknown parameter '" + key + "'");
            }
        }
        TemplateValues.fromParams(withAidaIris(assertionParams, "param_", problems)).copyTo(request.values);
        TemplateValues.fromParams(withAidaIris(provenanceParams, "prparam_", problems)).copyTo(request.provenanceValues);
        Map<Integer, TemplateValues> pubinfoValues = new HashMap<>();
        for (Map.Entry<Integer, String> e : pubinfoTemplates.entrySet()) {
            pubinfoValues.put(e.getKey(), request.addPubinfoTemplate(e.getValue()));
        }
        for (Map.Entry<Integer, Map<String, String>> e : pubinfoParams.entrySet()) {
            TemplateValues target = pubinfoValues.get(e.getKey());
            if (target == null) {
                problems.add("There are values for the publication info template " + e.getKey() + " (piparam" + e.getKey()
                        + "_...), but no 'pitemplate" + e.getKey() + "' names that template");
            } else {
                TemplateValues.fromParams(withAidaIris(e.getValue(), "piparam" + e.getKey() + "_", problems)).copyTo(target);
            }
        }
        if (!problems.isEmpty()) throw new TemplateFillException(problems);
        return request;
    }

    // A value can be given as a sentence, under the name of the value followed by "__aida".
    // The value is then the IRI that the AIDA scheme gives the sentence, at the place of the
    // sentence among the parameters.
    private static Map<String, String> withAidaIris(Map<String, String> params, String paramPrefix, List<String> problems) {
        Map<String, String> result = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : params.entrySet()) {
            String name = e.getKey();
            if (!name.endsWith(TemplateValues.AIDA_SUFFIX) || name.length() == TemplateValues.AIDA_SUFFIX.length()) {
                result.put(name, e.getValue());
                continue;
            }
            String base = name.substring(0, name.length() - TemplateValues.AIDA_SUFFIX.length());
            if (params.containsKey(base)) {
                problems.add("Both '" + paramPrefix + base + "' and '" + paramPrefix + name + "' are given; only one of them can give the value");
            } else if (!e.getValue().isBlank()) {
                try {
                    result.put(base, AidaSentence.toIri(e.getValue()).stringValue());
                } catch (IllegalArgumentException ex) {
                    problems.add("'" + paramPrefix + name + "': " + ex.getMessage());
                }
            }
        }
        return result;
    }

    private static Mode getMode(String param) {
        for (Mode mode : Mode.values()) {
            // The "-a" form asks a form to read only the assertion from the existing
            // nanopublication, which makes no difference where nothing is read from it.
            if (param.equals(mode.getParam()) || param.equals(mode.getParam() + "-a")) return mode;
        }
        return null;
    }

    /**
     * Reads a request from a link to the publishing form of Nanodash, or from the query
     * string of such a link.
     *
     * @param url the link, or what follows its question mark
     * @return the request
     * @throws TemplateFillException if the parameters do not make a request, see
     *                               {@link #fromParams(Map)}
     */
    public static FillRequest fromUrl(String url) throws TemplateFillException {
        String query = Objects.requireNonNull(url, "url").trim();
        int fragment = query.indexOf('#');
        if (fragment >= 0) query = query.substring(0, fragment);
        int questionMark = query.indexOf('?');
        if (questionMark >= 0) query = query.substring(questionMark + 1);
        Map<String, String> params = new LinkedHashMap<>();
        List<String> problems = new ArrayList<>();
        for (String part : query.split("&")) {
            if (part.isEmpty()) continue;
            int equals = part.indexOf('=');
            String key, value;
            try {
                key = URLDecoder.decode(equals < 0 ? part : part.substring(0, equals), StandardCharsets.UTF_8);
                value = equals < 0 ? "" : URLDecoder.decode(part.substring(equals + 1), StandardCharsets.UTF_8);
            } catch (IllegalArgumentException ex) {
                problems.add("Not a properly encoded parameter: " + part);
                continue;
            }
            String before = params.put(key, value);
            if (before != null && !before.equals(value)) problems.add("The parameter '" + key + "' is given twice, with different values");
        }
        if (!problems.isEmpty()) throw new TemplateFillException(problems);
        return fromParams(params);
    }

    /**
     * Returns the request as the query string of a link to the publishing form of Nanodash.
     * The parameters that only a request has, such as {@code creator}, are among them; the
     * form ignores them.
     *
     * @return the parameters, encoded and joined with ampersands
     */
    public String toQueryString() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : toParams().entrySet()) {
            if (sb.length() > 0) sb.append('&');
            sb.append(URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8)).append('=').append(URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8));
        }
        return sb.toString();
    }

    /**
     * Reads a request from a JSON object that has the parameters as its members, with
     * strings as values. This spares long values, such as a query, the encoding a link needs.
     *
     * @param json the JSON object
     * @return the request
     * @throws TemplateFillException if this is not such an object, or the parameters do not
     *                               make a request, see {@link #fromParams(Map)}
     */
    public static FillRequest fromJson(String json) throws TemplateFillException {
        JsonElement root;
        try {
            root = JsonParser.parseString(Objects.requireNonNull(json, "json"));
        } catch (JsonParseException ex) {
            throw new TemplateFillException("Not valid JSON: " + ex.getMessage());
        }
        if (!root.isJsonObject()) throw new TemplateFillException("The JSON has to be an object with the parameters as its members");
        Map<String, String> params = new LinkedHashMap<>();
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : ((JsonObject) root).entrySet()) {
            JsonElement value = e.getValue();
            if (value.isJsonNull()) continue;
            if (!value.isJsonPrimitive()) {
                problems.add("The value of '" + e.getKey() + "' has to be a string; a further repetition has a name of its own, such as '" + e.getKey() + "__1'");
                continue;
            }
            params.put(e.getKey(), value.getAsString());
        }
        if (!problems.isEmpty()) throw new TemplateFillException(problems);
        return fromParams(params);
    }

    /**
     * Returns the request as a JSON object that has the parameters as its members.
     *
     * @return the JSON object, indented
     */
    public String toJson() {
        return new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(toParams());
    }

    /**
     * Reads a request from the text of a link, a query string or a JSON object, whichever it
     * is.
     *
     * @param text the text
     * @return the request
     * @throws TemplateFillException if the text does not make a request
     */
    public static FillRequest parse(String text) throws TemplateFillException {
        String trimmed = Objects.requireNonNull(text, "text").trim();
        return trimmed.startsWith("{") ? fromJson(trimmed) : fromUrl(trimmed);
    }

}
