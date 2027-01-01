package org.nanopub;

import net.trustyuri.TrustyUriUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.http.client.config.CookieSpecs;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;
import org.eclipse.rdf4j.model.*;
import org.eclipse.rdf4j.model.datatypes.XMLDatatypeUtil;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.vocabulary.*;
import org.eclipse.rdf4j.rio.*;
import org.eclipse.rdf4j.rio.helpers.BasicParserSettings;
import org.nanopub.extra.services.SparqlSyntax;
import org.nanopub.trusty.TempUriReplacer;
import org.nanopub.trusty.TrustyNanopubUtils;
import org.nanopub.vocabulary.KPXL_GRLC;
import org.nanopub.vocabulary.NP;
import org.nanopub.vocabulary.NPX;
import org.nanopub.vocabulary.PAV;
import org.nanopub.vocabulary.RDFG;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Utility class for working with Nanopubs.
 *
 * @author Tobias Kuhn
 */
public class NanopubUtils {

    private static final Logger logger = LoggerFactory.getLogger(NanopubUtils.class);

    private static final List<Pair<String, String>> defaultNamespaces = new ArrayList<>();
    private static final Random random = new Random();
    private static final ValueFactory vf = SimpleValueFactory.getInstance();
    private static CloseableHttpClient httpClient;
    private static CloseableHttpClient publicOnlyHttpClient;

    /**
     * The initial checksum for a Nanopub, which is a base64-encoded 32-byte zero array.
     */
    public static final String INIT_CHECKSUM = TrustyUriUtils.getBase64(new byte[32]);

    /**
     * The local name of a nanopublication's head graph, below its own URI.
     */
    public static final String HEAD_SUFFIX = "Head";

    /**
     * The local name of a nanopublication's assertion graph, below its own URI.
     */
    public static final String ASSERTION_SUFFIX = "assertion";

    /**
     * The local name of a nanopublication's provenance graph, below its own URI.
     */
    public static final String PROVENANCE_SUFFIX = "provenance";

    /**
     * The local name of a nanopublication's publication info graph, below its own URI.
     */
    public static final String PUBINFO_SUFFIX = "pubinfo";

    /**
     * The local name of the signature element a signed nanopublication carries, below its own
     * URI.
     */
    public static final String SIGNATURE_SUFFIX = "sig";

    /**
     * The local names a nanopublication uses for its own parts: its four graphs and its
     * signature element. A resource minted under one of these names below the same URI is not
     * a resource of its own but the part whose name it took, so tools that mint identifiers
     * within a nanopublication have to keep clear of them.
     */
    public static final Set<String> RESERVED_LOCAL_NAMES =
            Set.of(HEAD_SUFFIX, ASSERTION_SUFFIX, PROVENANCE_SUFFIX, PUBINFO_SUFFIX, SIGNATURE_SUFFIX);

    /**
     * Whether the given local name is one a nanopublication uses for one of its own parts.
     *
     * @param localName the local name to check, as it appears below a nanopublication's URI
     * @return true if a resource of that name would be one of the nanopublication's own parts
     */
    public static boolean isReservedLocalName(String localName) {
        return RESERVED_LOCAL_NAMES.contains(localName);
    }

    private NanopubUtils() {
    }  // no instances allowed

    static {
        defaultNamespaces.add(Pair.of(RDF.PREFIX, RDF.NAMESPACE));
        defaultNamespaces.add(Pair.of(RDFS.PREFIX, RDFS.NAMESPACE));
        defaultNamespaces.add(Pair.of(RDFG.PREFIX, RDFG.NAMESPACE));
        defaultNamespaces.add(Pair.of(XSD.PREFIX, XSD.NAMESPACE));
        defaultNamespaces.add(Pair.of(OWL.PREFIX, OWL.NAMESPACE));
        defaultNamespaces.add(Pair.of("dct", DCTERMS.NAMESPACE));
        defaultNamespaces.add(Pair.of("dce", DC.NAMESPACE));
        defaultNamespaces.add(Pair.of(PAV.PREFIX, PAV.NAMESPACE));
        defaultNamespaces.add(Pair.of(PROV.PREFIX, PROV.NAMESPACE));
        defaultNamespaces.add(Pair.of(NP.PREFIX, NP.NAMESPACE));
    }

