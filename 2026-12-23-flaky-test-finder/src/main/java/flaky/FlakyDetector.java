package flaky;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FlakyDetector {

    /**
     * @param runs the results of each test run
     * @return flaky tests, the most often failing first
     */
    public List<FlakyTest> detect(List<List<TestResult>> runs) {
        Map<String, int[]> counts = new HashMap<>(); // id -> {passed, failed}
        for (List<TestResult> run : runs) {
            for (TestResult result : run) {
                if (result.outcome() == Outcome.SKIPPED) {
                    continue;
                }
                int[] count = counts.computeIfAbsent(result.id(), id -> new int[2]);
                count[result.outcome() == Outcome.PASSED ? 0 : 1]++;
            }
        }

        return counts.entrySet().stream()
                .filter(e -> e.getValue()[0] > 0 && e.getValue()[1] > 0)
                .map(e -> new FlakyTest(e.getKey(), e.getValue()[0], e.getValue()[1]))
                .sorted(Comparator.comparingDouble(FlakyTest::failureRate).reversed()
                        .thenComparing(FlakyTest::id))
                .toList();
    }
}
