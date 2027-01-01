package net.minecraft.world.item;

public class CreativeModeTab {
    public interface Output {
        default public void accept(net.minecraft.world.level.ItemLike a0) { throw new AssertionError(); }
    }
    public enum TabVisibility {
        ;
    }
}
