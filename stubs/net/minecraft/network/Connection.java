package net.minecraft.network;

public class Connection extends io.netty.channel.SimpleChannelInboundHandler<net.minecraft.network.protocol.Packet<?>> {
    protected void channelRead0(io.netty.channel.ChannelHandlerContext a0, net.minecraft.network.protocol.Packet<?> a1) { throw new AssertionError(); }
    public void channelActive(io.netty.channel.ChannelHandlerContext a0) throws java.lang.Exception { throw new AssertionError(); }
    public void channelInactive(io.netty.channel.ChannelHandlerContext a0) { throw new AssertionError(); }
    public void exceptionCaught(io.netty.channel.ChannelHandlerContext a0, java.lang.Throwable a1) { throw new AssertionError(); }
}
