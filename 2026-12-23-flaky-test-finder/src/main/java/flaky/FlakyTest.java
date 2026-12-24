package flaky;

/** A test that both passed and failed across the analysed runs, with the reason of its last failure. */
public record FlakyTest(String id, int passed, int failed, String lastFailure) {

    public FlakyTest(String id, int passed, int failed) {
        this(id, passed, failed, "");
    }

    public double failureRate() {
        return (double) failed / (passed + failed);
    }
}
