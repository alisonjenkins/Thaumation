package net.minecraft.locale;

public abstract class Language {
    public abstract net.minecraft.util.FormattedCharSequence getVisualOrder(net.minecraft.network.chat.FormattedText a0);
    public java.util.List<net.minecraft.util.FormattedCharSequence> getVisualOrder(java.util.List<net.minecraft.network.chat.FormattedText> a0) { throw new AssertionError(); }
    public static net.minecraft.locale.Language getInstance() { throw new AssertionError(); }
}
