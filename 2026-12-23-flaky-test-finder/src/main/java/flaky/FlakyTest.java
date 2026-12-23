package flaky;

/** A test that both passed and failed across the analysed runs. */
public record FlakyTest(String id, int passed, int failed) {

    public double failureRate() {
        return (double) failed / (passed + failed);
    }
}
