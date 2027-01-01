package com.mojang.blaze3d.vertex;

public class PoseStack implements net.neoforged.neoforge.client.extensions.IPoseStackExtension {
    public PoseStack() { }
    public com.mojang.blaze3d.vertex.PoseStack.Pose last() { throw new AssertionError(); }
    public void mulPose(org.joml.Quaternionf a0) { throw new AssertionError(); }
    public void popPose() { throw new AssertionError(); }
    public void pushPose() { throw new AssertionError(); }
    public void scale(float a0, float a1, float a2) { throw new AssertionError(); }
    public void translate(double a0, double a1, double a2) { throw new AssertionError(); }
    public void translate(float a0, float a1, float a2) { throw new AssertionError(); }
    public static final class Pose {
        public org.joml.Matrix4f pose() { throw new AssertionError(); }
    }
}
