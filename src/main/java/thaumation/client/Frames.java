package thaumation.client;

import net.minecraft.client.Minecraft;

/** Time for what moves, one step for each frame, however often a thing is drawn in it. */
final class Frames {
    private static final float LONGEST_STEP = 0.05F;
    private static long lastNanos;
    /** How long the last frame took, or 0 while the game is paused. */
    static float seconds;
    static long number;

    private Frames() {
    }

    static void next() {
        long now = System.nanoTime();
        seconds = Minecraft.getInstance().isPaused() ? 0 : Math.min(LONGEST_STEP, (now - lastNanos) / 1e9F);
        lastNanos = now;
        number++;
    }
}
