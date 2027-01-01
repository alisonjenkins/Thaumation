package com.mojang.blaze3d.vertex;

public class VertexFormat {
    public int getOffset(com.mojang.blaze3d.vertex.VertexFormatElement a0) { throw new AssertionError(); }
    public java.lang.String getElementName(com.mojang.blaze3d.vertex.VertexFormatElement a0) { throw new AssertionError(); }
    public java.util.List<com.mojang.blaze3d.vertex.VertexFormatElement> getElements() { throw new AssertionError(); }
    public enum IndexType {
        ;
        public int asGLType;
        public int bytes;
    }
    public enum Mode {
        QUADS;
        public int asGLMode;
    }
}
