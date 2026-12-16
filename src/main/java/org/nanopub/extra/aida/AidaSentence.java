package org.nanopub.extra.aida;

import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * The IRI that the AIDA scheme gives a sentence: {@link AidaPattern#AIDA_URI_PREFIX} followed by
 * the URL-encoded sentence. The IRI is built from the sentence alone, so the same sentence has
 * the same IRI wherever it is written.
 */
public final class AidaSentence {

    private AidaSentence() {
    }

    /**
     * Returns the IRI of a sentence. The sentence is encoded as a template encodes the value of
     * an auto-escape placeholder, so that the IRI is the one that the template "Expressing a
     * statement as an AIDA sentence" gives the same sentence.
     *
     * @param sentence the sentence, which has to end with a full stop
     * @return the IRI of the sentence
     * @throws IllegalArgumentException if this is not a sentence that can have such an IRI
     */
    public static IRI toIri(String sentence) {
        if (sentence == null || sentence.isBlank()) throw new IllegalArgumentException("No sentence is given");
        if (sentence.contains("\n") || sentence.contains("\r")) throw new IllegalArgumentException("An AIDA sentence has no line break: " + sentence);
        if (!sentence.equals(sentence.strip())) throw new IllegalArgumentException("An AIDA sentence has no space before or after it: '" + sentence + "'");
        if (!sentence.endsWith(".")) throw new IllegalArgumentException("An AIDA sentence ends with a full stop: " + sentence);
        return SimpleValueFactory.getInstance().createIRI(AidaPattern.AIDA_URI_PREFIX + URLEncoder.encode(sentence, StandardCharsets.UTF_8));
    }

    /**
     * Returns the sentence of an IRI of the AIDA scheme.
     *
     * @param iri the IRI
     * @return the sentence
     * @throws IllegalArgumentException if the IRI is not one of the AIDA scheme
     */
    public static String toSentence(String iri) {
        if (iri == null || !iri.startsWith(AidaPattern.AIDA_URI_PREFIX) || iri.length() == AidaPattern.AIDA_URI_PREFIX.length()) {
            throw new IllegalArgumentException("Not an IRI of the AIDA scheme, which starts with " + AidaPattern.AIDA_URI_PREFIX + ": " + iri);
        }
        return AidaPattern.getAidaText(SimpleValueFactory.getInstance().createIRI(iri));
    }

}
