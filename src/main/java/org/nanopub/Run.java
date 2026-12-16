package org.nanopub;

import org.eclipse.rdf4j.common.exception.RDF4JException;
import org.nanopub.extra.index.MakeIndex;
import org.nanopub.extra.security.MakeKeys;
import org.nanopub.extra.security.SignNanopub;
import org.nanopub.extra.server.GetNanopub;
import org.nanopub.extra.server.GetServerInfo;
import org.nanopub.extra.server.NanopubStatus;
import org.nanopub.extra.server.PublishNanopub;
import org.nanopub.extra.services.RunQuery;
import org.nanopub.extra.setting.ShowSetting;
import org.nanopub.fdo.FdoCreate;
import org.nanopub.fdo.ShaclValidator;
import org.nanopub.trusty.FixTrustyNanopub;
import org.nanopub.trusty.MakeTrustyNanopub;

import java.io.IOException;
import java.io.PrintStream;
import java.util.*;

/**
 * Main class for running various nanopub-related commands.
 */
public class Run {

    static String nanopub_java_version;

    private Run() {
    }  // no instances allowed

    /**
     * Main method to run the nanopub commands.
     *
     * @param args the command line arguments, where the first argument is the command to run
     * @throws java.io.IOException                               if an I/O error occurs
     * @throws org.eclipse.rdf4j.common.exception.RDF4JException if an RDF4J error occurs
     */
    public static void main(String[] args) throws IOException, RDF4JException {
        // TODO is this really what we want here, INFO seems better
        System.setProperty("slf4j.internal.verbosity", "WARN");
        configureLogging();
        NanopubImpl.ensureLoaded();
        run(args);
    }

    /**
     * The environment variable that sets the log level of the command line, such as
     * {@code info} or {@code debug}.
     */
    public static final String LOG_LEVEL_ENV = "NANOPUB_LOG_LEVEL";

    // The system property by which SLF4J's simple logger takes the level of this library.
    static final String LOG_LEVEL_PROPERTY = "org.slf4j.simpleLogger.log.org.nanopub";

    // On the command line, only warnings and errors are logged unless more is asked for: a log
    // line about what is going on reads like a problem there, and breaks scripts that take
    // output on standard error as one. Has to run before the first logger is made.
    private static void configureLogging() {
        if (System.getProperty(LOG_LEVEL_PROPERTY) != null) return;
        System.setProperty(LOG_LEVEL_PROPERTY, getLogLevel(System.getenv(LOG_LEVEL_ENV)));
    }

    // The log level for what the environment variable gives: that level, or "warn" if it gives
    // none or one that is not known.
    static String getLogLevel(String given) {
        if (given == null) return "warn";
        String level = given.trim().toLowerCase(Locale.ROOT);
        return Set.of("trace", "debug", "info", "warn", "error", "off").contains(level) ? level : "warn";
    }

    private static List<Class<?>> runnableClasses = new ArrayList<>();
    private static Map<String, Class<?>> runnableClassesByName = new HashMap<>();
    private static Map<String, Class<?>> runnableClassesByShortcut = new HashMap<>();
    private static Map<Class<?>, String> runnableClassNames = new HashMap<>();
    private static Map<Class<?>, String> runnableClassShortcuts = new HashMap<>();

    private static void addRunnableClass(Class<?> c, String shortcut) {
        runnableClasses.add(c);
        runnableClassesByName.put(c.getSimpleName(), c);
        runnableClassNames.put(c, c.getSimpleName());
        if (shortcut != null) {
            runnableClassesByShortcut.put(shortcut, c);
            runnableClassShortcuts.put(c, shortcut);
        }
    }

    static {
        addRunnableClass(CheckNanopub.class, "check");
        addRunnableClass(org.nanopub.templates.CheckTemplateCompliance.class, "check-template");
        addRunnableClass(org.nanopub.templates.FillTemplate.class, "fill");
        addRunnableClass(GetNanopub.class, "get");
        addRunnableClass(PublishNanopub.class, "publish");
        addRunnableClass(SignNanopub.class, "sign");
        addRunnableClass(MakeTrustyNanopub.class, "mktrusty");
        addRunnableClass(FixTrustyNanopub.class, "fix");
        addRunnableClass(NanopubStatus.class, "status");
        addRunnableClass(GetServerInfo.class, "server");
        addRunnableClass(MakeIndex.class, "mkindex");
        addRunnableClass(MakeKeys.class, "mkkeys");
        addRunnableClass(Nanopub2Html.class, "html");
        addRunnableClass(TimestampNow.class, "now");
        addRunnableClass(org.nanopub.op.Run.class, "op");
        addRunnableClass(ShowSetting.class, "setting");
        addRunnableClass(RunQuery.class, "query");
        addRunnableClass(TimestampUpdater.class, "udtime");
        addRunnableClass(StripDown.class, "strip");
        addRunnableClass(ShaclValidator.class, "shacl");
        addRunnableClass(FdoCreate.class, "fdo");
        addRunnableClass(RoCrateImporter.class, "rocrate");
        addRunnableClass(RoHubUpdater.class, "roupdate");
        addRunnableClass(NanopubRetractorCli.class, "retract");
        addRunnableClass(org.nanopub.extra.aida.AidaIri.class, "aida");
    }

    // Writes the version and the list of commands. This is what was asked for, so it goes to
    // standard output, as the usage text of a command does.
    static void printCommands(PrintStream out) {
        if (nanopub_java_version == null) {
            nanopub_java_version = ResourceBundle.getBundle("nanopub-java").getString("nanopub-java.version");
        }
        out.println("Nanopub-java version: " + nanopub_java_version);
        out.println("Available commands:");
        for (Class<?> c : runnableClasses) {
            String s = runnableClassShortcuts.get(c);
            String n = runnableClassNames.get(c);
            if (s == null) {
                out.println("- " + n);
            } else {
                out.println("- " + s + " / " + n);
            }
        }
    }

    /**
     * Runs the specified command with the given arguments.
     *
     * @param command the command to run, where the first element is the command name
     * @throws java.io.IOException                               if an I/O error occurs
     * @throws org.eclipse.rdf4j.common.exception.RDF4JException if an RDF4J error occurs
     */
    public static void run(String[] command) throws IOException, RDF4JException {
        nanopub_java_version = ResourceBundle.getBundle("nanopub-java").getString("nanopub-java.version");
        if (command.length == 0) {
            System.err.println("ERROR: missing command");
            System.err.println("Use 'help' to show all available commands.");
            System.err.println("nanopub-java version: " + nanopub_java_version);
            System.exit(1);
        }
        String cmd = command[0];
        String[] cmdArgs = Arrays.copyOfRange(command, 1, command.length);
        Class<?> runClass = runnableClassesByName.get(cmd);
        if (runClass == null) {
            runClass = runnableClassesByShortcut.get(cmd);
        }
        if (runClass != null) {
            CliRunner.setProgramName("np " + cmd);
            try {
                runClass.getMethod("main", String[].class).invoke(runClass, (Object) cmdArgs);
            } catch (Exception ex) {
                System.err.println("Internal error: " + ex.getMessage());
                ex.printStackTrace();
                System.exit(1);
            }
        } else if (cmd.equals("help") || cmd.equals("--help")) {
            printCommands(System.out);
            System.exit(0);
        } else {
            System.err.println("ERROR. Unrecognized command: " + cmd);
            System.err.println("Use 'help' to show all available commands.");
            System.exit(1);
        }
    }

}
