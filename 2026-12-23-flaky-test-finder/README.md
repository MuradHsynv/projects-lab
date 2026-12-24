# Flaky test finder

A command-line tool that reads JUnit XML reports from several runs of the same tests and lists the flaky ones: tests that both passed and failed. Tests that fail every time are left out, because those are real failures.

It works with any tool that writes JUnit XML, such as Maven Surefire, Gradle or Playwright.

## Run it

You need Java 21 and Maven.

```bash
mvn package
java -jar target/flaky-test-finder.jar samples/run-1 samples/run-2 samples/run-3
```

Each argument is one run: a report file, or a directory that is searched for `.xml` reports.

Output for the sample reports:

```markdown
# Flaky tests

Found 2 flaky tests in 3 runs.

| Test | Passed | Failed | Failure rate | Last failure |
|------|-------:|-------:|-------------:|--------------|
| shop.CheckoutTest.paysByCard | 1 | 2 | 67% | timed out after 5 s |
| shop.CheckoutTest.appliesDiscount | 3 | 1 | 25% | connection reset |
```

`rejectsExpiredCard` fails in all three sample runs, so it isn't listed. `appliesDiscount` failed once and passed when Surefire reran it, which counts as one failure and one pass.

## Use it in CI

Add `--fail-on-flaky` to fail the build when a flaky test is found.

| Exit code | Meaning |
|----------:|---------|
| 0 | Report printed |
| 1 | Flaky tests found, with `--fail-on-flaky` |
| 2 | Wrong arguments, or a run that can't be read |

The report is Markdown, so in GitHub Actions it can go straight to the job summary:

```bash
java -jar flaky-test-finder.jar run-1 run-2 >> "$GITHUB_STEP_SUMMARY"
```

## How it works

| Class | Job |
|-------|-----|
| `JUnitReportParser` | Reads one XML report. It refuses DTDs, which blocks external entity attacks. |
| `RunLoader` | Collects all the reports of one run |
| `FlakyDetector` | Counts passes and failures per test, ignoring skipped tests |
| `MarkdownReport` | Prints the table, highest failure rate first |