    /**
     * Returns the default namespaces used in Nanopubs.
     *
     * @return a list of pairs containing namespace prefixes and URIs
     */
    public static List<Pair<String, String>> getDefaultNamespaces() {
        return defaultNamespaces;
    }

    /**
     * Returns a sorted list of all statements in the given Nanopub.
     * The order is: head, assertion, provenance, pubinfo.
     *
     * @param nanopub the Nanopub to get the statements from
     * @return a sorted list of statements
     */
    public static List<Statement> getStatements(Nanopub nanopub) {
        List<Statement> s = new ArrayList<>();
        s.addAll(getSortedList(nanopub.getHead()));
        s.addAll(getSortedList(nanopub.getAssertion()));
        s.addAll(getSortedList(nanopub.getProvenance()));
        s.addAll(getSortedList(nanopub.getPubinfo()));
        return s;
    }

    /**
     * Returns the statements of the given Nanopub whose object is a literal that does not have a valid
     * value for the datatype it declares, across all four graphs. Only XML Schema datatypes are
     * considered, as only those have a lexical space we can check here.
     * <p>
     * Such literals make a nanopub invalid, but nanopubs carrying them exist in the wild and can still
     * be loaded and read; only signing them is refused.
     *
     * @param nanopub the Nanopub to check
     * @return the statements with an ill-typed literal, in the order of {@link #getStatements(Nanopub)}
     */
    public static List<Statement> getIllTypedLiteralStatements(Nanopub nanopub) {
        List<Statement> illTyped = new ArrayList<>();
        for (Statement st : getStatements(nanopub)) {
            if (!(st.getObject() instanceof Literal l)) continue;
            IRI datatype = l.getDatatype();
            if (!XMLDatatypeUtil.isBuiltInDatatype(datatype)) continue;
            if (!XMLDatatypeUtil.isValidValue(l.getLabel(), datatype)) {
                illTyped.add(st);
            }
        }
        return illTyped;
    }

    /**
     * Describes an ill-typed literal as found by {@link #getIllTypedLiteralStatements(Nanopub)}.
     *
     * @param st a statement whose object is an ill-typed literal
     * @return a human-readable description of the invalid value
     */
    public static String describeIllTypedLiteral(Statement st) {
        Literal l = (Literal) st.getObject();
        return "Invalid value for datatype " + l.getDatatype().stringValue() + ": \"" + l.getLabel() +
                "\" (as object of " + st.getPredicate().stringValue() + ")";
    }

    /**
     * Returns the statements of the given Nanopub whose object is a SPARQL query, declared with
     * {@link org.nanopub.vocabulary.KPXL_GRLC#SPARQL}, that does not parse, across all four graphs.
     * <p>
     * A nanopub cannot be edited after the fact, so a grlc query nanopub whose SPARQL is broken is
     * broken permanently: it can never run. Such nanopubs are therefore refused by the signing and
     * publishing steps, but ones published before that check exist in the wild and can still be loaded
     * and read.
     *
     * @param nanopub the Nanopub to check
     * @return the statements with an unparseable SPARQL query, in the order of {@link #getStatements(Nanopub)}
     */
    public static List<Statement> getInvalidSparqlStatements(Nanopub nanopub) {
        List<Statement> invalid = new ArrayList<>();
        for (Statement st : getStatements(nanopub)) {
            if (!st.getPredicate().equals(KPXL_GRLC.SPARQL)) continue;
            if (!(st.getObject() instanceof Literal l)) continue;
            if (!SparqlSyntax.isValid(l.getLabel())) {
                invalid.add(st);
            }
        }
        return invalid;
    }

