package thaumation.lunar;

/**
 * So many ticks, and no less time than those should take. Computers start and run at their own pace, which a server that
 * lags or hurries does not share.
 */
final class Patience {
    private static final long TICK_NANOS = 50_000_000;

    private final int ticks;
    private int passed;
    private long since;

    Patience(int ticks) {
        this.ticks = ticks;
        renew();
    }

    void renew() {
        passed = 0;
        since = System.nanoTime();
    }

    /** Called once a tick. */
    boolean runsOut() {
        return ++passed > ticks && System.nanoTime() - since > ticks * TICK_NANOS;
    }
}
