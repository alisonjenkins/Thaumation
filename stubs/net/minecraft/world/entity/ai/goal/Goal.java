package net.minecraft.world.entity.ai.goal;

public abstract class Goal {
    public Goal() { }
    public abstract boolean canUse();
    public boolean isInterruptable() { throw new AssertionError(); }
    public boolean requiresUpdateEveryTick() { throw new AssertionError(); }
    public void setFlags(java.util.EnumSet<net.minecraft.world.entity.ai.goal.Goal.Flag> a0) { throw new AssertionError(); }
    public void start() { throw new AssertionError(); }
    public void stop() { throw new AssertionError(); }
    public void tick() { throw new AssertionError(); }
    public enum Flag {
        MOVE, LOOK, JUMP;
    }
}
