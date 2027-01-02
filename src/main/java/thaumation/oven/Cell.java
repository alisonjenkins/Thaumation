package thaumation.oven;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** One of the 27 places of an Oven, counted from its lowest corner. */
public final class Cell {
    public static final int COUNT = 27;
    /** The fire, which holds everything. */
    public static final int FIRE = 13;
    public static final int CHIMNEY = of(0, 1, 0);

    private Cell() {
    }

    private static int of(int x, int y, int z) {
        return x + 1 + 3 * (z + 1) + 9 * (y + 1);
    }

    public static int x(int cell) {
        return cell % 3 - 1;
    }

    public static int y(int cell) {
        return cell / 9 - 1;
    }

    public static int z(int cell) {
        return cell / 3 % 3 - 1;
    }

    public static BlockPos from(BlockPos fire, int cell) {
        return fire.offset(x(cell), y(cell), z(cell));
    }

    public static BlockPos fire(BlockPos pos, int cell) {
        return pos.offset(-x(cell), -y(cell), -z(cell));
    }

    static int mouth(Direction front) {
        return of(front.getStepX(), 0, front.getStepZ());
    }

    /** Whether it is one of the nine that are seen from the front. */
    static boolean inFront(int cell, Direction front) {
        return x(cell) * front.getStepX() + z(cell) * front.getStepZ() == 1;
    }
}
