package thaumation.lunar;

/** A quarter turn. */
final class Turn implements Order.Deed {
    private final boolean right;
    private boolean begun;

    Turn(boolean right) {
        this.right = right;
    }

    @Override
    public Object[] go(LunarMind mind) {
        if (!begun) {
            begun = true;
            mind.stance().turn(right);
        }
        mind.stance().hold();
        return mind.stance().isTurned() ? LunarMind.YES : null;
    }
}