    /**
     * Describes an unparseable SPARQL query as found by {@link #getInvalidSparqlStatements(Nanopub)}.
     *
     * @param st a statement whose object is a SPARQL query that does not parse
     * @return a human-readable description of the syntax error
     */
    public static String describeInvalidSparql(Statement st) {
        Literal l = (Literal) st.getObject();
        return "Invalid SPARQL as object of " + st.getPredicate().stringValue() + ": " +
                SparqlSyntax.getSyntaxError(l.getLabel());
    }

    private static List<Statement> getSortedList(Set<Statement> s) {
        List<Statement> l = new ArrayList<>(s);
        l.sort((st1, st2) -> {
            // TODO better sorting
            // it works fine for now, since AbstractStatement has a valid toString()
            // implementation, which does not consist of any runtime object references
            return st1.toString().compareTo(st2.toString());
        });
        return l;
    }

    /**
     * Writes the given Nanopub to the specified output stream in the given RDF format.
     *
     * @param nanopub the Nanopub to write
     * @param out     the output stream to write to
     * @param format  the RDF format to use
     * @throws org.eclipse.rdf4j.rio.RDFHandlerException if an error occurs while writing
     */
    public static void writeToStream(Nanopub nanopub, OutputStream out, RDFFormat format) throws RDFHandlerException {
        writeNanopub(nanopub, format, new OutputStreamWriter(out, StandardCharsets.UTF_8));
    }

    /**
     * Writes the given Nanopub to a string in the specified RDF format.
     *
     * @param nanopub the Nanopub to write
     * @param format  the RDF format to use
     * @return a string representation of the Nanopub in the specified format
     * @throws org.eclipse.rdf4j.rio.RDFHandlerException if an error occurs while writing
     * @throws java.io.IOException                       if an I/O error occurs
     */
    public static String writeToString(Nanopub nanopub, RDFFormat format) throws RDFHandlerException, IOException {
        try (StringWriter sw = new StringWriter()) {
            writeNanopub(nanopub, format, sw);
            return sw.toString();
        }
    }

    private static void writeNanopub(Nanopub nanopub, RDFFormat format, Writer writer) throws RDFHandlerException {
        try {
            if (format.equals(TrustyNanopubUtils.STNP_FORMAT)) {
                writer.write(TrustyNanopubUtils.getTrustyDigestString(nanopub));
                writer.flush();
            } else {
                RDFWriter rdfWriter = Rio.createWriter(format, writer);
                propagateToHandler(nanopub, rdfWriter);
            }
        } catch (IOException ex) {
            throw new RuntimeException(ex);
        }
    }

    /**
     * Propagates the Nanopub to the given RDFHandler, starting with the RDF header and namespaces.
     *
     * @param nanopub the Nanopub to propagate
     * @param handler the RDFHandler to propagate to
     * @throws org.eclipse.rdf4j.rio.RDFHandlerException if an error occurs while handling RDF
     */
    public static void propagateToHandler(Nanopub nanopub, RDFHandler handler) throws RDFHandlerException {
        handler.startRDF();
        if (nanopub instanceof NanopubWithNs np && !np.getNsPrefixes().isEmpty()) {
            for (String p : np.getNsPrefixes()) {
                handler.handleNamespace(p, np.getNamespace(p));
            }
        } else {
            handler.handleNamespace("this", nanopub.getUri().toString());
            for (Pair<String, String> p : defaultNamespaces) {
                handler.handleNamespace(p.getLeft(), p.getRight());
            }
        }
        for (Statement st : getStatements(nanopub)) {
            handler.handleStatement(st);
        }
        handler.endRDF();
    }

    /**
     * Creates an RDFParser for the specified RDF format.
     *
     * @param format the RDF format to create a parser for
     * @return an RDFParser configured for the specified format
     */
    public static RDFParser getParser(RDFFormat format) {
        RDFParser p = Rio.createParser(format);
        p.getParserConfig().set(BasicParserSettings.NAMESPACES, new HashSet<>());
        return p;
    }

