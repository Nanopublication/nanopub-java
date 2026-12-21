package org.nanopub.extra.services;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Multimap;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * A query to run and the values of its parameters. The query is named by its ID, or by a
 * short name that a space gives it, such as {@code find-things} (see {@link QueryNames}).
 * <p>
 * Before a query is run, its parameters are held against those that the query has:
 * <ul>
 *   <li>A query that is named by a short name of a space and that requires a parameter
 *       {@code space} for an IRI gets that space for it, unless a value is given. An optional
 *       parameter is not filled this way, and neither is one of a query that is named by its
 *       ID.</li>
 *   <li>A required parameter without a value gives a {@link MissingParameterException}, and
 *       no query service is asked.</li>
 * </ul>
 * A query that cannot be retrieved, so that its parameters are not known, is run with the
 * parameters as given.
 * <pre>{@code
 * ApiResponse answer = new QueryRequest("find-things").setImportSpace("example").add("type", typeIri).run();
 * }</pre>
 */
public class QueryRequest {

    /**
     * The name of the parameter that takes the imported space by default.
     */
    public static final String SPACE_PARAM = "space";

    private final String query;
    private final Multimap<String, String> params = ArrayListMultimap.create();
    private String importSpace;

    /**
     * Creates a request for a query, without values for its parameters.
     *
     * @param query the ID of the query, of the form "artifactCode/querySuffix", or a short name
     *              that the imported space gives to a query
     */
    public QueryRequest(String query) {
        this.query = Objects.requireNonNull(query, "query");
    }

    /**
     * @return the ID or the short name of the query, as it was given
     */
    public String getQuery() {
        return query;
    }

