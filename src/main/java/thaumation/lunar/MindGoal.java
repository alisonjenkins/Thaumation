package thaumation.lunar;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;

/** While this runs the golem does as its program says: it takes what every other goal needs, those of seals among them. */
final class MindGoal extends Goal {
    /** Before everything of Thaumaturge's, the earliest of which are at 0. */
    static final int PRIORITY = -1;

    private final LunarMind mind;

    MindGoal(LunarMind mind) {
        this.mind = mind;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        return mind.commands();
    }

    @Override
    public boolean isInterruptable() {
        return false;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        mind.takeOver(true);
    }

    @Override
    public void tick() {
        mind.act();
    }

    @Override
    public void stop() {
        mind.takeOver(false);
    }
}
