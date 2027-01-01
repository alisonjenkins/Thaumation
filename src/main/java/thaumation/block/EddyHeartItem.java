package thaumation.block;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import thaumation.Thaumation;
import thaumation.storage.Packed;

/** A packed storm never despawns and can't be burnt or blown up, as it may hold everything a player owns. */
public final class EddyHeartItem extends BlockItem {
    public EddyHeartItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public boolean canBeHurtBy(ItemStack stack, DamageSource source) {
        return !stack.has(Thaumation.PACKED.get()) && super.canBeHurtBy(stack, source);
    }

    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return stack.has(Thaumation.PACKED.get()) ? Integer.MAX_VALUE : super.getEntityLifespan(stack, level);
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.thaumation.eddy_heart").withStyle(ChatFormatting.GRAY));
        Packed packed = stack.get(Thaumation.PACKED.get());
        if (packed != null) {
            lines.add(Component.translatable("item.thaumation.eddy_heart.packed", packed.items(), packed.kinds()).withStyle(ChatFormatting.GRAY));
        }
    }
}
