package flaky;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JUnitReportParserTest {

    @TempDir
    Path dir;

    private final JUnitReportParser parser = new JUnitReportParser();

    private Path report(String xml) throws IOException {
        return Files.writeString(dir.resolve("report.xml"), xml);
    }

    @Test
    void readsEveryOutcome() throws IOException {
        Path file = report("""
                <testsuite name="LoginTest">
                  <testcase classname="LoginTest" name="passes"/>
                  <testcase classname="LoginTest" name="fails"><failure message="boom"/></testcase>
                  <testcase classname="LoginTest" name="errors"><error message="npe"/></testcase>
                  <testcase classname="LoginTest" name="skips"><skipped/></testcase>
                </testsuite>
                """);

        assertEquals(List.of(
                new TestResult("LoginTest.passes", Outcome.PASSED),
                new TestResult("LoginTest.fails", Outcome.FAILED, "boom"),
                new TestResult("LoginTest.errors", Outcome.FAILED, "npe"),
                new TestResult("LoginTest.skips", Outcome.SKIPPED)
        ), parser.parse(file));
    }

    @Test
    void countsSurefireRerunAsFailedAndPassed() throws IOException {
        Path file = report("""
                <testsuite>
                  <testcase classname="CartTest" name="adds"><flakyFailure message="timeout"/></testcase>
                </testsuite>
                """);

        assertEquals(List.of(
                new TestResult("CartTest.adds", Outcome.FAILED, "timeout"),
                new TestResult("CartTest.adds", Outcome.PASSED)
        ), parser.parse(file));
    }

    @Test
    void readsTheReasonFromTheTextWhenThereIsNoMessage() throws IOException {
        Path file = report("""
                <testsuite>
                  <testcase classname="A" name="one"><failure>
                    java.net.SocketTimeoutException: Read timed out
                        at A.one(A.java:10)
                  </failure></testcase>
                </testsuite>
                """);

        assertEquals("java.net.SocketTimeoutException: Read timed out", parser.parse(file).getFirst().reason());
    }

    @Test
    void rejectsDoctypeToBlockExternalEntities() throws IOException {
        Path file = report("""
                <!DOCTYPE testsuite [<!ENTITY x SYSTEM "file:///etc/passwd">]>
                <testsuite><testcase classname="A" name="&x;"/></testsuite>
                """);

        assertThrows(IOException.class, () -> parser.parse(file));
    }

    @Test
    void usesSuiteNameWhenClassNameIsMissing() throws IOException {
        Path file = report("""
                <testsuites>
                  <testsuite name="login"><testcase name="works"/></testsuite>
                  <testsuite name="cart"><testcase name="works"/></testsuite>
                  <testsuite><testcase name="works"/></testsuite>
                </testsuites>
                """);

        assertEquals(List.of(
                new TestResult("login.works", Outcome.PASSED),
                new TestResult("cart.works", Outcome.PASSED),
                new TestResult("works", Outcome.PASSED)
        ), parser.parse(file));
    }
}
