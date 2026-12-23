package flaky;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MarkdownReportTest {

    private final MarkdownReport report = new MarkdownReport();

    @Test
    void listsFlakyTestsInATable() {
        assertEquals("""
                # Flaky tests

                Found 1 flaky test in 3 runs.

                | Test | Passed | Failed | Failure rate |
                |------|-------:|-------:|-------------:|
                | A.one | 2 | 1 | 33% |
                """, report.render(List.of(new FlakyTest("A.one", 2, 1)), 3));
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
        String text = report.render(List.of(new FlakyTest("A.sum[1 | 2\n]", 1, 1)), 2);

        assertEquals("| A.sum[1 \\| 2 ] | 1 | 1 | 50% |", text.lines().toList().getLast());
    }
}
