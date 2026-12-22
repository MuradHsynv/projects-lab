package flaky;

/** One execution of one test. The id is "ClassName.testName". */
public record TestResult(String id, Outcome outcome) {
}