    /**
     * Sets the space whose short names can be used for the query in place of its ID.
     *
     * @param importSpace the IRI of the space, or its path in the namespace of spaces
     *                    ({@link ShortNames#SPACES_NAMESPACE}); or null for none
     * @return this object
     */
    public QueryRequest setImportSpace(String importSpace) {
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
     * Gives a value for a parameter, in addition to those it has: a parameter that can be
     * given several times takes all of them.
     *
     * @param name  the name of the parameter (see {@link QueryTemplate#getParamName(String)})
     * @param value the value: an IRI in full, or the text of a literal
     * @return this object
     */
    public QueryRequest add(String name, String value) {
        params.put(Objects.requireNonNull(name, "name"), Objects.requireNonNull(value, "value"));
        return this;
    }

    /**
     * Gives the value of a parameter, in place of those it has.
     *
     * @param name  the name of the parameter (see {@link QueryTemplate#getParamName(String)})
     * @param value the value: an IRI in full, or the text of a literal
     * @return this object
     */
    public QueryRequest set(String name, String value) {
        params.removeAll(Objects.requireNonNull(name, "name"));
        return add(name, value);
    }

    /**
     * @return the values that are given for the parameters, by the names of the parameters;
     * changes to it are changes to this request
     */
    public Multimap<String, String> getParams() {
        return params;
    }

    /**
     * Runs the query and returns its answer. A short name is looked up and the query is
     * retrieved from the nanopublication network, as for {@link #prepare()}.
     *
     * @return the answer of the query
     * @throws ShortNames.NotResolvedException if the query is named by a short name that
     *                                         cannot be replaced by an ID
     * @throws MissingParameterException       if a required parameter has no value
     * @throws FailedApiCallException          if the call of the query fails
     * @throws APINotReachableException        if no query service gives an answer
     * @throws NotEnoughAPIInstancesException  if there is no query service to ask
     */
    public ApiResponse run() throws ShortNames.NotResolvedException, MissingParameterException, FailedApiCallException, APINotReachableException, NotEnoughAPIInstancesException {
        return QueryAccess.get(prepare());
    }

    /**
     * Returns the reference to the query as it is to be run, for
     * {@link QueryAccess#get(QueryRef)} or {@link QueryAccess#call(QueryRef)}: with the ID
     * that a short name stands for, and with the parameters completed and checked. This
     * request is not changed. The names of the space are asked from the query services, and
     * the query is retrieved from the nanopublication network.
     *
     * @return the reference to the query
     * @throws ShortNames.NotResolvedException if the query is named by a short name and no
     *                                         space is given, or if the space gives the name
     *                                         to no query or to more than one, or if the names
     *                                         cannot be looked up
     * @throws MissingParameterException       if a required parameter has no value
     */
    public QueryRef prepare() throws ShortNames.NotResolvedException, MissingParameterException {
        return prepare(GovernedVersions.NETWORK::query, QueryRequest::retrieve);
    }

    /**
     * Returns the reference to the query as it is to be run, as {@link #prepare()} does, with
     * the given ways to look up the names of a space and to retrieve a query.
     *
     * @param names   answers the query for the short names of a space, and throws a
     *                {@link GovernedVersions.LookupFailedException} if it cannot; it is asked
     *                only for a query that is named by a short name
     * @param queries gives the query for an ID, or null if it cannot be retrieved, in which
     *                case the parameters are taken as given
     * @return the reference to the query
     * @throws ShortNames.NotResolvedException if the query is named by a short name that
     *                                         cannot be replaced by an ID
     * @throws MissingParameterException       if a required parameter has no value
     */
    public QueryRef prepare(Function<QueryRef, ApiResponse> names, Function<String, QueryTemplate> queries) throws ShortNames.NotResolvedException, MissingParameterException {
        String queryId = query;
        // Only a query that is named by a short name of a space takes that space by default.
        String spaceIri = null;
        if (ShortNames.isName(query)) {
            if (importSpace == null) {
                throw new ShortNames.NotResolvedException("The query '" + query + "' is a short name, and no space is given to look it up in:"
                        + " give the space that is imported, or name the query by its ID");
            }
            spaceIri = ShortNames.getSpaceIri(importSpace);
            queryId = QueryNames.resolve(spaceIri, query, names);
        }
        Multimap<String, String> completed = ArrayListMultimap.create(params);
        complete(queries.apply(queryId), completed, spaceIri);
        return new QueryRef(queryId, completed);
    }

    /**
     * Completes the given parameters and checks them against those that the query has.
     * <p>
     * With a space, a query that requires a parameter {@code space} for an IRI gets that space
     * for it, unless a value is given. An optional parameter is never filled this way, so such
     * a query can still be run without it.
     *
     * @param query    the query, or null if it could not be retrieved, in which case nothing is done
     * @param params   the given parameters, to which the space is added where it is used
     * @param spaceIri the IRI of the space in which the short name of the query was looked up;
     *                 or null for a query that is named by its ID, which gets no default
     * @throws MissingParameterException if a required parameter is left without a value
     */
    public static void complete(QueryTemplate query, Multimap<String, String> params, String spaceIri) throws MissingParameterException {
        if (query == null) return;
        List<String> missing = new ArrayList<>();
        for (String placeholder : query.getPlaceholdersList()) {
            if (QueryTemplate.isOptionalPlaceholder(placeholder)) continue;
            String name = QueryTemplate.getParamName(placeholder);
            if (params.containsKey(name) || missing.contains(name)) continue;
            if (spaceIri != null && SPACE_PARAM.equals(name) && QueryTemplate.isIriPlaceholder(placeholder)) {
                params.put(name, spaceIri);
                continue;
            }
            missing.add(name);
        }
        if (!missing.isEmpty()) throw new MissingParameterException(query.getQueryId(), missing, describeParams(query));
    }

    /**
     * Describes the parameters of a query in one line of text: each with its name, whether it
     * is required, and whether it can be given several times.
     *
     * @param query the query
     * @return the description
     */
    public static String describeParams(QueryTemplate query) {
        List<String> names = new ArrayList<>();
        List<String> parts = new ArrayList<>();
        for (String placeholder : query.getPlaceholdersList()) {
            String name = QueryTemplate.getParamName(placeholder);
            if (names.contains(name)) continue;
            names.add(name);
            parts.add(name + " (" + (QueryTemplate.isOptionalPlaceholder(placeholder) ? "optional" : "required")
                    + (QueryTemplate.isMultiPlaceholder(placeholder) ? ", can be given several times" : "") + ")");
        }
        return String.join(", ", parts);
    }

    // A query that cannot be retrieved is not held against its parameters.
    private static QueryTemplate retrieve(String queryId) {
        try {
            return new QueryTemplate(queryId);
        } catch (RuntimeException ex) {
            return null;
        }
    }

}
