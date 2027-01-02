package thaumation.block;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** The tag that hangs on a device and says what it is called. It is the very tag that was used, so that it can be given back. */
public final class NameTag {
    private static final String SAVED = "name_tag";

    private ItemStack tag = ItemStack.EMPTY;

    /** Whether something is written on it. */
    public static boolean names(ItemStack stack) {
        return stack.is(Items.NAME_TAG) && stack.has(DataComponents.CUSTOM_NAME);
    }

    @Nullable
    public Component name() {
        return tag.get(DataComponents.CUSTOM_NAME);
    }

    public Component nameOr(Component other) {
        Component name = name();
        return name == null ? other : name;
    }

    /** Takes one from the hand and gives the old one back. False if it already says the same. */
    public boolean hang(Player player, ItemStack hand) {
        if (hand.get(DataComponents.CUSTOM_NAME).equals(name())) {
            return false;
        }
        ItemStack old = tag;
        tag = hand.copyWithCount(1);
        hand.consume(1, player);
        if (!old.isEmpty()) {
            player.getInventory().placeItemBackInInventory(old);
        }
        return true;
    }

    public void drop(Level level, BlockPos pos) {
        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), tag);
        tag = ItemStack.EMPTY;
    }

    public void save(CompoundTag into, HolderLookup.Provider registries) {
        if (!tag.isEmpty()) {
            into.put(SAVED, tag.save(registries));
        }
    }

    public void load(CompoundTag from, HolderLookup.Provider registries) {
        tag = ItemStack.parseOptional(registries, from.getCompound(SAVED));
    }
}
