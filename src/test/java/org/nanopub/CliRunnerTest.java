package org.nanopub;

import com.beust.jcommander.Parameter;
import com.beust.jcommander.ParameterException;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CliRunnerTest {

    /**
     * A minimal runner, so that the argument handling can be exercised without pulling in one of
     * the real command-line tools.
     */
    private static class TestRunner extends CliRunner {

        @Parameter(names = "-x", description = "some value")
        private String value;

    }

    @Test
    void initJcParsesTheArguments() {
        TestRunner runner = CliRunner.initJc(new TestRunner(), new String[]{"-x", "hello"});

        assertEquals("hello", runner.value);
        assertNotNull(runner.getJc());
    }

    @Test
    void initJcRejectsUnknownArguments() {
        assertThrows(ParameterException.class,
                () -> CliRunner.initJc(new TestRunner(), new String[]{"-unknown"}));
    }

    /**
     * A runner that cannot run without an argument, as most of the real ones.
     */
    private static class RequiringRunner extends CliRunner {

        @Parameter(description = "input-files", required = true)
        private List<String> files = new ArrayList<>();

    }

    // Runs initJc with the exit of --help caught, and returns what was printed to standard
    // output, followed by the exit statuses asked for.
    private static String initJcCapturingHelp(CliRunner runner, List<Integer> exits, String... args) {
        IntConsumer originalExit = CliRunner.exitHandler;
        PrintStream originalOut = System.out;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        try {
            CliRunner.exitHandler = exits::add;
            System.setOut(new PrintStream(captured, true, StandardCharsets.UTF_8));
            CliRunner.initJc(runner, args);
        } finally {
            System.setOut(originalOut);
            CliRunner.exitHandler = originalExit;
        }
        return captured.toString(StandardCharsets.UTF_8);
    }

    @Test
    void helpPrintsTheUsageAndExitsWithZero() {
        List<Integer> exits = new ArrayList<>();

        String printed = initJcCapturingHelp(new TestRunner(), exits, "--help");

        assertEquals(List.of(0), exits);
        assertTrue(printed.contains("Usage:"), printed);
        assertTrue(printed.contains("-x"), printed);
        assertTrue(printed.contains("--help"), printed);
    }

    @Test
    void helpIsNotTakenAsAnArgument() {
        List<Integer> exits = new ArrayList<>();
        RequiringRunner runner = new RequiringRunner();

        initJcCapturingHelp(runner, exits, "--help");

        assertEquals(List.of(0), exits);
        assertTrue(runner.files.isEmpty());
    }

    @Test
    void helpDoesNotAskForRequiredArguments() {
        List<Integer> exits = new ArrayList<>();

        String printed = assertDoesNotThrow(() -> initJcCapturingHelp(new RequiringRunner(), exits, "--help"));

        assertEquals(List.of(0), exits);
        assertTrue(printed.contains("input-files"), printed);
    }

    @Test
    void noExitWithoutHelp() {
        List<Integer> exits = new ArrayList<>();

        initJcCapturingHelp(new TestRunner(), exits, "-x", "hello");

        assertTrue(exits.isEmpty());
    }

    @Test
    void usageNamesTheCommandAsSet() {
        List<Integer> exits = new ArrayList<>();
        String printed;
        try {
            CliRunner.setProgramName("np example");
            printed = initJcCapturingHelp(new TestRunner(), exits, "--help");
        } finally {
            CliRunner.setProgramName(null);
        }

        assertTrue(printed.contains("Usage: np example"), printed);
    }

    @Test
    void logOrSysoutLogsWhenDebugIsEnabled() {
        Logger logger = mock(Logger.class);
        when(logger.isDebugEnabled()).thenReturn(true);

        CliRunner.logOrSysout(logger, "a message");

        verify(logger).debug("a message");
    }

    @Test
    void logOrSysoutFallsBackToStandardOutput() {
        Logger logger = mock(Logger.class);
        when(logger.isDebugEnabled()).thenReturn(false);

        CliRunner.logOrSysout(logger, "a message");

        verify(logger, never()).debug(anyString());
    }

}