    /**
     * Returns a set of prefixes used in the Nanopub's namespaces.
     *
     * @param np the Nanopub to analyze
     * @return a set of namespace prefixes
     */
    public static Set<String> getUsedPrefixes(NanopubWithNs np) {
        Set<String> usedPrefixes = new HashSet<>();
        CustomTrigWriter writer = new CustomTrigWriter(usedPrefixes);
        try {
            NanopubUtils.propagateToHandler(np, writer);
        } catch (RDFHandlerException ex) {
            logger.warn("Could not collect the prefixes used by nanopub {}; returning the {} found so far", np.getUri(), usedPrefixes.size(), ex);
            return usedPrefixes;
        }
        return usedPrefixes;
    }

    /**
     * Returns a label for the Nanopub, which is derived from its assertion and pubinfo.
     * The label is constructed from RDFS labels and DCTERMS titles.
     *
     * @param np the Nanopub to get the label for
     * @return a string label for the Nanopub, or null if no label can be found
     */
    public static String getLabel(Nanopub np) {
        final String separator = " ";
        String npLabel = "", npTitle = "", aLabel = "", aTitle = "", introLabel = "";
        final IRI npId = np.getUri();
        final IRI aId = np.getAssertionUri();
        final Map<IRI, Boolean> introMap = new HashMap<>();
        for (Statement st : np.getPubinfo()) {
            final Resource subj = st.getSubject();
            final IRI pred = st.getPredicate();
            final Value obj = st.getObject();
            if (subj.equals(npId) && pred.equals(RDFS.LABEL) && obj instanceof Literal) {
                npLabel += separator + obj.stringValue();
            }
            if (subj.equals(npId) && (pred.equals(DCTERMS.TITLE) || pred.equals(DC.TITLE)) && obj instanceof Literal) {
                npTitle += separator + obj.stringValue();
            }
            if (subj.equals(npId) && (pred.equals(NPX.INTRODUCES) || pred.equals(NPX.DESCRIBES) || pred.equals(NPX.EMBEDS)) && obj instanceof IRI) {
                introMap.put((IRI) obj, true);
            }
        }
        for (Statement st : np.getProvenance()) {
            final Resource subj = st.getSubject();
            final IRI pred = st.getPredicate();
            final Value obj = st.getObject();
            if (subj.equals(aId) && pred.equals(RDFS.LABEL) && obj instanceof Literal) {
                aLabel += separator + obj.stringValue();
            }
            if (subj.equals(aId) && pred.equals(DCTERMS.TITLE) && obj instanceof Literal) {
                aTitle += separator + obj.stringValue();
            }
        }
        for (Statement st : np.getAssertion()) {
            final Resource subj = st.getSubject();
            final IRI pred = st.getPredicate();
            final Value obj = st.getObject();
            if (subj.equals(aId) && pred.equals(RDFS.LABEL) && obj instanceof Literal) {
                aLabel += separator + obj.stringValue();
            }
            if (subj.equals(aId) && (pred.equals(DCTERMS.TITLE) || pred.equals(DC.TITLE)) && obj instanceof Literal) {
                aTitle += separator + obj.stringValue();
            }
            if (introMap.containsKey(subj) && pred.equals(RDFS.LABEL) && obj instanceof Literal) {
                introLabel += separator + obj.stringValue();
            }
        }
        if (!npLabel.isEmpty()) return npLabel.substring(1);
        if (!npTitle.isEmpty()) return npTitle.substring(1);
        if (!aLabel.isEmpty()) return aLabel.substring(1);
        if (!aTitle.isEmpty()) return aTitle.substring(1);
        if (!introLabel.isEmpty()) return introLabel.substring(1);
        return null;
    }

