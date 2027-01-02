package thaumation.lunar;

import net.minecraft.core.Direction;

/** A direction as the golem sees it. */
enum Way {
    FORWARD, BACK, UP, DOWN;

    Direction from(Direction facing) {
        return switch (this) {
            case FORWARD -> facing;
            case BACK -> facing.getOpposite();
            case UP -> Direction.UP;
            case DOWN -> Direction.DOWN;
        };
    }
}
