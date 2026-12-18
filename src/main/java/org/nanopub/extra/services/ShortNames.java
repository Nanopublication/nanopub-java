package org.nanopub.extra.services;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * The short names that a space gives to resources, such as {@code evidence-item} for a
 * template or {@code find-things} for a query, by which the resource can be named in place
 * of its IRI by whoever imports the space.
 * <p>
 * A space gives a name with {@code gen:hasShortName}, in a nanopublication of its admins or
 * maintainers that lists or pins the resource. Which nanopublications count is decided by
 * the queries that return the names; this class only assembles their inputs and reads their
 * results. The names of templates and the names of queries are separate lists, each with a
 * query of its own (see {@link QueryNames} and {@code org.nanopub.templates.TemplateNames}).
 */
public class ShortNames {

    private ShortNames() {
    }

    /**
     * The namespace of spaces, which a space can be named relative to: {@code example} for
     * {@code https://w3id.org/spaces/example}.
     */
    public static final String SPACES_NAMESPACE = "https://w3id.org/spaces/";

    /**
     * The length a short name can have at most.
     */
    public static final int MAX_LENGTH = 40;

    // Lowercase letters, digits and single hyphens, starting with a letter: nothing that an
    // IRI, a path, a file name or the ID of a query has to have, so a name is told from these
    // as it is written.
    private static final Pattern NAME = Pattern.compile("[a-z][a-z0-9]*(-[a-z0-9]+)*");

    /**
     * Says whether the given text can be a short name: lowercase letters of the basic Latin
     * alphabet, digits and single hyphens, starting with a letter and not ending in a
     * hyphen, and at most {@link #MAX_LENGTH} characters.
     *
     * @param text what a resource is named by
     * @return true if it is written as a short name, false if not, as for any IRI
     */
    public static boolean isName(String text) {
        return text != null && text.length() <= MAX_LENGTH && NAME.matcher(text).matches();
    }

    /**
     * Returns the IRI of the space that is given by its IRI or relative to
     * {@link #SPACES_NAMESPACE}.
     *
     * @param space the IRI of the space, or its path in the namespace of spaces
     * @return the IRI of the space
     */
    public static String getSpaceIri(String space) {
        String trimmed = space.trim();
        return trimmed.contains(":") ? trimmed : SPACES_NAMESPACE + trimmed.replaceFirst("^/+", "");
    }

    /**
     * A short name of a space and what it stands for.
     *
     * @param name    the short name
     * @param target  the IRI the name stands for
     * @param source  how the space gives the name: {@code listed} for a maintained resource
     *                of the space, {@code pinned} for a pin
     * @param nanopub the nanopublication that gives the name
     */
    public record Entry(String name, String target, String source, String nanopub) {
    }

    /**
     * Says that a short name cannot be replaced by what it stands for: it is not written as
     * one, or the space gives it to nothing or to more than one resource, or the names of the
     * space cannot be looked up.
     */
    public static class NotResolvedException extends Exception {

        /**
         * @param message why the name cannot be replaced
         */
        public NotResolvedException(String message) {
            super(message);
        }

    }

    /**
     * Builds the reference to a query for the short names of a space.
     *
     * @param queryId  the query that returns the names, with the parameters {@code space} and
     *                 {@code name}
     * @param spaceIri the IRI of the space
     * @param name     the short name to look up, or null for all names of the space
     * @return the query reference
     */
    public static QueryRef getQueryRef(String queryId, String spaceIri, String name) {
        Multimap<String, String> params = ArrayListMultimap.create();
        params.put("space", spaceIri);
        if (name != null) params.put("name", name);
        return new QueryRef(queryId, params);
    }

    /**
     * Returns the short names of a space, or the entries for one of them.
     *
     * @param queryId      the query that returns the names
     * @param targetColumn the column of its answer that holds what a name stands for
     * @param spaceIri     the IRI of the space
     * @param name         the short name to look up, or null for all names of the space
     * @param query        answers the query, and throws a
     *                     {@link GovernedVersions.LookupFailedException} if it cannot
     * @return the entries, in the order of the query: by name
     * @throws NotResolvedException if the query is not answered
     */
    public static List<Entry> list(String queryId, String targetColumn, String spaceIri, String name, Function<QueryRef, ApiResponse> query) throws NotResolvedException {
        ApiResponse response;
        try {
            response = query.apply(getQueryRef(queryId, spaceIri, name));
        } catch (GovernedVersions.LookupFailedException ex) {
            throw new NotResolvedException("The short names of the space <" + spaceIri + "> cannot be looked up: " + ex.getMessage());
        }
        List<Entry> entries = new ArrayList<>();
        if (response == null) return entries;
        for (ApiResponseEntry row : response.getData()) {
            String rowName = row.get("name");
            String target = row.get(targetColumn);
            // The query gives only names that are written as such; one that is not is ignored
            // here too, so that nothing else can be taken for a name.
            if (!isName(rowName) || target == null || target.isBlank()) continue;
            if (name != null && !name.equals(rowName)) continue;
            entries.add(new Entry(rowName, target, row.get("source"), row.get("np")));
        }
        return entries;
    }

    /**
     * Returns what a short name of a space stands for.
     *
     * @param queryId      the query that returns the names
     * @param targetColumn the column of its answer that holds what a name stands for
     * @param kind         what the names are given to, for the messages: {@code template} or
     *                     {@code query}
     * @param how          how the resource is named otherwise, for the messages: {@code IRI}
     *                     or {@code ID}
     * @param spaceIri     the IRI of the space
     * @param name         the short name
     * @param query        answers the query
     * @return the IRI the name stands for
     * @throws NotResolvedException if the text is not written as a short name, if the space
     *                              gives the name to nothing or to more than one resource, or
     *                              if the query is not answered
     */
    public static String resolve(String queryId, String targetColumn, String kind, String how, String spaceIri, String name, Function<QueryRef, ApiResponse> query) throws NotResolvedException {
        if (!isName(name)) {
            throw new NotResolvedException("'" + name + "' is not a short name: a short name has lowercase letters, digits and single hyphens,"
                    + " starts with a letter, and has at most " + MAX_LENGTH + " characters");
        }
        Set<String> targets = new LinkedHashSet<>();
        for (Entry entry : list(queryId, targetColumn, spaceIri, name, query)) targets.add(entry.target());
        if (targets.isEmpty()) {
            throw new NotResolvedException("The space <" + spaceIri + "> gives the short name '" + name + "' to no " + kind);
        }
        if (targets.size() > 1) {
            // Not a choice to make here: which of them is meant is for the space to say.
            throw new NotResolvedException("The space <" + spaceIri + "> gives the short name '" + name + "' to more than one " + kind + ": <"
                    + String.join(">, <", targets) + ">. Name the " + kind + " by its " + how);
        }
        return targets.iterator().next();
    }

}
