package thaumation.client;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import org.anti_ad.mc.ipn.api.IPNPlayerSideOnly;
import thaumation.Thaumation;
import thaumation.menu.ZephyrMenu;

@IPNPlayerSideOnly
public final class ZephyrScreen extends SearchScreen<ZephyrMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Thaumation.ID, "textures/gui/zephyr.png");

    public ZephyrScreen(ZephyrMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, TEXTURE, "screen.thaumation.zephyr.held", 4, 237);
    }
}
