package com.mojang.blaze3d.vertex;

public class PoseStack implements net.neoforged.neoforge.client.extensions.IPoseStackExtension {
    public PoseStack() { }
    public com.mojang.blaze3d.vertex.PoseStack.Pose last() { throw new AssertionError(); }
    public static final class Pose {
        public org.joml.Matrix4f pose() { throw new AssertionError(); }
    }
}
