package thaumation.lunar;

import com.leclowndu93150.thaumaturge.api.golems.IGolemAPI;
import com.leclowndu93150.thaumaturge.api.golems.IGolemHands;
import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.component.ComputerComponent;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import thaumation.Thaumation;
import thaumation.golem.LunarHead;
import thaumation.golem.LunarHolders;
import thaumation.golem.LunarMemory;
import thaumation.golem.Pace;

/** The mind of one golem while it is in the world: its computer, what that has asked for, and whether it has the golem in hand. */
public final class LunarMind {
    static final ComputerComponent<LunarMind> COMPONENT = ComputerComponent.create(Thaumation.ID, "lunar_mind");
    static final Object[] YES = {true};

    private static final int MOST_ORDERS = 16;
    /** How long a cursor must blink before the program counts as over. */
    private static final int PROMPT_TICKS = 10;
    /** How long a program waits for a golem that cannot move, as on a fetter that has power. */
    private static final int HELD_FAST_TICKS = 100;
    /** How long seals wait for a program that starts, so that it begins where the golem was left. */
    private static final int WAKING_TICKS = 100;
    /** How long a computer must be off before seals may have the golem. One that starts again is off for a moment too. */
    private static final int NAP_TICKS = 20;
    private static final double REACH_SQUARED = 8 * 8;

    private final IGolemAPI golem;
    private final Mob body;
    private final Stance stance;
    private final GolemWork work;
    private final MindGoal goal = new MindGoal(this);
    private final Queue<Order> orders = new ConcurrentLinkedQueue<>();
    private final AtomicInteger waiting = new AtomicInteger();

    private GolemComputer computer;
    private Order current;
    private volatile boolean fellAsleep;
    private boolean commands;
    private WrappedGoal seat;
    private boolean acted;
    private boolean begun;
    private int atPrompt;
    /** Whether the program has made the golem do something, or is over, since the computer was turned on. */
    private boolean heard;
    private final Patience waking = new Patience(WAKING_TICKS);
    private final Patience nap = new Patience(NAP_TICKS);
    private int heldFast;
    private int pause;

    LunarMind(IGolemAPI golem, Mob body) {
        this.golem = golem;
        this.body = body;
        stance = new Stance(golem, body);
        work = new GolemWork(golem, body, stance);
    }

    static Object[] no(String why) {
        return new Object[] {false, why};
    }

    Stance stance() {
        return stance;
    }

    GolemWork work() {
        return work;
    }

    IGolemHands hands() {
        return golem.hands();
    }

    Mob body() {
        return body;
    }

    /** Whether the golem is in the world and still does this because a program waits for it. */
    boolean isAt(Order.Deed deed) {
        return body.isAlive() && !body.isRemoved() && current != null && current.deed() == deed && current.isWanted();
    }

    /** Whether a program has the golem in hand, and seals have to wait. */
    public boolean commands() {
        return commands;
    }

    public boolean isOn() {
        return computer != null && computer.isOn();
    }

    /** Called by programs, on ComputerCraft's own threads. */
    boolean ask(Order order) {
        if (waiting.incrementAndGet() > MOST_ORDERS) {
            waiting.decrementAndGet();
            return false;
        }
        orders.add(order);
        return true;
    }

    /** Returns false when the golem has lost its Lunar Mind. */
    boolean tick() {
        if (!LunarHead.isWornBy(golem) || !body.isAlive()) {
            return false;
        }
        ServerLevel level = (ServerLevel) body.level();
        if (!level.isPositionEntityTicking(body.blockPosition())) {
            return true;
        }
        if (computer == null || !computer.isThere()) {
            computer = new GolemComputer(level, body.blockPosition(), recall(level), this);
        }
        computer.keepAlive(level, body.blockPosition());
        remember();
        lookAround();
        takeOrLeave();
        showPace();
        keepGoal();
        if (acted || current == null) {
            heldFast = 0;
        } else if (++heldFast > HELD_FAST_TICKS) {
            heldFast = 0;
            stance.settle();
            answer(no("Something holds the golem fast"));
        }
        acted = false;
        return true;
    }

