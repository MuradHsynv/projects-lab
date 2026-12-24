package flaky;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Main {

    private static final int OK = 0;
    private static final int FLAKY_FOUND = 1;
    private static final int BAD_INPUT = 2;

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        boolean failOnFlaky = false;
        List<String> paths = new ArrayList<>();
        for (String arg : args) {
            if (arg.equals("--fail-on-flaky")) {
                failOnFlaky = true;
            } else if (arg.startsWith("--")) {
                err.println("Unknown option: " + arg);
                return BAD_INPUT;
            } else {
                paths.add(arg);
            }
        }
        if (paths.isEmpty()) {
            err.println("Usage: java -jar flaky-test-finder.jar [--fail-on-flaky] <run> <run> ...");
            err.println("Each run is a JUnit XML report or a directory of reports.");
            return BAD_INPUT;
        }

        RunLoader loader = new RunLoader(new JUnitReportParser());
        List<List<TestResult>> runs = new ArrayList<>();
        try {
            for (String path : paths) {
                List<TestResult> results = loader.load(Path.of(path));
                if (results.isEmpty()) {
                    // A wrong path would otherwise look like a run without flaky tests
                    err.println("No test results in " + path);
                    return BAD_INPUT;
                }
                runs.add(results);
            }
        } catch (NoSuchFileException e) {
            err.println("Path not found: " + e.getFile());
            return BAD_INPUT;
        } catch (IOException e) {
            err.println(e.getMessage());
            return BAD_INPUT;
        }

        if (runs.size() == 1) {
            err.println("Only one run given. Pass several runs of the same tests to find flaky ones.");
        }
        List<FlakyTest> flakyTests = new FlakyDetector().detect(runs);
        out.print(new MarkdownReport().render(flakyTests, runs.size()));
        return failOnFlaky && !flakyTests.isEmpty() ? FLAKY_FOUND : OK;
    }
}
