package org.nanopub.extra.services;

import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The short names that a space gives to queries, such as {@code find-things}, by which a
 * query can be run in place of its ID.
 * <p>
 * A space gives a name with {@code gen:hasShortName} in the nanopublication that pins the
 * query to the space. The name stands for the query that is pinned, which is one version of
 * a query. Who can give a name, and which pin counts if a query is pinned more than once, is
 * decided by the {@link #GET_NAMED_QUERIES_OF_SPACE} query (see {@link ShortNames}).
 */
public class QueryNames {

    private QueryNames() {
    }

    /**
     * The query that gives the short names of the queries of a space, or what one of them
     * stands for.
     */
    public static final String GET_NAMED_QUERIES_OF_SPACE = "RAXqlKFvjpTrZH4IGG6rgOapm6PEoSy6vLkbx_3XiExxg/get-named-queries-of-space";

    // The IRI of a query in its nanopublication, which ends with the ID of the query.
    private static final Pattern QUERY_IRI = Pattern.compile("https://w3id\\.org/np/(RA[A-Za-z0-9_-]{43}[/#][^/#]+)");

    /**
     * Builds the reference to the query for the short names of the queries of a space.
     *
     * @param spaceIri the IRI of the space
     * @param name     the short name to look up, or null for all names of the space
     * @return the query reference
     */
    public static QueryRef getQueryRef(String spaceIri, String name) {
        return ShortNames.getQueryRef(GET_NAMED_QUERIES_OF_SPACE, spaceIri, name);
    }

    /**
     * Returns the short names of the queries of a space, or the entries for one of them.
     *
     * @param spaceIri the IRI of the space
     * @param name     the short name to look up, or null for all names of the space
     * @param query    answers the query, and throws a
     *                 {@link GovernedVersions.LookupFailedException} if it cannot
     * @return the entries, in the order of the query: by name
     * @throws ShortNames.NotResolvedException if the query is not answered
     */
    public static List<ShortNames.Entry> list(String spaceIri, String name, Function<QueryRef, ApiResponse> query) throws ShortNames.NotResolvedException {
        return ShortNames.list(GET_NAMED_QUERIES_OF_SPACE, "query", spaceIri, name, query);
    }

    /**
     * Returns the ID of the query that a short name of a space stands for.
     *
     * @param spaceIri the IRI of the space
     * @param name     the short name
     * @param query    answers the query for the names
     * @return the ID of the query, of the form "artifactCode/querySuffix"
     * @throws ShortNames.NotResolvedException if the space gives the name to no query, or to
     *                                         more than one, or to what is not the IRI of a
     *                                         query, or if the query for the names is not
     *                                         answered
     */
    public static String resolve(String spaceIri, String name, Function<QueryRef, ApiResponse> query) throws ShortNames.NotResolvedException {
        String iri = ShortNames.resolve(GET_NAMED_QUERIES_OF_SPACE, "query", "query", "ID", spaceIri, name, query);
        Matcher matcher = QUERY_IRI.matcher(iri);
        if (!matcher.matches()) {
            throw new ShortNames.NotResolvedException("The space <" + spaceIri + "> gives the short name '" + name + "' to <" + iri
                    + ">, which is not the IRI of a query in a nanopublication");
        }
        return matcher.group(1);
    }

}
