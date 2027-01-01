package net.minecraft.commands;

public class CommandSourceStack implements net.minecraft.commands.ExecutionCommandSource<net.minecraft.commands.CommandSourceStack>, net.minecraft.commands.SharedSuggestionProvider, net.neoforged.neoforge.common.extensions.ICommandSourceStackExtension {
    public boolean hasPermission(int a0) { throw new AssertionError(); }
    public net.minecraft.server.level.ServerLevel getLevel() { throw new AssertionError(); }
    public void sendSuccess(java.util.function.Supplier<net.minecraft.network.chat.Component> a0, boolean a1) { throw new AssertionError(); }
}
