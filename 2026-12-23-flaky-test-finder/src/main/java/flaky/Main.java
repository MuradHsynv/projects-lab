package flaky;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Main {

    private static final int OK = 0;
    private static final int BAD_INPUT = 2;

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length == 0) {
            err.println("Usage: java -jar flaky-test-finder.jar <run> <run> ...");
            err.println("Each run is a JUnit XML report or a directory of reports.");
            return BAD_INPUT;
        }

        RunLoader loader = new RunLoader(new JUnitReportParser());
        List<List<TestResult>> runs = new ArrayList<>();
        try {
            for (String arg : args) {
                List<TestResult> results = loader.load(Path.of(arg));
                if (results.isEmpty()) {
                    // A wrong path would otherwise look like a run without flaky tests
                    err.println("No test results in " + arg);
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

        out.print(new MarkdownReport().render(new FlakyDetector().detect(runs), runs.size()));
        return OK;
    }
}
