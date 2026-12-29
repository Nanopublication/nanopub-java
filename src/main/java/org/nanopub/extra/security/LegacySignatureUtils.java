package org.nanopub.extra.security;

import jakarta.xml.bind.DatatypeConverter;
import net.trustyuri.TrustyUriException;
import net.trustyuri.TrustyUriUtils;
import net.trustyuri.rdf.RdfFileContent;
import net.trustyuri.rdf.RdfHasher;
import net.trustyuri.rdf.RdfPreprocessor;
import net.trustyuri.rdf.TransformRdf;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.ValueFactory;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.rio.RDFFormat;
import org.eclipse.rdf4j.rio.RDFHandlerException;
import org.nanopub.MalformedNanopubException;
import org.nanopub.Nanopub;
import org.nanopub.NanopubRdfHandler;
import org.nanopub.NanopubUtils;
import org.nanopub.trusty.TrustyNanopubUtils;
import org.nanopub.vocabulary.NPX;

import java.security.*;
import java.security.spec.KeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.List;

/**
 * Utility class for handling legacy nanopub signatures.
 */
public class LegacySignatureUtils {

    private LegacySignatureUtils() {
    }  // no instances allowed

    /**
     * Extracts the signature element from a nanopub.
     *
     * @param nanopub the nanopub to extract the signature element from
     * @return the extracted NanopubSignatureElement, or null if no signature element is found
     * @throws org.nanopub.extra.security.MalformedCryptoElementException if the signature element is malformed
     */
    public static NanopubSignatureElement getSignatureElement(Nanopub nanopub) throws MalformedCryptoElementException {
        IRI signatureUri = getSignatureElementUri(nanopub);
        if (signatureUri == null) return null;
        NanopubSignatureElement se = new NanopubSignatureElement(nanopub.getUri(), signatureUri);

        for (Statement st : nanopub.getHead()) se.addTargetStatement(st);
        for (Statement st : nanopub.getAssertion()) se.addTargetStatement(st);
        for (Statement st : nanopub.getProvenance()) se.addTargetStatement(st);

        for (Statement st : nanopub.getPubinfo()) {
            if (!st.getSubject().equals(signatureUri)) {
                if (!st.getPredicate().equals(NPX.HAS_SIGNATURE_ELEMENT)) {
                    se.addTargetStatement(st);
                }
                continue;
            }
            if (st.getPredicate().equals(NPX.HAS_SIGNATURE)) {
                if (!(st.getObject() instanceof Literal)) {
                    throw new MalformedCryptoElementException("Literal expected as signature: " + st.getObject());
                }
                se.setSignatureLiteral((Literal) st.getObject());
            } else if (st.getPredicate().equals(NPX.HAS_PUBLIC_KEY)) {
                if (!(st.getObject() instanceof Literal)) {
                    throw new MalformedCryptoElementException("Literal expected as public key: " + st.getObject());
                }
                se.setPublicKeyLiteral((Literal) st.getObject());
            } else if (st.getPredicate().equals(NPX.SIGNED_BY)) {
                if (!(st.getObject() instanceof IRI)) {
                    throw new MalformedCryptoElementException("URI expected as signer: " + st.getObject());
                }
                se.addSigner((IRI) st.getObject());
            } else {
                se.addTargetStatement(st);
            }
        }
        if (se.getSignature() == null) {
            throw new MalformedCryptoElementException("Signature element without signature");
        }
        if (se.getPublicKeyString() == null) {
            throw new MalformedCryptoElementException("Signature element without public key");
        }
        se.setAlgorithm(SignatureAlgorithm.DSA);
        return se;
    }

    /**
     * Checks if the given NanopubSignatureElement has a valid signature.
     *
     * @param se the NanopubSignatureElement to check
     * @return true if the signature is valid, false otherwise
     * @throws java.security.GeneralSecurityException if there is an error in the cryptographic operations
     */
    public static boolean hasValidSignature(NanopubSignatureElement se) throws GeneralSecurityException {
        String artifactCode = TrustyUriUtils.getArtifactCode(se.getTargetNanopubUri().toString());
        List<Statement> statements = RdfPreprocessor.run(se.getTargetStatements(), artifactCode);
        Signature signature = Signature.getInstance("SHA1withDSA");
        KeySpec publicSpec = new X509EncodedKeySpec(DatatypeConverter.parseBase64Binary(se.getPublicKeyString()));
        PublicKey publicKey = KeyFactory.getInstance("DSA").generatePublic(publicSpec);
        signature.initVerify(publicKey);
        // Legacy signatures apply double digesting:
        signature.update(RdfHasher.digest(statements).digest());
        return signature.verify(se.getSignature());
    }

