package flaky;

import org.junit.jupiter.api.Test;

import java.util.List;

import static flaky.Outcome.FAILED;
import static flaky.Outcome.PASSED;
import static flaky.Outcome.SKIPPED;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FlakyDetectorTest {

    private final FlakyDetector detector = new FlakyDetector();

    private static TestResult result(String id, Outcome outcome) {
        return new TestResult(id, outcome);
    }

    @Test
    void reportsTestsThatBothPassedAndFailed() {
        var firstRun = List.of(result("A.one", PASSED), result("A.two", FAILED), result("A.three", PASSED));
        var secondRun = List.of(result("A.one", FAILED), result("A.two", FAILED), result("A.three", PASSED));

        assertEquals(List.of(new FlakyTest("A.one", 1, 1)), detector.detect(List.of(firstRun, secondRun)));
    }

    @Test
    void keepsTheReasonOfTheLastFailure() {
        var runs = List.of(
                List.of(new TestResult("A.one", FAILED, "timeout")),
                List.of(new TestResult("A.one", FAILED, "connection reset")),
                List.of(result("A.one", PASSED)));

        assertEquals(List.of(new FlakyTest("A.one", 1, 2, "connection reset")), detector.detect(runs));
    }

    @Test
    void ignoresSkippedExecutions() {
        var firstRun = List.of(result("A.one", PASSED));
        var secondRun = List.of(result("A.one", SKIPPED));

        assertEquals(List.of(), detector.detect(List.of(firstRun, secondRun)));
    }

    @Test
    void listsHighestFailureRateFirstThenById() {
        var runs = List.of(
                List.of(result("B.rare", FAILED), result("B.often", FAILED), result("A.often", FAILED)),
                List.of(result("B.rare", PASSED), result("B.often", FAILED), result("A.often", FAILED)),
                List.of(result("B.rare", PASSED), result("B.often", PASSED), result("A.often", PASSED)));

        assertEquals(List.of("A.often", "B.often", "B.rare"),
                detector.detect(runs).stream().map(FlakyTest::id).toList());
    }
}
