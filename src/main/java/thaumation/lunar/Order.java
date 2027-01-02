package thaumation.lunar;

/** One thing that a program has asked of its golem, and waits for. */
record Order(GolemApi from, int run, int id, Deed deed, Kind kind) {
    enum Kind {
        /** Done at once, and seals go on. */
        LOOK,
        /** Takes the golem's time, and no vis. */
        TURN,
        /** Costs vis once it is done. */
        WORK
    }

    /** Called on every tick until it returns what the program is told. */
    interface Deed {
        Object[] go(LunarMind mind);
    }

    /** False once the computer that asked has been turned off. */
    boolean isWanted() {
        return from.run() == run;
    }
}
