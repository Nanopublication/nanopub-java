package org.nanopub.templates;

import org.nanopub.extra.services.GovernedVersions;
import org.nanopub.extra.services.QueryRef;
import org.nanopub.extra.services.ShortNames;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The short names that a space gives to templates, such as {@code evidence-item}, by which a
 * request can name a template in place of its IRI.
 * <p>
 * A space gives a name in one of two nanopublications, with {@code gen:hasShortName}: the
 * one that lists the template as a maintained resource of the space, for a template whose
 * versions the space governs; or the one that pins the template to the space, for any other
 * template. A name that is given in the first way stands for the version-independent IRI of
 * the template, and so for its latest version. A name that is given on a pin stands for
 * what is pinned, which is one version of a template unless the pin names a
 * version-independent IRI. Who can give a name, and which nanopublication counts if a
 * template is listed or pinned more than once, is decided by the
 * {@link #GET_NAMED_TEMPLATES_OF_SPACE} query; this class only assembles its inputs and reads
 * its results.
 * <p>
 * A name is only a way to write a request. The nanopublication that is made names its
 * templates by the IRIs of their versions, as for any other request.
 */
public class TemplateNames {

    private TemplateNames() {
    }

    /**
     * The query that gives the short names of a space, or what one of them stands for.
     */
    public static final String GET_NAMED_TEMPLATES_OF_SPACE = "RA_PqMsLD5pgdGPcAaJGACxc7LVm6M7JMB1_vvOgaONPk/get-named-templates-of-space";

    /**
     * The namespace of spaces, which a space can be named relative to.
     */
    public static final String SPACES_NAMESPACE = ShortNames.SPACES_NAMESPACE;

    /**
     * The length a short name can have at most.
     */
    public static final int MAX_LENGTH = ShortNames.MAX_LENGTH;

    /**
     * Says whether the given text can be a short name (see {@link ShortNames#isName(String)}).
     *
     * @param text what a request names a template by
     * @return true if it is written as a short name, false if not, as for any IRI
     */
    public static boolean isName(String text) {
        return ShortNames.isName(text);
    }

    /**
     * Returns the IRI of the space that is given by its IRI or relative to
     * {@link #SPACES_NAMESPACE}.
     *
     * @param space the IRI of the space, or its path in the namespace of spaces
     * @return the IRI of the space
     */
    public static String getSpaceIri(String space) {
        return ShortNames.getSpaceIri(space);
    }

    /**
     * A short name of a space and what it stands for.
     *
     * @param name     the short name
     * @param template the IRI the name stands for: the version-independent IRI of a template,
     *                 or a version of one
     * @param source   how the space gives the name: {@code listed} for a maintained resource
     *                 of the space, {@code pinned} for a pin
     * @param nanopub  the nanopublication that gives the name
     */
    public record Entry(String name, String template, String source, String nanopub) {
    }

    /**
     * Builds the reference to the query for the short names of a space.
     *
     * @param spaceIri the IRI of the space
     * @param name     the short name to look up, or null for all names of the space
     * @return the query reference
     */
    public static QueryRef getQueryRef(String spaceIri, String name) {
        return ShortNames.getQueryRef(GET_NAMED_TEMPLATES_OF_SPACE, spaceIri, name);
    }

    /**
     * Returns the short names of a space, or the entries for one of them.
     *
     * @param spaceIri the IRI of the space
     * @param name     the short name to look up, or null for all names of the space
     * @param lookups  answers the query
     * @return the entries, in the order of the query: by name
     * @throws TemplateFillException if the query is not answered
     */
    public static List<Entry> list(String spaceIri, String name, GovernedVersions.Lookups lookups) throws TemplateFillException {
        List<Entry> entries = new ArrayList<>();
        try {
            for (ShortNames.Entry entry : ShortNames.list(GET_NAMED_TEMPLATES_OF_SPACE, "template", spaceIri, name, lookups::query)) {
                entries.add(new Entry(entry.name(), entry.target(), entry.source(), entry.nanopub()));
            }
        } catch (ShortNames.NotResolvedException ex) {
            throw new TemplateFillException(ex.getMessage());
        }
        return entries;
    }

    /**
     * Returns what a short name of a space stands for.
     *
     * @param spaceIri the IRI of the space
     * @param name     the short name
     * @param lookups  answers the query
     * @return the IRI the name stands for: the version-independent IRI of a template, or a
     * version of one
     * @throws TemplateFillException if the space gives the name to no template, or to more
     *                               than one, or if the query is not answered
     */
    public static String resolve(String spaceIri, String name, GovernedVersions.Lookups lookups) throws TemplateFillException {
        try {
            return ShortNames.resolve(GET_NAMED_TEMPLATES_OF_SPACE, "template", "template", "IRI", spaceIri, name, lookups::query);
        } catch (ShortNames.NotResolvedException ex) {
            throw new TemplateFillException(ex.getMessage());
        }
    }

    /**
     * Replaces the short names among the templates of a request by the IRIs they stand for
     * in the space of the request. A request without short names is left as it is, and
     * nothing is looked up for it.
     *
     * @param request      the request
     * @param defaultSpace the space to look the names up in if the request names none
     *                     ({@link FillRequest#getImportSpace()}), by its IRI or relative to
     *                     {@link #SPACES_NAMESPACE}; or null for none
     * @param lookups      answers the query
     * @param report       is told each name that was replaced, with its space and its IRI
     * @throws TemplateFillException if a name cannot be replaced, or if there is a name and no
     *                               space to look it up in
     */
    public static void resolve(FillRequest request, String defaultSpace, GovernedVersions.Lookups lookups, Consumer<String> report) throws TemplateFillException {
        List<String> ids = new ArrayList<>();
        ids.add(request.getTemplate());
        if (request.getProvenanceTemplate() != null) ids.add(request.getProvenanceTemplate());
        ids.addAll(request.getPubinfoTemplates());
        Map<String, String> resolved = new LinkedHashMap<>();
        String spaceIri = null;
        for (String id : ids) {
            if (!isName(id) || resolved.containsKey(id)) continue;
            if (spaceIri == null) {
                String space = request.getImportSpace() != null ? request.getImportSpace() : defaultSpace;
                if (space == null || space.isBlank()) {
                    throw new TemplateFillException("The template '" + id + "' is a short name, and no space is given to look it up in:"
                            + " give 'import-space', or name the template by its IRI");
                }
                spaceIri = getSpaceIri(space);
            }
            String iri = resolve(spaceIri, id, lookups);
            resolved.put(id, iri);
            report.accept("Template '" + id + "' of the space <" + spaceIri + ">: <" + iri + ">");
        }
        if (!resolved.isEmpty()) request.replaceTemplates(id -> resolved.getOrDefault(id, id));
    }

}
