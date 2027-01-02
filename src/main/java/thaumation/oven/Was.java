package thaumation.oven;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** What a part of an Oven was before it woke, and will be again. */
public enum Was implements StringRepresentable {
    BRICKS("bricks", Blocks.BRICKS),
    CHIMNEY("chimney", Blocks.BRICK_WALL),
    STONE_BRICKS("stone_bricks", Blocks.STONE_BRICKS),
    MOUTH("mouth", Blocks.STONE_BRICK_SLAB);

    private final String name;
    public final Block block;

    Was(String name, Block block) {
        this.name = name;
        this.block = block;
    }

    /** As the blueprint has it. */
    public static Was at(int cell, Direction front) {
        return Cell.y(cell) < 0 ? STONE_BRICKS : cell == Cell.CHIMNEY ? CHIMNEY : cell == Cell.mouth(front) ? MOUTH : BRICKS;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
