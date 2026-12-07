package org.nanopub;

import com.beust.jcommander.JCommander;
import com.beust.jcommander.ParameterException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.function.IntConsumer;

/**
 * Abstract class for command-line interface (CLI) runners.
 */
public abstract class CliRunner {

    private static final Logger logger = LoggerFactory.getLogger(CliRunner.class);

    // The name the usage text gives the command, as it was typed; set by the dispatcher.
    private static String programName;

    // How a command ends after printing its usage text; replaced in tests.
    static IntConsumer exitHandler = System::exit;

    /**
     * The JCommander instance that handles command-line arguments.
     */
    private JCommander jc;

    @com.beust.jcommander.Parameter(names = "--help", description = "Show this usage text and exit", help = true)
    private boolean help;

    /**
     * Sets the name that the usage text gives the command, such as {@code np fill}. Without one,
     * the usage text does not name the command.
     *
     * @param name the name of the command as it is typed, or null for none
     */
    public static void setProgramName(String name) {
        programName = name;
    }

    /**
     * Initializes the JCommander instance with the given object and command-line arguments.
     * With {@code --help} among the arguments, the usage text is printed to standard output and
     * the program ends with exit status 0; no other argument is looked at then.
     *
     * @param obj  the object to be initialized
     * @param args the command-line arguments
     * @param <T>  the type of the object
     * @return the initialized object
     */
    public static <T extends CliRunner> T initJc(T obj, String[] args) {
        JCommander jc = new JCommander(obj);
        if (programName != null) jc.setProgramName(programName);
        ((CliRunner) obj).setJc(jc);
        try {
            jc.parse(args);
        } catch (ParameterException ex) {
            String arguments = "args = " + Arrays.toString(args);
            logOrSysout(logger, arguments);
            jc.usage();
            throw ex;
        }
        if (((CliRunner) obj).help) {
            jc.usage();
            exitHandler.accept(0);
        }
        return obj;
    }

    /**
     * Depending on the logger-LEVEL of log (if &gt;= DEBUG), we forward the logMsg to SysOut or DEBUG logger.
     * <p>
     * This is intended for CLI progress output only. Library code must not use it, since writing to
     * standard output cannot be suppressed or redirected by an embedding application; log through a
     * {@link Logger} directly instead.
     *
     * @param log    the Logger instance
     * @param logMsg the message to log
     */
    protected static void logOrSysout(Logger log, String logMsg) {
        if (log.isDebugEnabled()) {
            log.debug(logMsg);
        } else {
            System.out.println(logMsg);
        }
    }

    /**
     * Returns the initialized JCommander instance.
     *
     * @return the JCommander instance
     */
    public JCommander getJc() {
        return jc;
    }

    /**
     * Sets the JCommander instance.
     *
     * @param jc the JCommander instance to set
     */
    private void setJc(JCommander jc) {
        this.jc = jc;
    }

}
