package flaky;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RunLoaderTest {

    @TempDir
    Path dir;

    private final RunLoader loader = new RunLoader(new JUnitReportParser());

    private static Path report(Path file, String testClass) throws IOException {
        Files.createDirectories(file.getParent());
        return Files.writeString(file,
                "<testsuite><testcase classname=\"" + testClass + "\" name=\"works\"/></testsuite>");
    }

    @Test
    void combinesAllReportsInADirectory() throws IOException {
        report(dir.resolve("module-b/TEST-B.xml"), "B");
        report(dir.resolve("module-a/TEST-A.xml"), "A");
        Files.writeString(dir.resolve("module-a/A.txt"), "not a report");

        assertEquals(List.of(
                new TestResult("A.works", Outcome.PASSED),
                new TestResult("B.works", Outcome.PASSED)
        ), loader.load(dir));
    }

    @Test
    void acceptsASingleReportFile() throws IOException {
        Path file = report(dir.resolve("junit.xml"), "A");

        assertEquals(List.of(new TestResult("A.works", Outcome.PASSED)), loader.load(file));
    }

    @Test
    void failsWhenThePathDoesNotExist() {
        assertThrows(NoSuchFileException.class, () -> loader.load(dir.resolve("missing")));
    }
}
