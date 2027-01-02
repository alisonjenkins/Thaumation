package thaumation.lunar;

/** One step, to the middle of the next block. */
final class Stride implements Order.Deed {
    /** Several times what the slowest golem needs. */
    private static final int PATIENCE = 60;

    private final Way way;
    private int ticks;

    Stride(Way way) {
        this.way = way;
    }

    @Override
    public Object[] go(LunarMind mind) {
        Stance stance = mind.stance();
        if (ticks++ == 0) {
            String trouble = stance.setOut(way);
            if (trouble != null) {
                return LunarMind.no(trouble);
            }
        }
        if (stance.walk()) {
            return LunarMind.YES;
        }
        if (ticks > PATIENCE) {
            stance.giveUp();
            return LunarMind.no("The golem could not get there");
        }
        return null;
    }
}
