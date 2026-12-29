package org.nanopub.extra.security;

import jakarta.xml.bind.DatatypeConverter;
import net.trustyuri.ArtifactCode;
import net.trustyuri.TrustyUriException;
import net.trustyuri.TrustyUriUtils;
import net.trustyuri.rdf.RdfFileContent;
import net.trustyuri.rdf.RdfHasher;
import net.trustyuri.rdf.RdfPreprocessor;
import net.trustyuri.rdf.TransformRdf;
import org.eclipse.rdf4j.model.*;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.RDFHandlerException;
import org.nanopub.*;
import org.nanopub.trusty.TempUriReplacer;
import org.nanopub.trusty.TrustyNanopubUtils;
import org.nanopub.vocabulary.NPX;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.KeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Utility class for handling nanopub signatures.
 */
public class SignatureUtils {

    private static final ValueFactory vf = SimpleValueFactory.getInstance();
    private static final Logger logger = LoggerFactory.getLogger(SignatureUtils.class);

    private SignatureUtils() {
    }  // no instances allowed

    /**
     * Extracts the signature element from a nanopub.
     *
     * @param nanopub the nanopub to extract the signature element from
     * @return the signature element, or null if no signature element is found
     * @throws org.nanopub.extra.security.MalformedCryptoElementException if the signature element is malformed
     */
    public static NanopubSignatureElement getSignatureElement(Nanopub nanopub) throws MalformedCryptoElementException {
        IRI signatureUri = getSignatureElementUri(nanopub);
        if (signatureUri == null) {
            return null;
        }
        NanopubSignatureElement se = new NanopubSignatureElement(nanopub.getUri(), signatureUri);

        for (Statement st : nanopub.getHead()) se.addTargetStatement(st);
        for (Statement st : nanopub.getAssertion()) se.addTargetStatement(st);
        for (Statement st : nanopub.getProvenance()) se.addTargetStatement(st);

        for (Statement st : nanopub.getPubinfo()) {
            if (!st.getSubject().equals(signatureUri)) {
                se.addTargetStatement(st);
                continue;
            }
            if (st.getPredicate().equals(NPX.HAS_SIGNATURE)) {
                // This statement is the only one that is *not* added as a target statement
                if (!(st.getObject() instanceof Literal)) {
                    throw new MalformedCryptoElementException("Literal expected as signature: " + st.getObject());
                }
                se.setSignatureLiteral((Literal) st.getObject());
            } else {
                se.addTargetStatement(st);
                if (st.getPredicate().equals(NPX.HAS_PUBLIC_KEY)) {
                    if (!(st.getObject() instanceof Literal)) {
                        throw new MalformedCryptoElementException("Literal expected as public key: " + st.getObject());
                    }
                    se.setPublicKeyLiteral((Literal) st.getObject());
                } else if (st.getPredicate().equals(NPX.HAS_ALGORITHM)) {
                    if (!(st.getObject() instanceof Literal)) {
                        throw new MalformedCryptoElementException("Literal expected as algorithm: " + st.getObject());
                    }
                    se.setAlgorithm((Literal) st.getObject());
                } else if (st.getPredicate().equals(NPX.SIGNED_BY)) {
                    if (!(st.getObject() instanceof IRI)) {
                        throw new MalformedCryptoElementException("URI expected as signer: " + st.getObject());
                    }
                    se.addSigner((IRI) st.getObject());
                }
                // We ignore other type of information at this point, but can consider it in the future.
            }
        }
        if (se.getSignature() == null) {
            throw new MalformedCryptoElementException("Signature element without signature");
        }
        if (se.getAlgorithm() == null) {
            throw new MalformedCryptoElementException("Signature element without algorithm");
        }
        if (se.getPublicKeyString() == null) {
            // We require a full public key for now, but plan to support public key fingerprints as an alternative.
            throw new MalformedCryptoElementException("Signature element without public key");
        }
        return se;
    }

