package flaky;

/** One execution of one test. The id is "ClassName.testName", and the reason is empty unless it failed. */
public record TestResult(String id, Outcome outcome, String reason) {

    public TestResult(String id, Outcome outcome) {
        this(id, outcome, "");
    }
}
