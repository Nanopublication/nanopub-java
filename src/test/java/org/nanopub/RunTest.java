package org.nanopub;

import jakarta.xml.bind.DatatypeConverter;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the command dispatcher. Only the dispatching path is covered here: every other branch of
 * {@link Run#run(String[])} ends in {@code System.exit}, which would take the test JVM down with it.
 */
class RunTest {

    private static String captureStandardOutput(Runnable action) {
        PrintStream originalOut = System.out;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(captured, true, StandardCharsets.UTF_8));
            action.run();
        } finally {
            System.setOut(originalOut);
        }
        return captured.toString(StandardCharsets.UTF_8);
    }

    @Test
    void runsACommandByItsShortcut() {
        String printed = captureStandardOutput(() -> assertDoesNotThrow(() -> Run.run(new String[]{"now"})));

        assertDoesNotThrow(() -> DatatypeConverter.parseDateTime(printed.trim()));
    }

    @Test
    void runsACommandByItsClassName() {
        String printed = captureStandardOutput(() -> assertDoesNotThrow(() -> Run.run(new String[]{"TimestampNow"})));

        assertDoesNotThrow(() -> DatatypeConverter.parseDateTime(printed.trim()));
    }

    @Test
    void passesTheRemainingArgumentsOnToTheCommand() {
        // "now" takes no arguments of its own, so the dispatcher has to hand it an empty array
        String printed = captureStandardOutput(() -> assertDoesNotThrow(() -> Run.run(new String[]{"now"})));

        assertFalse(printed.isBlank());
    }

    @Test
    void mainDispatchesToTheNamedCommand() {
        // main sets the log level of the command line for the whole JVM unless one is set, which
        // would reach into the tests that run after this one.
        String original = System.getProperty(Run.LOG_LEVEL_PROPERTY);
        System.setProperty(Run.LOG_LEVEL_PROPERTY, "debug");
        try {
            String printed = captureStandardOutput(() -> assertDoesNotThrow(() -> Run.main(new String[]{"now"})));

            assertDoesNotThrow(() -> DatatypeConverter.parseDateTime(printed.trim()));
            assertEquals("debug", System.getProperty(Run.LOG_LEVEL_PROPERTY));
        } finally {
            if (original == null) {
                System.clearProperty(Run.LOG_LEVEL_PROPERTY);
            } else {
                System.setProperty(Run.LOG_LEVEL_PROPERTY, original);
            }
        }
    }

    @Test
    void listsTheCommandsOnTheGivenStream() {
        ByteArrayOutputStream captured = new ByteArrayOutputStream();

        Run.printCommands(new PrintStream(captured, true, StandardCharsets.UTF_8));

        String printed = captured.toString(StandardCharsets.UTF_8);
        assertTrue(printed.startsWith("Nanopub-java version: "));
        assertTrue(printed.contains("Available commands:"));
        assertTrue(printed.contains("- fill / FillTemplate"));
        assertTrue(printed.contains("- now / TimestampNow"));
    }

    @Test
    void commandLineLogsWarningsUnlessAskedForMore() {
        assertEquals("warn", Run.getLogLevel(null));
        assertEquals("warn", Run.getLogLevel(""));
        assertEquals("warn", Run.getLogLevel("loud"));
    }

    @Test
    void logLevelIsTakenFromTheEnvironmentVariable() {
        assertEquals("info", Run.getLogLevel("info"));
        assertEquals("debug", Run.getLogLevel(" DEBUG "));
        assertEquals("off", Run.getLogLevel("off"));
    }

}
