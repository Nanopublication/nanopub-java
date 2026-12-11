package org.nanopub.templates;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Value;
import org.nanopub.NanopubUtils;
import org.nanopub.vocabulary.NTEMPLATE;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The parameters a request can give for a template: one for each placeholder that takes its
 * value from the request, in the order the template uses them. This is what has to be known
 * to write a {@link FillRequest} for a template without reading the template itself.
 */
public final class TemplateParams {

    private TemplateParams() {
    }

    /**
     * A parameter of a template.
     *
     * @param name           the name of the placeholder, which follows {@code param_},
     *                       {@code prparam_} or {@code piparam<N>_} in the name of the
     *                       parameter
     * @param label          the label of the placeholder, or null if it has none
     * @param kind           what the text of a value stands for, in words
     * @param required       whether a value has to be given: the placeholder stands in a
     *                       statement that is not optional, and has no default value
     * @param repeatable     whether further values can be given, as {@code <name>__1},
     *                       {@code <name>__2} and so on, each for a repetition of a statement
     * @param defaultValue   the value taken if none is given, as it would be given, or null
     *                       if there is none or none that can be given as a text
     * @param defaultNote    what is taken if no value is given, in words, where
     *                       {@code defaultValue} cannot say it; or null
     * @param possibleValues the IRIs a value can be chosen from, with their labels (null for
     *                       one without, and without what follows a dash in one), in the order
     *                       of the template; empty if the value is not restricted to a list
     * @param lookupApis     the sources a form looks values up at
     *                       ({@code nt:possibleValuesFromApi}); empty if there are none
     * @param languageOpen   whether the language tag of the value can be given, as
     *                       {@code <name>__lang}
     */
    public record Param(String name, String label, String kind, boolean required, boolean repeatable, String defaultValue, String defaultNote,
                        Map<String, String> possibleValues, List<String> lookupApis, boolean languageOpen) {

        /**
         * @return the value a request that is yet to be filled in has for this parameter: the
         * default value, or else an empty text; null if the parameter has to be left out for
         * the default to be taken
         */
        public String skeletonValue() {
            if (defaultValue != null) return defaultValue;
            return defaultNote != null ? null : "";
        }

    }

    /**
     * Returns the parameters of a template.
     *
     * @param template the template
     * @return the parameters, in the order the template uses their placeholders
     */
    public static List<Param> of(Template template) {
        Objects.requireNonNull(template, "template");
        TemplateStructure structure = new TemplateStructure(template);
        BindingContext context = BindingContext.forNewNanopub(template, NanopubUtils.createTempNanopubIri().stringValue(), null);
        Map<String, IRI> placeholders = new LinkedHashMap<>();
        Map<String, Boolean> needed = new LinkedHashMap<>();
        Map<String, Boolean> repeated = new LinkedHashMap<>();
        for (IRI statement : template.getStatementIris()) {
            boolean optional = template.isOptionalStatement(statement);
            boolean grouped = template.isGroupedStatement(statement);
            boolean repeatable = template.isRepeatableStatement(statement);
            for (IRI member : structure.getMembers(statement)) {
                // An optional member of a group is left out by itself; any other statement
                // that lacks a value is left out as a whole, which only an optional one can be.
                boolean memberNeeded = !optional && !(grouped && template.isOptionalStatement(member));
                for (Value position : structure.getPositions(member)) {
                    if (!(position instanceof IRI iri) || !takesValue(template, iri)) continue;
                    String name = TemplateValues.getName(iri);
                    placeholders.putIfAbsent(name, iri);
                    needed.merge(name, memberNeeded, Boolean::logicalOr);
                    repeated.merge(name, repeatable && structure.hasOwnValuePerRepetition(iri), Boolean::logicalOr);
                }
            }
        }
        List<Param> params = new ArrayList<>();
        for (Map.Entry<String, IRI> e : placeholders.entrySet()) {
            IRI iri = e.getValue();
            PlaceholderMatcher matcher = PlaceholderMatcher.of(template, iri);
            String defaultValue = null;
            String defaultNote = null;
            if (template.isRootNanopubPlaceholder(iri)) {
                defaultNote = "the nanopublication itself, or the root of the nanopublication it is a version of";
            } else if (NTEMPLATE.CREATOR_PLACEHOLDER.equals(template.getDefault(iri))) {
                defaultNote = "the creator";
            } else {
                Value value = matcher.getDefault(context);
                if (value != null) defaultValue = matcher.toRaw(value, context).text();
            }
            Map<String, String> possibleValues = new LinkedHashMap<>();
            if (template.isRestrictedChoicePlaceholder(iri)) {
                for (Value value : template.getPossibleValues(iri)) {
                    String text = matcher.toRaw(value, context).text();
                    String label = value instanceof IRI valueIri ? template.getLabel(valueIri) : null;
                    // A label can go on after a dash to say what the value means.
                    possibleValues.put(text, label == null ? null : label.replaceFirst(" - .*$", ""));
                }
            }
            boolean hasDefault = defaultValue != null || defaultNote != null;
            params.add(new Param(e.getKey(), template.getLabel(iri), describeKind(template, iri), needed.get(e.getKey()) && !hasDefault,
                    repeated.get(e.getKey()), defaultValue, defaultNote, possibleValues, template.getPossibleValuesApis(iri),
                    template.isLanguageTagSelectable(iri)));
        }
        return params;
    }

