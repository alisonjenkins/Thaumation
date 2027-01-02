package net.minecraft.world;

public enum InteractionResult {
    SUCCESS, CONSUME, PASS, FAIL;
    public boolean consumesAction() { throw new AssertionError(); }
    public static net.minecraft.world.InteractionResult sidedSuccess(boolean a0) { throw new AssertionError(); }
}
