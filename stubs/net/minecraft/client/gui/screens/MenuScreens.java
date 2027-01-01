package net.minecraft.client.gui.screens;

public class MenuScreens {
    public interface ScreenConstructor<T extends net.minecraft.world.inventory.AbstractContainerMenu, U extends net.minecraft.client.gui.screens.Screen & net.minecraft.client.gui.screens.inventory.MenuAccess<T>> {
        public abstract U create(T a0, net.minecraft.world.entity.player.Inventory a1, net.minecraft.network.chat.Component a2);
    }
}
