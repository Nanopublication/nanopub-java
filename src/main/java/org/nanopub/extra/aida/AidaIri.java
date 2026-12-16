package org.nanopub.extra.aida;

import com.beust.jcommander.ParameterException;
import org.nanopub.CliRunner;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Command-line tool that prints the IRI that the AIDA scheme gives a sentence, or the sentence
 * of such an IRI.
 */
public class AidaIri extends CliRunner {

    @com.beust.jcommander.Parameter(description = "sentences, or with -d their IRIs", required = true)
    private List<String> given = new ArrayList<>();

    @com.beust.jcommander.Parameter(names = "-d", description = "Print the sentence of each given AIDA IRI instead")
    private boolean decode = false;

    /**
     * Runs the tool.
     *
     * @param args the sentences or IRIs, and options
     */
    public static void main(String[] args) {
        try {
            AidaIri obj = CliRunner.initJc(new AidaIri(), args);
            if (obj.run(System.out, System.err) > 0) System.exit(1);
        } catch (ParameterException ex) {
            System.exit(1);
        }
    }

    /**
     * Creates the tool without arguments, for {@link #main(String[])}.
     */
    public AidaIri() {
    }

    /**
     * Creates the tool for the given sentences or IRIs.
     *
     * @param given  the sentences, or the IRIs if they are to be decoded
     * @param decode whether IRIs are given, and their sentences are printed
     */
    public AidaIri(List<String> given, boolean decode) {
        this.given = new ArrayList<>(given);
        this.decode = decode;
    }

    /**
     * Prints one line for each given sentence or IRI.
     *
     * @param out where the IRIs or sentences are written to
     * @param err where the problems are written to
     * @return the number of sentences or IRIs that nothing could be printed for
     */
    public int run(PrintStream out, PrintStream err) {
        int failed = 0;
        for (String one : given) {
            try {
                out.println(decode ? AidaSentence.toSentence(one) : AidaSentence.toIri(one).stringValue());
            } catch (IllegalArgumentException ex) {
                failed++;
                err.println(ex.getMessage());
            }
        }
        return failed;
    }

}