    /**
     * Checks if the given signature element has a valid signature.
     *
     * @param se the signature element to check
     * @return true if the signature is valid, false otherwise
     * @throws java.security.GeneralSecurityException if there is an error in the cryptographic operations
     */
    public static boolean hasValidSignature(NanopubSignatureElement se) throws GeneralSecurityException {
        String artifactCode = TrustyUriUtils.getArtifactCode(se.getTargetNanopubUri().toString());
        List<Statement> statements = RdfPreprocessor.run(se.getTargetStatements(), artifactCode);
        Signature signature = Signature.getInstance("SHA256with" + se.getAlgorithm().name());
        KeySpec publicSpec = new X509EncodedKeySpec(DatatypeConverter.parseBase64Binary(se.getPublicKeyString()));
        PublicKey publicKey = KeyFactory.getInstance(se.getAlgorithm().name()).generatePublic(publicSpec);
        signature.initVerify(publicKey);

        String digestString = RdfHasher.getDigestString(statements);
        if (logger.isTraceEnabled()) {
            logger.trace("Signature input for {}:\n{}", se.getTargetNanopubUri(), digestString);
        }

        signature.update(digestString.getBytes());
        boolean valid = signature.verify(se.getSignature());
        logger.debug("Signature of nanopub {} is {}", se.getTargetNanopubUri(), valid ? "valid" : "INVALID");
        return valid;
    }

