package perf.galaxy.test;

public final class TestRunner {
    private int passed;
    private int failed;

    public void run(String name, Runnable test) {
        try {
            test.run();
            passed++;
            System.out.println("PASS " + name);
        } catch (Throwable failure) {
            failed++;
            System.out.println("FAIL " + name + ": " + failure);
            failure.printStackTrace(System.out);
        }
    }

    public int finish() {
        System.out.println("TESTS passed=" + passed + " failed=" + failed);
        return failed == 0 ? 0 : 1;
    }
}
