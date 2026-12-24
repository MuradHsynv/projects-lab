package flaky;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarkdownReportTest {

    private final MarkdownReport report = new MarkdownReport();

    @Test
    void listsFlakyTestsInATable() {
        assertEquals("""
                # Flaky tests

                Found 1 flaky test in 3 runs.

                | Test | Passed | Failed | Failure rate | Last failure |
                |------|-------:|-------:|-------------:|--------------|
                | A.one | 2 | 1 | 33% | timed out |
                """, report.render(List.of(new FlakyTest("A.one", 2, 1, "timed out")), 3));
    }

    @Test
    void saysSoWhenNothingIsFlaky() {
        assertEquals("""
                # Flaky tests

                No flaky tests found in 2 runs.
                """, report.render(List.of(), 2));
    }

    @Test
    void escapesCharactersThatWouldBreakTheTable() {
        String text = report.render(List.of(new FlakyTest("A.sum[1 | 2\n]", 1, 1, "a | b")), 2);

        assertEquals("| A.sum[1 \\| 2 ] | 1 | 1 | 50% | a \\| b |", text.lines().toList().getLast());
    }

    @Test
    void shortensLongReasons() {
        String text = report.render(List.of(new FlakyTest("A.one", 1, 1, "x".repeat(200))), 2);

        assertTrue(text.contains("| " + "x".repeat(99) + "… |"), text);
    }
}