    /**
     * Returns a description for the Nanopub, which is derived from its assertion, pubinfo, and introduction.
     * The description is constructed from DCTERMS descriptions, RDFS comments, and SKOS definitions.
     *
     * @param np the Nanopub to get the description for
     * @return a string description for the Nanopub, or null if no description can be found
     */
    public static String getDescription(Nanopub np) {
        String npDesc = "", npComment = "", npDef = "", aDesc = "", aComment = "", aDef = "", iDesc = "", iComment = "", iDef = "";
        final IRI npId = np.getUri();
        final IRI aId = np.getAssertionUri();
        final Map<IRI, Boolean> introMap = new HashMap<>();
        for (Statement st : np.getPubinfo()) {
            final Resource subj = st.getSubject();
            final IRI pred = st.getPredicate();
            final Value obj = st.getObject();
            if (!subj.equals(npId)) continue;
            if (obj instanceof Literal) {
                if (pred.equals(DCTERMS.DESCRIPTION) || pred.equals(DC.DESCRIPTION)) {
                    npDesc += "\n" + obj.stringValue();
                } else if (pred.equals(RDFS.COMMENT)) {
                    npComment += "\n" + obj.stringValue();
                } else if (pred.equals(SKOS.DEFINITION)) {
                    npDef += "\n" + obj.stringValue();
                }
            } else {
                if (pred.equals(NPX.INTRODUCES) || pred.equals(NPX.DESCRIBES) || pred.equals(NPX.EMBEDS)) {
                    introMap.put((IRI) obj, true);
                }
            }
        }
        for (Statement st : np.getProvenance()) {
            final Resource subj = st.getSubject();
            final IRI pred = st.getPredicate();
            final Value obj = st.getObject();
            if (!(obj instanceof Literal)) continue;
            if (!subj.equals(aId)) continue;
            if (pred.equals(DCTERMS.DESCRIPTION) || pred.equals(DC.DESCRIPTION)) {
                aDesc += "\n" + obj.stringValue();
            } else if (pred.equals(RDFS.COMMENT)) {
                aComment += "\n" + obj.stringValue();
            } else if (pred.equals(SKOS.DEFINITION)) {
                aDef += "\n" + obj.stringValue();
            }
        }
        for (Statement st : np.getAssertion()) {
            final Resource subj = st.getSubject();
            final IRI pred = st.getPredicate();
            final Value obj = st.getObject();
            if (!(obj instanceof Literal)) continue;
            if (subj.equals(aId)) {
                if (pred.equals(DCTERMS.DESCRIPTION) || pred.equals(DC.DESCRIPTION)) {
                    aDesc += "\n" + obj.stringValue();
                } else if (pred.equals(RDFS.COMMENT)) {
                    aComment += "\n" + obj.stringValue();
                } else if (pred.equals(SKOS.DEFINITION)) {
                    aDef += "\n" + obj.stringValue();
                }
            }
            if (introMap.containsKey(subj)) {
                if (pred.equals(DCTERMS.DESCRIPTION) || pred.equals(DC.DESCRIPTION)) {
                    iDesc += " " + obj.stringValue();
                } else if (pred.equals(RDFS.COMMENT)) {
                    iComment += " " + obj.stringValue();
                } else if (pred.equals(SKOS.DEFINITION)) {
                    iDef += " " + obj.stringValue();
                }
            }
        }
        String description = "";
        if (!npDesc.isEmpty()) description += npDesc;
        if (!npComment.isEmpty()) description += npComment;
        if (!npDef.isEmpty()) description += npDef;
        if (!aDesc.isEmpty()) description += aDesc;
        if (!aComment.isEmpty()) description += aComment;
        if (!aDef.isEmpty()) description += aDef;
        if (!iDesc.isEmpty()) description += iDesc;
        if (!iComment.isEmpty()) description += iComment;
        if (!iDef.isEmpty()) description += iDef;
        if (description.isEmpty()) return null;
        return description.substring(1);
    }

