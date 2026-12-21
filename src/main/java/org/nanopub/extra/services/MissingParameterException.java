package org.nanopub.extra.services;

import java.util.List;

/**
 * Says that a query requires a parameter that has no value. This is found from the query
 * itself, before any query service is asked.
 */
public class MissingParameterException extends Exception {

    private final String queryId;
    private final List<String> missingParams;
    private final String paramsDescription;

    /**
     * @param queryId           the ID of the query
     * @param missingParams     the names of the required parameters that have no value
     * @param paramsDescription the parameters of the query, each with whether it is required
     *                          and whether it can be given several times
     */
    public MissingParameterException(String queryId, List<String> missingParams, String paramsDescription) {
        super("The query " + queryId + " requires the parameter" + (missingParams.size() == 1 ? "" : "s") + " '" + String.join("', '", missingParams) + "'"
                + "\nParameters of the query: " + paramsDescription);
        this.queryId = queryId;
        this.missingParams = List.copyOf(missingParams);
        this.paramsDescription = paramsDescription;
    }

    /**
     * @return the ID of the query
     */
    public String getQueryId() {
        return queryId;
    }

    /**
     * @return the names of the required parameters that have no value
     */
    public List<String> getMissingParams() {
        return missingParams;
    }

    /**
     * @return the parameters of the query, each with whether it is required and whether it can
     * be given several times, as one line of text
     */
    public String getParamsDescription() {
        return paramsDescription;
    }

}
