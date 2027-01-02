package thaumation.lunar;

/** One thing that a program has asked of its golem, and waits for. */
record Order(GolemApi from, int run, int id, Deed deed, boolean acts) {
    /** Called on every tick until it returns what the program is told. */
    interface Deed {
        Object[] go(LunarMind mind);
    }

    /** False once the computer that asked has been turned off. */
    boolean isWanted() {
        return from.run() == run;
    }
}
