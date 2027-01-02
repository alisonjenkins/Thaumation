package thaumation.lunar;

import static thaumation.lunar.Order.Kind.LOOK;
import static thaumation.lunar.Order.Kind.TURN;
import static thaumation.lunar.Order.Kind.WORK;

import dan200.computercraft.api.detail.VanillaDetailRegistries;
import dan200.computercraft.api.lua.IComputerSystem;
import dan200.computercraft.api.lua.ILuaAPI;
import dan200.computercraft.api.lua.ILuaCallback;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.world.item.ItemStack;

/** What a program can ask of its golem. Goes by the name of {@code turtle} too, so that programs for those work. */
public final class GolemApi implements ILuaAPI {
    private static final String DONE = "golem_done";
    /** As a turtle has, though a golem has only one hand or two: programs look through all of them. */
    private static final int SLOTS = 16;
    /** No golem has more hands than would hold this. */
    private static final int MOST_CALLED = 1024;

    private final IComputerSystem computer;
    private final LunarMind mind;
    private final Speaker speaker;
    private final AtomicInteger asked = new AtomicInteger();
    private final AtomicInteger run = new AtomicInteger();

    GolemApi(IComputerSystem computer, LunarMind mind) {
        this.computer = computer;
        this.mind = mind;
        speaker = new Speaker(computer);
    }

    @Override
    public String[] getNames() {
        return new String[] {"golem", "turtle"};
    }

    @Override
    public String getModuleName() {
        return "thaumation.golem";
    }

    @Override
    public void shutdown() {
        run.incrementAndGet();
        mind.fellAsleep();
    }

    int run() {
        return run.get();
    }

    void answer(int id, Object[] results) {
        Object[] event = new Object[results.length + 1];
        event[0] = id;
        System.arraycopy(results, 0, event, 1, results.length);
        computer.queueEvent(DONE, event);
    }

    private MethodResult ask(Order.Kind kind, Order.Deed deed) {
        int id = asked.incrementAndGet();
        if (!mind.ask(new Order(this, run.get(), id, deed, kind))) {
            return MethodResult.of(false, "Too many things asked of the golem at once");
        }
        return new Answer(id).pull;
    }

    private static final class Answer implements ILuaCallback {
        private final MethodResult pull = MethodResult.pullEvent(DONE, this);
        private final int id;

        private Answer(int id) {
            this.id = id;
        }

        @Override
        public MethodResult resume(Object[] event) {
            return event.length > 1 && event[1] instanceof Number n && n.intValue() == id
                    ? MethodResult.of(Arrays.copyOfRange(event, 2, event.length)) : pull;
        }
    }

    @LuaFunction
    public final MethodResult forward() {
        return ask(WORK, new Stride(Way.FORWARD));
    }

    @LuaFunction
    public final MethodResult back() {
        return ask(WORK, new Stride(Way.BACK));
    }

    @LuaFunction
    public final MethodResult up() {
        return ask(WORK, new Stride(Way.UP));
    }

    @LuaFunction
    public final MethodResult down() {
        return ask(WORK, new Stride(Way.DOWN));
    }

    @LuaFunction
    public final MethodResult turnLeft() {
        return ask(TURN, new Turn(false));
    }

    @LuaFunction
    public final MethodResult turnRight() {
        return ask(TURN, new Turn(true));
    }

    /** Makes this the place that the golem goes back to when nobody wants anything from it. */
    @LuaFunction
    public final MethodResult stay() {
        return ask(LOOK, LunarMind::stay);
    }

    @LuaFunction
    public final MethodResult dig() {
        return ask(WORK, mind -> mind.work().dig(Way.FORWARD));
    }

    @LuaFunction
    public final MethodResult digUp() {
        return ask(WORK, mind -> mind.work().dig(Way.UP));
    }

    @LuaFunction
    public final MethodResult digDown() {
        return ask(WORK, mind -> mind.work().dig(Way.DOWN));
    }

    @LuaFunction
    public final MethodResult place() {
        return ask(WORK, mind -> mind.work().place(Way.FORWARD));
    }

    @LuaFunction
    public final MethodResult placeUp() {
        return ask(WORK, mind -> mind.work().place(Way.UP));
    }

    @LuaFunction
    public final MethodResult placeDown() {
        return ask(WORK, mind -> mind.work().place(Way.DOWN));
    }

    @LuaFunction
    public final MethodResult detect() {
        return ask(LOOK, mind -> mind.work().detect(Way.FORWARD));
    }

    @LuaFunction
    public final MethodResult detectUp() {
        return ask(LOOK, mind -> mind.work().detect(Way.UP));
    }

    @LuaFunction
    public final MethodResult detectDown() {
        return ask(LOOK, mind -> mind.work().detect(Way.DOWN));
    }

    @LuaFunction
    public final MethodResult inspect() {
        return ask(LOOK, mind -> mind.work().inspect(Way.FORWARD));
    }

    @LuaFunction
    public final MethodResult inspectUp() {
        return ask(LOOK, mind -> mind.work().inspect(Way.UP));
    }

    @LuaFunction
    public final MethodResult inspectDown() {
        return ask(LOOK, mind -> mind.work().inspect(Way.DOWN));
    }

    /** Has the storm send something to the golem's hands, and waits for it. Answers how many came, and why not all. */
    @LuaFunction
    public final MethodResult call(String item, Optional<Integer> amount) throws LuaException {
        return ask(TURN, new Errand.Call(speaker, Names.item(item), Names.amount(amount.orElse(1), MOST_CALLED)));
    }

    /** Sends all that the golem holds to the storm. Answers how many left, and why not all. */
    @LuaFunction
    public final MethodResult sendHome() {
        return ask(TURN, new Errand.SendHome(speaker));
    }

    /** False for a hand that this golem does not have. */
    @LuaFunction(mainThread = true)
    public final boolean select(int slot) throws LuaException {
        return mind.work().select(checked(slot));
    }

    @LuaFunction(mainThread = true)
    public final int getSelectedSlot() {
        return mind.work().selected() + 1;
    }

    @LuaFunction(mainThread = true)
    public final int getItemCount(Optional<Integer> slot) throws LuaException {
        return held(slot).getCount();
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getItemDetail(Optional<Integer> slot, Optional<Boolean> detailed) throws LuaException {
        ItemStack stack = held(slot);
        if (stack.isEmpty()) {
            return null;
        }
        return detailed.orElse(false) ? VanillaDetailRegistries.ITEM_STACK.getDetails(stack)
                : VanillaDetailRegistries.ITEM_STACK.getBasicDetails(stack);
    }

    /** Golems do not burn fuel, and programs ask. */
    @LuaFunction
    public final String getFuelLevel() {
        return "unlimited";
    }

    private ItemStack held(Optional<Integer> slot) throws LuaException {
        return mind.work().held(slot.isPresent() ? checked(slot.get()) : mind.work().selected());
    }

    private static int checked(int slot) throws LuaException {
        if (slot < 1 || slot > SLOTS) {
            throw new LuaException("Slot number " + slot + " out of range");
        }
        return slot - 1;
    }
}
