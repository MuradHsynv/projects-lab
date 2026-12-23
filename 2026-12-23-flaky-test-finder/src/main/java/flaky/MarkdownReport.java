package flaky;

import java.util.List;

/** Renders flaky tests as Markdown, ready for a pull request comment or a CI job summary. */
public class MarkdownReport {

    public String render(List<FlakyTest> tests, int runs) {
        String inRuns = " in " + count(runs, "run") + ".\n";
        StringBuilder text = new StringBuilder("# Flaky tests\n\n");
        if (tests.isEmpty()) {
            return text.append("No flaky tests found").append(inRuns).toString();
        }

        text.append("Found ").append(count(tests.size(), "flaky test")).append(inRuns);
        text.append("\n| Test | Passed | Failed | Failure rate |\n");
        text.append("|------|-------:|-------:|-------------:|\n");
        for (FlakyTest test : tests) {
            text.append("| ").append(escape(test.id()))
                    .append(" | ").append(test.passed())
                    .append(" | ").append(test.failed())
                    .append(" | ").append(Math.round(test.failureRate() * 100)).append("% |\n");
        }
        return text.toString();
    }

    private static String count(int number, String noun) {
        return number + " " + noun + (number == 1 ? "" : "s");
    }

    /** Parameterized test names can contain pipes and line breaks, which would break the table. */
    private static String escape(String id) {
        return id.replaceAll("\\R", " ").replace("|", "\\|");
    }
}
