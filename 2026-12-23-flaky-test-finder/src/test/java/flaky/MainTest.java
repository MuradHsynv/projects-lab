package flaky;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MainTest {

    @TempDir
    Path dir;

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private int run(Object... args) {
        String[] texts = new String[args.length];
        for (int i = 0; i < args.length; i++) {
            texts[i] = args[i].toString();
        }
        return Main.run(texts, new PrintStream(out), new PrintStream(err));
    }

    private Path report(String name, String body) throws IOException {
        return Files.writeString(dir.resolve(name),
                "<testsuite><testcase classname=\"A\" name=\"one\">" + body + "</testcase></testsuite>");
    }

    @Test
    void printsAReportForTheGivenRuns() throws IOException {
        int code = run(report("run1.xml", ""), report("run2.xml", "<failure/>"));

        assertEquals(0, code);
        assertTrue(out.toString().contains("| A.one | 1 | 1 | 50% |"), out.toString());
    }

    @Test
    void explainsUsageWhenNoRunsAreGiven() {
        assertEquals(2, run());
        assertTrue(err.toString().contains("Usage:"), err.toString());
    }

    @Test
    void reportsAMissingPath() {
        assertEquals(2, run(dir.resolve("missing")));
        assertTrue(err.toString().contains("Path not found: " + dir.resolve("missing")), err.toString());
    }

    @Test
    void rejectsARunWithoutTestResults() throws IOException {
        Path empty = Files.createDirectory(dir.resolve("empty"));

        assertEquals(2, run(empty));
        assertTrue(err.toString().contains("No test results in " + empty), err.toString());
    }
}
