package org.nanopub.extra.security;

import jakarta.xml.bind.DatatypeConverter;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.vocabulary.XSD;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Represents a signature element in a Nanopub.
 */
public class NanopubSignatureElement extends CryptoElement {

    private IRI targetNanopubUri;
    private byte[] signature;
    private Set<IRI> signers = new LinkedHashSet<>();
    private List<Statement> targetStatements = new ArrayList<>();

    NanopubSignatureElement(IRI targetNanopubUri, IRI uri) {
        super(uri);
        this.targetNanopubUri = targetNanopubUri;
    }

    /**
     * Returns the IRI of the target Nanopub that this signature is associated with.
     *
     * @return the IRI of the target Nanopub
     */
    public IRI getTargetNanopubUri() {
        return targetNanopubUri;
    }

    /**
     * Sets the signature from its literal. The statement that holds this literal is the one
     * statement of a nanopublication that its signature does not cover, while the trusty URI
     * does. It is therefore accepted in one form only, so that a signature belongs to exactly
     * one nanopublication: a plain string literal with the Base64 text exactly as an encoder
     * writes it.
     *
     * @param signatureLiteral the object of the npx:hasSignature statement
     * @throws MalformedCryptoElementException if a signature is already set, or the literal is
     *                                         not a plain string in canonical Base64 form
     */
    void setSignatureLiteral(Literal signatureLiteral) throws MalformedCryptoElementException {
        if (signature != null) {
            throw new MalformedCryptoElementException("Two signatures found for signature element");
        }
        if (signatureLiteral.getLanguage().isPresent() || !XSD.STRING.equals(signatureLiteral.getDatatype())) {
            throw new MalformedCryptoElementException("Signature has to be a plain string literal");
        }
        String label = signatureLiteral.getLabel();
        byte[] bytes;
        try {
            bytes = DatatypeConverter.parseBase64Binary(label);
        } catch (IllegalArgumentException ex) {
            // The parser passes over most of what is not Base64, but not over everything.
            bytes = null;
        }
        if (bytes == null || bytes.length == 0 || !DatatypeConverter.printBase64Binary(bytes).equals(label)) {
            throw new MalformedCryptoElementException("Signature is not in canonical Base64 form");
        }
        signature = bytes;
    }

    /**
     * Returns the signature as a byte array.
     *
     * @return the signature byte array
     */
    public byte[] getSignature() {
        return signature;
    }

    void addSigner(IRI signer) {
        signers.add(signer);
    }

    /**
     * Returns the set of IRIs representing the signers of this Nanopub signature.
     *
     * @return a set of IRIs of signers
     */
    public Set<IRI> getSigners() {
        return signers;
    }

    void addTargetStatement(Statement st) {
        targetStatements.add(st);
    }

    /**
     * Returns the list of target statements that are part of this signature element.
     *
     * @return a list of target statements
     */
    public List<Statement> getTargetStatements() {
        return targetStatements;
    }

}