    /**
     * Creates a signed nanopub from a pre-nanopub.
     *
     * @param preNanopub the pre-nanopub to sign
     * @param c          the transform context containing the key and signature algorithm
     * @return the signed nanopub
     * @throws java.security.GeneralSecurityException    if there is an error in the cryptographic operations
     * @throws org.eclipse.rdf4j.rio.RDFHandlerException if there is an error in handling RDF data
     * @throws net.trustyuri.TrustyUriException          if there is an error in handling Trusty URIs
     * @throws org.nanopub.MalformedNanopubException     if the pre-nanopub is malformed
     */
    public static Nanopub createSignedNanopub(Nanopub preNanopub, TransformContext c)
            throws GeneralSecurityException, RDFHandlerException, TrustyUriException, MalformedNanopubException {

        c.getSignatureAlgorithm().requireSupportedForSigning();
        String preNanopubUri = preNanopub.getUri().stringValue();
        if (!preNanopub.getHeadUri().stringValue().startsWith(preNanopubUri) ||
            !preNanopub.getAssertionUri().stringValue().startsWith(preNanopubUri) ||
            !preNanopub.getProvenanceUri().stringValue().startsWith(preNanopubUri) ||
            !preNanopub.getPubinfoUri().stringValue().startsWith(preNanopubUri)) {
            throw new TrustyUriException("Graph URIs need have the nanopub URI as prefix: " + preNanopubUri + "...");
        }
        List<Statement> illTyped = NanopubUtils.getIllTypedLiteralStatements(preNanopub);
        if (!illTyped.isEmpty()) {
            throw new MalformedNanopubException("Nanopub has ill-typed literal(s) and cannot be signed: " +
                    NanopubUtils.describeIllTypedLiteral(illTyped.getFirst()));
        }
        List<Statement> invalidSparql = NanopubUtils.getInvalidSparqlStatements(preNanopub);
        if (!invalidSparql.isEmpty()) {
            throw new MalformedNanopubException("Nanopub has invalid SPARQL and cannot be signed: " +
                    NanopubUtils.describeInvalidSparql(invalidSparql.getFirst()));
        }

        RdfFileContent r = new RdfFileContent(RDFFormat.TRIG);
        IRI npUri;
        IRI signer = c.getSigner();
        Map<Resource, IRI> tempUriReplacerMap = null;
        if (TempUriReplacer.hasTempUri(preNanopub)) {
            npUri = vf.createIRI(TempUriReplacer.normUri);
            tempUriReplacerMap = new HashMap<>();
            NanopubUtils.propagateToHandler(preNanopub, new TempUriReplacer(preNanopub, r, tempUriReplacerMap));
            // The signer statement is added further below and therefore bypasses the replacement above.
            // If the signer is introduced by this very nanopub (self-signed introduction of an agent),
            // its temporary URI has to be replaced here too:
            if (signer != null && signer.stringValue().startsWith(preNanopubUri)) {
                IRI replacedSigner = vf.createIRI(signer.stringValue().replace(preNanopubUri, TempUriReplacer.normUri));
                tempUriReplacerMap.put(signer, replacedSigner);
                signer = replacedSigner;
            }
        } else {
            npUri = preNanopub.getUri();
            NanopubUtils.propagateToHandler(preNanopub, r);
        }
        r = c.resolveCrossRefs(r);
        preNanopub = new NanopubImpl(r.getStatements(), r.getNamespaces());
        c.mergeTransformMap(tempUriReplacerMap);

        Signature signature = Signature.getInstance("SHA256with" + c.getSignatureAlgorithm().name());
        signature.initSign(c.getKey().getPrivate());

        List<Statement> preStatements = NanopubUtils.getStatements(preNanopub);
        IRI piUri = preNanopub.getPubinfoUri();
        Map<String, String> nsMap = new HashMap<>();
        if (preNanopub instanceof NanopubWithNs preNanopubNs) {
            for (String prefix : preNanopubNs.getNsPrefixes()) {
                nsMap.put(prefix, preNanopubNs.getNamespace(prefix));
            }
        }

        // Removing trusty URI if one is already present:
        if (TrustyNanopubUtils.isValidTrustyNanopub(preNanopub)) {
            String ac = TrustyUriUtils.getArtifactCode(preNanopub.getUri().toString());
            preStatements = ArtifactCodeUtils.removeArtifactCode(preStatements, ac);
            npUri = (IRI) ArtifactCodeUtils.removeArtifactCode(npUri, ac);
            piUri = (IRI) ArtifactCodeUtils.removeArtifactCode(piUri, ac);
            for (String prefix : nsMap.keySet()) {
                nsMap.put(prefix, ArtifactCodeUtils.removeArtifactCode(nsMap.get(prefix), ac));
            }
        }

        // Adding signature element:
        IRI signatureElUri = vf.createIRI(npUri + NanopubUtils.SIGNATURE_SUFFIX);
        String publicKeyString = encodePublicKey(c.getKey().getPublic());
        Literal publicKeyLiteral = vf.createLiteral(publicKeyString);
        preStatements.add(vf.createStatement(signatureElUri, NPX.HAS_SIGNATURE_TARGET, npUri, piUri));
        preStatements.add(vf.createStatement(signatureElUri, NPX.HAS_PUBLIC_KEY, publicKeyLiteral, piUri));
        Literal algorithmLiteral = vf.createLiteral(c.getSignatureAlgorithm().name());
        preStatements.add(vf.createStatement(signatureElUri, NPX.HAS_ALGORITHM, algorithmLiteral, piUri));
        if (signer != null) {
            preStatements.add(vf.createStatement(signatureElUri, NPX.SIGNED_BY, signer, piUri));
        }

        // Preprocess statements that are covered by signature:
        RdfFileContent preContent = new RdfFileContent(RDFFormat.TRIG);
        preContent.startRDF();
        for (Statement st : preStatements) preContent.handleStatement(st);
        preContent.endRDF();
        RdfFileContent preprocessedContent = new RdfFileContent(RDFFormat.TRIG);
        RdfPreprocessor rp = new RdfPreprocessor(preprocessedContent, npUri, TrustyNanopubUtils.transformRdfSetting);

        // Required preprocessing for RdfHasher:
        try {
            preContent.propagate(rp);
        } catch (RDFHandlerException ex) {
            throw new TrustyUriException(ex);
        }

        // Create signature:
        signature.update(RdfHasher.getDigestString(preprocessedContent.getStatements()).getBytes());
        byte[] signatureBytes = signature.sign();
        Literal signatureLiteral = vf.createLiteral(DatatypeConverter.printBase64Binary(signatureBytes));

        // Preprocess signature statement:
        List<Statement> sigStatementList = new ArrayList<>();
        sigStatementList.add(vf.createStatement(signatureElUri, NPX.HAS_SIGNATURE, signatureLiteral, piUri));
        Statement preprocessedSigStatement = RdfPreprocessor.run(sigStatementList, npUri, TrustyNanopubUtils.transformRdfSetting).getFirst();

        // Combine all statements:
        RdfFileContent signedContent = new RdfFileContent(RDFFormat.TRIG);
        signedContent.startRDF();
        for (String prefix : nsMap.keySet()) {
            signedContent.handleNamespace(prefix, nsMap.get(prefix));
        }
        signedContent.handleNamespace(NPX.PREFIX, NPX.NAMESPACE);
        for (Statement st : preprocessedContent.getStatements()) {
            signedContent.handleStatement(st);
        }
        signedContent.handleStatement(preprocessedSigStatement);
        signedContent.endRDF();

        // Create nanopub object:
        NanopubRdfHandler nanopubHandler = new NanopubRdfHandler();
        IRI trustyUri = TransformRdf.transformPreprocessed(signedContent, npUri, nanopubHandler, TrustyNanopubUtils.transformRdfSetting);
        Map<Resource, IRI> transformMap = TransformRdf.finalizeTransformMap(rp.getTransformMap(), ArtifactCode.of(TrustyUriUtils.getArtifactCode(trustyUri.toString())));
        c.mergeTransformMap(transformMap);
        return nanopubHandler.getNanopub();
    }