    /**
     * Tells whether a position of a template takes its value from the request, and not from
     * the template or from the nanopublication that is made.
     *
     * @param template the template
     * @param key      the IRI the template has in the position, with a {@code __N} suffix for
     *                 a repetition
     * @return true if a value can be given for the position
     */
    static boolean takesValue(Template template, IRI key) {
        if (key.stringValue().startsWith(NTEMPLATE.NAMESPACE)) return false;
        if (template.isSequenceElementPlaceholder(key)) return false;
        return PlaceholderMatcher.of(template, key).isPlaceholder();
    }

    // What the text of a value stands for, as PlaceholderMatcher.toValue reads it.
    private static String describeKind(Template template, IRI iri) {
        if (template.isRootNanopubPlaceholder(iri)) return "the IRI of the root definition";
        String prefix = template.getPrefix(iri);
        String kind;
        if (template.isRestrictedChoicePlaceholder(iri)) {
            kind = "one of the listed values";
        } else if (template.isAutoEscapePlaceholder(iri)) {
            kind = "a text, which is escaped and put after " + (prefix != null ? "<" + prefix + ">" : "the namespace of the nanopublication") + " to give an IRI";
        } else if (template.isAgentPlaceholder(iri)) {
            kind = "the IRI of an agent, such as an ORCID IRI";
        } else if (template.isTrustyUriPlaceholder(iri)) {
            kind = "a trusty URI, such as the URI of a nanopublication";
        } else if (template.isUriPlaceholder(iri)) {
            if (prefix != null) {
                kind = "an IRI, or the part of one that follows <" + prefix + ">";
            } else if (template.isExternalUriPlaceholder(iri)) {
                kind = "an IRI";
            } else if (template.isLocalResource(iri)) {
                kind = "a name for a resource, which gets its IRI within the nanopublication";
            } else {
                kind = "an IRI, or a name for a resource that gets its IRI within the nanopublication";
            }
            if (template.isIntroducedResource(iri)) kind += "; the nanopublication introduces the resource";
            if (template.isGuidedChoicePlaceholder(iri)) {
                kind += "; a form offers a search for it";
                if (!template.isAgentPlaceholder(iri)) kind += ", and the label it has there can be given under the same name followed by " + TemplateValues.LABEL_SUFFIX;
            }
        } else if (template.isDatePlaceholder(iri)) {
            List<DatePrecision> precisions = template.getDatePrecisions(iri);
            kind = DatePrecision.describe(precisions.isEmpty() ? DatePrecision.ALL : precisions) + ", such as 2026, 2026-11, 2026-11-19 or 2026-11-19T12:00:00Z";
        } else if (template.isLiteralPlaceholder(iri)) {
            kind = template.isSparqlPlaceholder(iri) ? "a SPARQL query" : template.isLongLiteralPlaceholder(iri) ? "a text, which can be long" : "a text";
            if (template.isDatatypeSelectable(iri)) {
                List<IRI> datatypes = template.getPossibleDatatypes(iri);
                kind = "a literal of one of the datatypes " + String.join(", ", datatypes.stream().map(PlaceholderMatcher::getDatatypeLabel).toList())
                        + "; the datatype is given under the same name followed by " + TemplateValues.DATATYPE_SUFFIX
                        + ", and is " + PlaceholderMatcher.getDatatypeLabel(datatypes.get(0)) + " if none is given";
            } else if (template.getDatatype(iri) != null) {
                kind = "a literal of the datatype " + PlaceholderMatcher.getDatatypeLabel(template.getDatatype(iri));
            }
            if (template.getLanguageTag(iri) != null) kind += " in the language '" + template.getLanguageTag(iri) + "'";
            if (template.isLanguageTagSelectable(iri)) {
                List<String> tags = template.getPossibleLanguageTags(iri);
                kind += "; its language tag is given under the same name followed by " + TemplateValues.LANGUAGE_SUFFIX
                        + (tags == null || tags.isEmpty() ? "" : " (" + String.join(", ", tags) + ")");
            }
        } else {
            kind = "an IRI, a name for a resource that gets its IRI within the nanopublication, or a literal in Turtle syntax, such as \"text\" or \"text\"@en";
        }
        if (template.getRegex(iri) != null) kind += "; has to match the pattern " + template.getRegex(iri);
        return kind;
    }

}
