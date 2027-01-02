package thaumation.lunar;

/** Why something that a program asked for does not happen. The program gets nil and these words. */
final class Refusal extends Exception {
    private final transient Object more;

    Refusal(String why) {
        this(why, null);
    }

    /** With something for the program to read besides the words. */
    Refusal(String why, Object more) {
        super(why, null, false, false);
        this.more = more;
    }

    Object[] told() {
        return more == null ? new Object[] {null, getMessage()} : new Object[] {null, getMessage(), more};
    }
}