    /**
     * Returns a set of types for the given Nanopub.
     * Types are derived from RDF type statements in the assertion and pubinfo,
     * as well as introduction nanopubs.
     *
     * @param np the Nanopub to get the types for
     * @return a set of IRI types associated with the Nanopub
     */
    public static Set<IRI> getTypes(Nanopub np) {
        final Set<IRI> types = new HashSet<>();
        final IRI npId = np.getUri();
        final IRI aId = np.getAssertionUri();
        final Map<IRI, Boolean> introMap = new HashMap<>();
        for (Statement st : np.getPubinfo()) {
            final Resource subj = st.getSubject();
            final IRI pred = st.getPredicate();
            final Value obj = st.getObject();
            if (subj.equals(npId) && pred.equals(RDF.TYPE) && obj instanceof IRI) {
                types.add((IRI) obj);
            }
            if (subj.equals(npId) && pred.equals(NPX.HAS_NANOPUB_TYPE) && obj instanceof IRI) {
                types.add((IRI) obj);
            }
            if (subj.equals(npId) && (pred.equals(NPX.INTRODUCES) || pred.equals(NPX.DESCRIBES) || pred.equals(NPX.EMBEDS)) && obj instanceof IRI) {
                introMap.put((IRI) obj, true);
            }
        }
        for (Statement st : np.getProvenance()) {
            final Resource subj = st.getSubject();
            final IRI pred = st.getPredicate();
            final Value obj = st.getObject();
            if (subj.equals(aId) && pred.equals(RDF.TYPE) && obj instanceof IRI) {
                types.add((IRI) obj);
            }
        }
        Resource onlySubjectInAssertion = null;
        List<IRI> allTypes = new ArrayList<>();
        boolean hasOnlySubjectInAssertion = true;
        IRI onlyPredicateInAssertion = null;
        boolean hasOnlyPredicateInAssertion = true;
        for (Statement st : np.getAssertion()) {
            final Resource subj = st.getSubject();
            final IRI pred = st.getPredicate();
            final Value obj = st.getObject();
            if (pred.equals(RDF.TYPE) && obj instanceof IRI) {
                allTypes.add((IRI) obj);
                if (subj.equals(aId)) types.add((IRI) obj);
                if (introMap.containsKey(subj)) types.add((IRI) obj);
            }
            if (pred.equals(NPX.DECLARED_BY)) {
                // This predicate is used in introduction nanopubs for users. To simplify backwards compatibility,
                // this predicate is treated as a special case that triggers a type assignment.
                types.add(pred);
            }
            if (onlySubjectInAssertion == null) {
                onlySubjectInAssertion = subj;
            } else if (!onlySubjectInAssertion.equals(subj)) {
                hasOnlySubjectInAssertion = false;
            }
            if (onlyPredicateInAssertion == null) {
                onlyPredicateInAssertion = pred;
            } else if (!onlyPredicateInAssertion.equals(pred)) {
                hasOnlyPredicateInAssertion = false;
            }
        }
        if (hasOnlySubjectInAssertion) types.addAll(allTypes);
        if (hasOnlyPredicateInAssertion) types.add(onlyPredicateInAssertion);
        return types;
    }

    /**
     * For the first 32 bytes of the checksum, XOR them with the nanupub ID (starting at 3rd character)
     *
     * @param nanopubId the IRI of the Nanopub
     * @param checksum  the base64-encoded checksum to update
     * @return base64 representation of (checksum XOR nanopubId)
     */
    public static String updateXorChecksum(IRI nanopubId, String checksum) {
        byte[] checksumBytes = TrustyUriUtils.getBase64Bytes(checksum);
        if (checksumBytes.length < 32) {
            throw new IllegalArgumentException("Checksum must be at least 32 bytes long.");
        }
        byte[] addBytes = TrustyUriUtils.getBase64Bytes(TrustyUriUtils.getArtifactCode(nanopubId.stringValue()).substring(2));
        for (int i = 0; i < 32; i++) {
            checksumBytes[i] = (byte) (checksumBytes[i] ^ addBytes[i]);
        }
        return TrustyUriUtils.getBase64(checksumBytes);
    }

