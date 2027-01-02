package net.minecraft.world.entity.ai.goal;

public class WrappedGoal extends net.minecraft.world.entity.ai.goal.Goal {
    public WrappedGoal(int a0, net.minecraft.world.entity.ai.goal.Goal a1) { super(); }
    public boolean canUse() { throw new AssertionError(); }
    public boolean isRunning() { throw new AssertionError(); }
    public net.minecraft.world.entity.ai.goal.Goal getGoal() { throw new AssertionError(); }
    public void stop() { throw new AssertionError(); }
}