    /**
     * Encodes a public key to a base64 string.
     *
     * @param publicKey the public key to encode
     * @return the base64 encoded public key string
     */
    public static String encodePublicKey(PublicKey publicKey) {
        return DatatypeConverter.printBase64Binary(publicKey.getEncoded()).replaceAll("\\s", "");
    }

    private static IRI getSignatureElementUri(Nanopub nanopub) throws MalformedCryptoElementException {
        IRI signatureElementUri = null;
        for (Statement st : nanopub.getPubinfo()) {
            if (!st.getPredicate().equals(NPX.HAS_SIGNATURE_TARGET)) {
                continue;
            }
            if (!st.getObject().equals(nanopub.getUri())) {
                continue;
            }
            if (!(st.getSubject() instanceof IRI)) {
                throw new MalformedCryptoElementException("Signature element must be identified by URI");
            }
            if (signatureElementUri != null) {
                throw new MalformedCryptoElementException("Multiple signature elements found");
            }
            signatureElementUri = (IRI) st.getSubject();
        }
        return signatureElementUri;
    }

    /**
     * This includes legacy signatures. Might include false positives.
     *
     * @param nanopub the nanopub to check
     * @return true if the nanopub seems to have a signature, false otherwise
     */
    public static boolean seemsToHaveSignature(Nanopub nanopub) {
        for (Statement st : nanopub.getPubinfo()) {
            if (st.getPredicate().equals(NPX.HAS_SIGNATURE_ELEMENT)) {
                return true;
            }
            if (st.getPredicate().equals(NPX.HAS_SIGNATURE_TARGET)) {
                return true;
            }
            if (st.getPredicate().equals(NPX.HAS_SIGNATURE)) {
                return true;
            }
            if (st.getPredicate().equals(NPX.HAS_PUBLIC_KEY)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the full file path for a given filename.
     *
     * @param filename the filename to process
     * @return the full file path, replacing a leading '~' with the user's home directory
     */
    public static String getFullFilePath(String filename) {
        if (filename.startsWith("~")) {
            return System.getProperty("user.home") + "/" + filename.substring(1);
        }
        return filename;
    }

    /**
     * Compare the public key from the tc and the signedNp.
     *
     * @param tc       the TransformContext containing the key
     * @param signedNp the signed nanopub to check
     * @throws org.nanopub.extra.security.MalformedCryptoElementException if not both contain the same public key
     */
    public static void assertMatchingPubkeys(TransformContext tc, Nanopub signedNp) throws MalformedCryptoElementException {
        String oldPubKey = SignatureUtils.getSignatureElement(signedNp).getPublicKeyString();
        String newPubKey = SignatureUtils.encodePublicKey(tc.getKey().getPublic());
        if (!oldPubKey.equals(newPubKey)) {
            throw new MalformedCryptoElementException("The old public key does not match the new public key");
        }
    }

    /**
     * Extracts the public key string from the signature element of a nanopub, if it exists and is valid.
     *
     * @param nanopub the nanopub to extract the public key from
     * @return the public key string if a valid signature element is found, null otherwise
     */
    public static String getPubKey(Nanopub nanopub) {
        NanopubSignatureElement signatureElement;
        try {
            signatureElement = SignatureUtils.getSignatureElement(nanopub);
            if (signatureElement != null && SignatureUtils.hasValidSignature(signatureElement) && signatureElement.getPublicKeyString() != null) {
                return signatureElement.getPublicKeyString();
            }
        } catch (MalformedCryptoElementException | GeneralSecurityException ex) {
            // Returning null is a normal outcome here, so this is not an error for the caller.
            logger.warn("Could not check the signature of nanopub {}; treating it as unsigned: {}", nanopub.getUri(), ex.getMessage());
            logger.debug("Signature check of nanopub {} failed", nanopub.getUri(), ex);
        }
        return null;
    }

}
