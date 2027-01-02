package thaumation.lunar;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import thaumation.stream.Delivery;
import thaumation.stream.Streams;

/** So many of something, a stack at a time, each asked for once the one before has set out. */
final class Haul {
    private final int amount;
    private final IntFunction<Delivery> leg;
    private final List<Delivery> legs = new ArrayList<>();

    /** @param leg makes a delivery of no more than so many */
    Haul(int amount, IntFunction<Delivery> leg) {
        this.amount = amount;
        this.leg = leg;
    }

    /** Called once a tick. Null until it is over, and then how many arrived, and why not all. */
    Object[] look(Streams streams) throws Refusal {
        int sent = 0;
        int arrived = 0;
        boolean busy = false;
        boolean waits = false;
        String trouble = null;
        for (Delivery delivery : legs) {
            sent += delivery.sent();
            arrived += delivery.arrived();
            busy |= !delivery.isOver();
            waits |= delivery.waits();
            trouble = trouble == null ? delivery.trouble() : trouble;
        }
        if (trouble == null && !waits && sent < amount) {
            Delivery next = leg.apply(amount - sent);
            if (streams.ask(next)) {
                legs.add(next);
            }
            return null;
        }
        if (busy) {
            return null;
        }
        if (arrived == 0 && trouble != null) {
            throw new Refusal(trouble);
        }
        return trouble == null ? new Object[] {arrived} : new Object[] {arrived, trouble};
    }
}
