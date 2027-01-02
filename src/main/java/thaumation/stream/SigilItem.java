package thaumation.stream;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import thaumation.Thaumation;

public final class SigilItem extends Item {
    private final Sigil sigil;

    public SigilItem(Sigil sigil, Properties properties) {
        super(properties);
        this.sigil = sigil;
    }

    public static Item of(Sigil sigil) {
        return switch (sigil) {
            case DRAW -> Thaumation.SIGIL_DRAW.get();
            case KEEP -> Thaumation.SIGIL_KEEP.get();
            case WELCOME -> Thaumation.SIGIL_WELCOME.get();
            case OFFER -> Thaumation.SIGIL_OFFER.get();
            case MAKE -> Thaumation.SIGIL_MAKE.get();
        };
    }

    public Sigil sigil() {
        return sigil;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.thaumation.sigil_" + sigil.getSerializedName()).withStyle(ChatFormatting.GRAY));
    }
}