    /**
     * Creates a signed nanopub from a preNanopub and a key pair and signer IRI.
     *
     * @param preNanopub the nanopub to sign
     * @param key        the key pair to sign with
     * @param signer     the IRI of the signer
     * @return the signed nanopub
     * @throws java.security.GeneralSecurityException    if there is an error in the cryptographic operations
     * @throws org.eclipse.rdf4j.rio.RDFHandlerException if there is an error in handling RDF
     * @throws net.trustyuri.TrustyUriException          if there is an error in handling URIs
     * @throws org.nanopub.MalformedNanopubException     if the nanopub is malformed
     * @deprecated Signatures of this kind are made with DSA and SHA-1, and the nanopublication
     * services do not read them. Sign with {@link SignatureUtils#createSignedNanopub} instead.
     */
    @Deprecated
    public static Nanopub createSignedNanopub(Nanopub preNanopub, KeyPair key, IRI signer)
            throws GeneralSecurityException, RDFHandlerException, TrustyUriException, MalformedNanopubException {
        Signature dsaSignature = Signature.getInstance("SHA1withDSA");
        dsaSignature.initSign(key.getPrivate());

        RdfFileContent content = new RdfFileContent(RDFFormat.TRIG);
        NanopubUtils.propagateToHandler(preNanopub, content);
        content = RdfPreprocessor.run(content, preNanopub.getUri(), TrustyNanopubUtils.transformRdfSetting);

        // Legacy signatures apply double digesting:
        dsaSignature.update(RdfHasher.digest(content.getStatements()).digest());
        byte[] signatureBytes = dsaSignature.sign();
        String signatureString = DatatypeConverter.printBase64Binary(signatureBytes);

        ValueFactory vf = SimpleValueFactory.getInstance();
        RdfFileContent signatureContent = new RdfFileContent(RDFFormat.TRIG);
        IRI signatureElUri = vf.createIRI(preNanopub.getUri() + NanopubUtils.SIGNATURE_SUFFIX);
        signatureContent.startRDF();
        signatureContent.handleNamespace(NPX.PREFIX, NPX.NAMESPACE);
        IRI npUri = preNanopub.getUri();
        IRI piUri = preNanopub.getPubinfoUri();
        signatureContent.handleStatement(vf.createStatement(npUri, NPX.HAS_SIGNATURE_ELEMENT, signatureElUri, piUri));
        String publicKeyString = DatatypeConverter.printBase64Binary(key.getPublic().getEncoded()).replaceAll("\\s", "");
        Literal publicKeyLiteral = vf.createLiteral(publicKeyString);
        signatureContent.handleStatement(vf.createStatement(signatureElUri, NPX.HAS_PUBLIC_KEY, publicKeyLiteral, piUri));
        Literal signatureLiteral = vf.createLiteral(signatureString);
        signatureContent.handleStatement(vf.createStatement(signatureElUri, NPX.HAS_SIGNATURE, signatureLiteral, piUri));
        if (signer != null) {
            signatureContent.handleStatement(vf.createStatement(signatureElUri, NPX.SIGNED_BY, signer, piUri));
        }
        signatureContent.endRDF();
        signatureContent = RdfPreprocessor.run(signatureContent, preNanopub.getUri(), TrustyNanopubUtils.transformRdfSetting);

        RdfFileContent signedContent = new RdfFileContent(RDFFormat.TRIG);
        signedContent.startRDF();
        content.propagate(signedContent, false);
        signatureContent.propagate(signedContent, false);
        signedContent.endRDF();
        NanopubRdfHandler nanopubHandler = new NanopubRdfHandler();
        TransformRdf.transformPreprocessed(signedContent, preNanopub.getUri(), nanopubHandler, TrustyNanopubUtils.transformRdfSetting);
        return nanopubHandler.getNanopub();
    }

    private static IRI getSignatureElementUri(Nanopub nanopub) throws MalformedCryptoElementException {
        IRI signatureElementUri = null;
        for (Statement st : nanopub.getPubinfo()) {
            if (!st.getSubject().equals(nanopub.getUri())) continue;
            if (!st.getPredicate().equals(NPX.HAS_SIGNATURE_ELEMENT)) continue;
            if (!(st.getObject() instanceof IRI)) {
                throw new MalformedCryptoElementException("Signature element must be identified by URI");
            }
            if (signatureElementUri != null) {
                throw new MalformedCryptoElementException("Multiple signature elements found");
            }
            signatureElementUri = (IRI) st.getObject();
        }
        return signatureElementUri;
    }

}