    /**
     * The most redirects that a request follows. A chain through w3id.org to the place a
     * resource is served from takes two or three.
     */
    private static final int MAX_REDIRECTS = 10;

    private static RequestConfig requestConfig() {
        return RequestConfig.custom().setConnectTimeout(10000).setConnectionRequestTimeout(10000).setSocketTimeout(10000)
                .setMaxRedirects(MAX_REDIRECTS).setCookieSpec(CookieSpecs.STANDARD).build();
    }

    /**
     * Returns a singleton instance of CloseableHttpClient with a custom configuration. It is
     * meant for requests to services that the program is set up to use, such as registries and
     * query services. For a URL that comes from data, use {@link #getPublicOnlyHttpClient()}.
     *
     * @return a CloseableHttpClient instance
     */
    public static CloseableHttpClient getHttpClient() {
        if (httpClient == null) {
            PoolingHttpClientConnectionManager connManager = new PoolingHttpClientConnectionManager();
            connManager.setDefaultMaxPerRoute(200);
            connManager.setMaxTotal(400);
            httpClient = HttpClientBuilder.create().setDefaultRequestConfig(requestConfig()).setConnectionManager(connManager).build();
        }
        return httpClient;
    }

    /**
     * Returns a singleton instance of CloseableHttpClient for requests to a URL that comes
     * from data, such as an address found in a nanopublication. It connects to public addresses
     * only, also where a request is redirected, see {@link UrlGuard}.
     *
     * @return a CloseableHttpClient instance that reaches public addresses only
     */
    public static synchronized CloseableHttpClient getPublicOnlyHttpClient() {
        if (publicOnlyHttpClient == null) {
            publicOnlyHttpClient = HttpClientBuilder.create().setDefaultRequestConfig(requestConfig())
                    .setDnsResolver(UrlGuard.DNS_RESOLVER).setMaxConnPerRoute(20).setMaxConnTotal(100).build();
        }
        return publicOnlyHttpClient;
    }

    /**
     * Creates a temporary Nanopub IRI with a random integer.
     *
     * @return a new IRI for a temporary Nanopub
     */
    public static IRI createTempNanopubIri() {
        return vf.createIRI(TempUriReplacer.tempUri + Math.abs(random.nextInt()) + "/");
    }

    /**
     * Retrieves a set of introduced IRI IDs from the nanopublication.
     *
     * @param np the nanopublication from which to extract introduced IRI IDs
     * @return a set of introduced IRI IDs
     */
    public static Set<String> getIntroducedIriIds(Nanopub np) {
        Set<String> introducedIriIds = new HashSet<>();
        for (Statement st : np.getPubinfo()) {
            if (!st.getSubject().equals(np.getUri())) {
                continue;
            }
            IRI p = st.getPredicate();
            if (!p.equals(NPX.INTRODUCES) && !p.equals(NPX.DESCRIBES) && !p.equals(NPX.EMBEDS)) {
                continue;
            }
            if (st.getObject() instanceof IRI obj) {
                introducedIriIds.add(obj.stringValue());
            }
        }
        return introducedIriIds;
    }

    /**
     * Retrieves a set of embedded IRI IDs from the nanopublication.
     *
     * @param np the nanopublication from which to extract embedded IRI IDs
     * @return a set of embedded IRI IDs
     */
    public static Set<String> getEmbeddedIriIds(Nanopub np) {
        Set<String> embeddedIriIds = new HashSet<>();
        for (Statement st : np.getPubinfo()) {
            if (!st.getSubject().equals(np.getUri())) {
                continue;
            }
            if (!st.getPredicate().equals(NPX.EMBEDS)) {
                continue;
            }
            if (st.getObject() instanceof IRI obj) {
                embeddedIriIds.add(obj.stringValue());
            }
        }
        return embeddedIriIds;
    }

}
