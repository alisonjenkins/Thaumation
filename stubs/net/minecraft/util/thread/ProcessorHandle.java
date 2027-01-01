package net.minecraft.util.thread;

public interface ProcessorHandle<Msg> extends java.lang.AutoCloseable {
    default public void close() { throw new AssertionError(); }
}