    /**
     * Thaumaturge throws all goals of a golem away and begins anew when its build changes or a bell calls it. One that
     * ran is not told, and would keep the golem's legs from every other goal for good.
     */
    private void keepGoal() {
        if (seat != null && !body.goalSelector.getAvailableGoals().contains(seat)) {
            if (seat.isRunning()) {
                seat.stop();
            }
            seat = null;
        }
        if (seat == null && commands) {
            body.goalSelector.addGoal(MindGoal.PRIORITY, goal);
            seat = body.goalSelector.getAvailableGoals().stream().filter(g -> g.getGoal() == goal).findFirst().orElseThrow();
        }
    }

    private LunarMemory recall(ServerLevel level) {
        LunarMemory memory = LunarHead.memory(body);
        LunarHolders holders = LunarHolders.of(level.getServer());
        if (memory.isNone() || !holders.take(memory.number(), body.getUUID())) {
            memory = new LunarMemory(ComputerCraftAPI.createUniqueNumberedSaveDir(level.getServer(), "computer"),
                    memory.label(), false);
            holders.take(memory.number(), body.getUUID());
            body.setData(LunarHead.MEMORY.get(), memory);
        }
        return memory;
    }

    /** Called on ComputerCraft's own threads. A program can end its computer between two ticks. */
    void fellAsleep() {
        fellAsleep = true;
    }

    private void remember() {
        LunarMemory old = LunarHead.memory(body);
        boolean asleep = !computer.isOn() && (fellAsleep || old.asleep());
        LunarMemory now = new LunarMemory(old.number(), computer.label(), asleep);
        if (!now.equals(old)) {
            body.setData(LunarHead.MEMORY.get(), now);
        }
    }

    /** Takes the next order, and answers at once those that only look. */
    private void lookAround() {
        if (current != null && !current.isWanted()) {
            drop();
        }
        while (current == null && (current = orders.poll()) != null) {
            if (!current.isWanted()) {
                drop();
            } else if (current.kind() == Order.Kind.LOOK) {
                answer(current.deed().go(this));
            }
        }
    }

    /**
     * A program has the golem from the first thing it makes it do until it ends, which shows as a cursor that waits for
     * typing. One that has just started has it for a while in any case.
     */
    private void takeOrLeave() {
        if (current == null && LunarHead.memory(body).asleep()) {
            atPrompt = 0;
            heard = false;
            waking.renew();
            commands = commands && !nap.runsOut();
            return;
        }
        nap.renew();
        if (current != null) {
            atPrompt = 0;
            heard = true;
            commands = true;
        } else if (computer.isOn() && computer.waitsForTyping()) {
            if (++atPrompt > PROMPT_TICKS) {
                heard = true;
                commands = false;
            }
        } else {
            atPrompt = 0;
            commands = heard ? commands && computer.isOn() : !waking.runsOut();
        }
    }

    private void showPace() {
        Pace pace = !computer.isOn() ? Pace.STILL : atPrompt > PROMPT_TICKS ? Pace.SLOW : Pace.FAST;
        if (body.getData(LunarHead.PACE.get()) != pace) {
            body.setData(LunarHead.PACE.get(), pace);
        }
    }

    void takeOver(boolean taken) {
        if (taken) {
            stance.take();
        } else {
            stance.leave();
        }
    }

    void act() {
        acted = true;
        if (pause > 0) {
            pause--;
            stance.hold();
        } else if (current == null || !begun && current.kind() == Order.Kind.WORK && !Fare.isThere(body)) {
            stance.hold();
        } else {
            begun = true;
            Object[] result = current.deed().go(this);
            if (result != null) {
                if (current.kind() == Order.Kind.WORK && Boolean.TRUE.equals(result[0])) {
                    Fare.pay(body);
                }
                pause = work.pause();
                stance.hold();
                answer(result);
            }
        }
        stance.face();
    }

    private void answer(Object[] result) {
        Order done = current;
        drop();
        done.from().answer(done.id(), result);
    }

    private void drop() {
        current = null;
        begun = false;
        waiting.decrementAndGet();
    }

    void open(ServerPlayer player) {
        if (computer != null && computer.isThere()) {
            computer.turnOn();
            computer.open(player, body.getDisplayName(),
                    p -> !body.isRemoved() && p.level() == body.level() && p.distanceToSqr(body) < REACH_SQUARED);
        }
    }

    Object[] stay() {
        if (!body.hasRestriction()) {
            return no("The golem follows its owner");
        }
        body.restrictTo(body.blockPosition(), (int) body.getRestrictRadius());
        return YES;
    }

    void letGo() {
        commands = false;
    }

    void close() {
        letGo();
        if (computer != null) {
            computer.close();
        }
    }
}
