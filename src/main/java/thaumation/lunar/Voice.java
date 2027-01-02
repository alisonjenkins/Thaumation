package thaumation.lunar;

import dan200.computercraft.api.lua.IComputerSystem;
import dan200.computercraft.api.lua.ILuaAPI;
import dan200.computercraft.api.lua.ILuaCallback;
import dan200.computercraft.api.lua.MethodResult;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;
import thaumation.Thaumation;

/** Something that programs on Lunar Minds can {@code require}. No global goes by its name. */
abstract class Voice implements ILuaAPI {
    /** What is answered at once. */
    interface Answer {
        Object[] give() throws Refusal;
    }

    /** What takes more than a tick. Asked once a tick, on the server's thread, and null until it knows. */
    interface Thought {
        Object[] ponder() throws Refusal;
    }

    private record Pending(int id, Thought thought) {
    }

    private static final int MOST_THOUGHTS = 16;

    final Speaker speaker;
    private final IComputerSystem computer;
    private final String name;
    private final Queue<Pending> thoughts = new ConcurrentLinkedQueue<>();
    private final AtomicInteger asked = new AtomicInteger();

    Voice(IComputerSystem computer, String name) {
        this.computer = computer;
        this.name = name;
        speaker = new Speaker(computer);
    }

    @Override
    public final String[] getNames() {
        return new String[0];
    }

    @Override
    public final String getModuleName() {
        return "thaumation." + name;
    }

    /** On the server's thread, though {@link #shutdown} is not. */
    @Override
    public final void update() {
        for (Iterator<Pending> all = thoughts.iterator(); all.hasNext();) {
            Pending pending = all.next();
            Object[] result;
            try {
                result = pending.thought.ponder();
            } catch (Refusal refusal) {
                result = refusal.told();
            } catch (RuntimeException e) {
                Thaumation.LOG.error("A Lunar Mind could not answer a program", e);
                result = new Refusal("the mind lost its train of thought").told();
            }
            if (result != null) {
                all.remove();
                Object[] event = new Object[result.length + 1];
                event[0] = pending.id;
                System.arraycopy(result, 0, event, 1, result.length);
                computer.queueEvent(event(), event);
            }
        }
    }

    @Override
    public void shutdown() {
        thoughts.clear();
    }

    private String event() {
        return "thaumation_" + name;
    }

    static Object[] tell(Answer answer) {
        try {
            return answer.give();
        } catch (Refusal refusal) {
            return refusal.told();
        }
    }

    /** Lets the program wait until the thought is done. */
    final MethodResult think(Thought thought) {
        return think(thought, answer -> answer);
    }

    /** The answer goes through an event, where nothing that has methods gets through, so {@code last} can still change it. */
    final MethodResult think(Thought thought, UnaryOperator<Object[]> last) {
        if (thoughts.size() >= MOST_THOUGHTS) {
            return MethodResult.of(new Refusal("the mind has too much to think about").told());
        }
        int id = asked.incrementAndGet();
        thoughts.add(new Pending(id, thought));
        return new Waiting(id, last).pull;
    }

    private final class Waiting implements ILuaCallback {
        private final MethodResult pull = MethodResult.pullEvent(event(), this);
        private final int id;

        private final UnaryOperator<Object[]> last;

        private Waiting(int id, UnaryOperator<Object[]> last) {
            this.id = id;
            this.last = last;
        }

        @Override
        public MethodResult resume(Object[] event) {
            return event.length > 1 && event[1] instanceof Number n && n.intValue() == id
                    ? MethodResult.of(last.apply(Arrays.copyOfRange(event, 2, event.length))) : pull;
        }
    }
}
