package net.minecraft.network.chat;

public interface Component extends com.mojang.brigadier.Message, net.minecraft.network.chat.FormattedText {
    default public java.lang.String getString() { throw new AssertionError(); }
    default public net.minecraft.network.chat.MutableComponent copy() { throw new AssertionError(); }
    public abstract net.minecraft.util.FormattedCharSequence getVisualOrderText();
    public static net.minecraft.network.chat.MutableComponent empty() { throw new AssertionError(); }
    public static net.minecraft.network.chat.MutableComponent literal(java.lang.String a0) { throw new AssertionError(); }
    public static net.minecraft.network.chat.MutableComponent translatable(java.lang.String a0) { throw new AssertionError(); }
    public static net.minecraft.network.chat.MutableComponent translatable(java.lang.String a0, java.lang.Object... a1) { throw new AssertionError(); }
}
