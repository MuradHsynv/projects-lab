package flaky;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Loads one test run, given as a report file or a directory of reports. */
public class RunLoader {

    private final JUnitReportParser parser;

    public RunLoader(JUnitReportParser parser) {
        this.parser = parser;
    }

    public List<TestResult> load(Path run) throws IOException {
        List<Path> reports;
        try (Stream<Path> files = Files.walk(run)) {
            reports = files.filter(Files::isRegularFile)
                    .filter(file -> file.getFileName().toString().endsWith(".xml"))
                    .sorted()
                    .toList();
        }

        List<TestResult> results = new ArrayList<>();
        for (Path report : reports) {
            results.addAll(parser.parse(report));
        }
        return results;
    }
}
