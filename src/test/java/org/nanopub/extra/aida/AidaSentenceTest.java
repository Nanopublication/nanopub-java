package org.nanopub.extra.aida;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link AidaSentence} and the {@link AidaIri} command.
 */
class AidaSentenceTest {

    private static final String SENTENCE = "Regular end-of-lecture quizzes improve retention after one week.";
    private static final String IRI = "http://purl.org/aida/Regular+end-of-lecture+quizzes+improve+retention+after+one+week.";

    @Test
    void sentenceGivesItsIri() {
        assertEquals(IRI, AidaSentence.toIri(SENTENCE).stringValue());
    }

    @Test
    void charactersOutsideOfAnIriAreEscaped() {
        assertEquals("http://purl.org/aida/Caf%C3%A9s+sell+%22flat+whites%22%2C+50%25+of+them.",
                AidaSentence.toIri("Cafés sell \"flat whites\", 50% of them.").stringValue());
    }

    @Test
    void iriGivesItsSentenceAgain() {
        assertEquals(SENTENCE, AidaSentence.toSentence(IRI));
        String other = "Cafés sell \"flat whites\", 50% of them.";
        assertEquals(other, AidaSentence.toSentence(AidaSentence.toIri(other).stringValue()));
    }

    @Test
    void sentenceHasToEndWithAFullStop() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> AidaSentence.toIri("Quizzes improve retention"));
        assertTrue(ex.getMessage().contains("full stop"), ex.getMessage());
    }

    @Test
    void sentenceHasNoLineBreakAndNoSpaceAroundIt() {
        assertThrows(IllegalArgumentException.class, () -> AidaSentence.toIri("Quizzes improve\nretention."));
        assertThrows(IllegalArgumentException.class, () -> AidaSentence.toIri(" Quizzes improve retention."));
        assertThrows(IllegalArgumentException.class, () -> AidaSentence.toIri(""));
        assertThrows(IllegalArgumentException.class, () -> AidaSentence.toIri(null));
    }

    @Test
    void onlyAnIriOfTheSchemeHasASentence() {
        assertThrows(IllegalArgumentException.class, () -> AidaSentence.toSentence("https://example.org/Quizzes+improve+retention."));
        assertThrows(IllegalArgumentException.class, () -> AidaSentence.toSentence(AidaPattern.AIDA_URI_PREFIX));
    }

    @Test
    void commandPrintsOneLineForEachSentence() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int failed = new AidaIri(List.of(SENTENCE, "No full stop"), false).run(new PrintStream(out, true), new PrintStream(err, true));
        assertEquals(1, failed);
        assertEquals(IRI + System.lineSeparator(), out.toString());
        assertTrue(err.toString().contains("full stop"), err.toString());
    }

    @Test
    void commandPrintsTheSentenceOfAnIri() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int failed = new AidaIri(List.of(IRI), true).run(new PrintStream(out, true), new PrintStream(new ByteArrayOutputStream(), true));
        assertEquals(0, failed);
        assertEquals(SENTENCE + System.lineSeparator(), out.toString());
    }

}
