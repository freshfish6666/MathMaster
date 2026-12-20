package com.freshfish.mathmaster.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Continuous object-space material coordinates, independent of each cuboid's box-UV crop. */
final class FiveSurfaceUV implements VertexConsumer {
    private final VertexConsumer sink;
    private final Matrix4f inversePose;
    private final Matrix3f inverseNormal;
    private final Vector3f point = new Vector3f(), normal = new Vector3f();

    FiveSurfaceUV(VertexConsumer sink, PoseStack.Pose pose) {
        this.sink = sink;
        inversePose = new Matrix4f(pose.pose()).invert();
        inverseNormal = new Matrix3f(pose.normal()).invert();
    }

    @Override public VertexConsumer addVertex(float x, float y, float z) {
        inversePose.transformPosition(point.set(x,y,z));
        point.mul(4,-4,-4); // Native model /16 units -> original world-block coordinates.
        sink.addVertex(x,y,z);
        return this;
    }
    @Override public VertexConsumer setUv(float u, float v) {
        // Defer UV until the face normal is available. Native buffers accept each element once.
        return this;
    }
    @Override public VertexConsumer setNormal(float x, float y, float z) {
        inverseNormal.transform(normal.set(x,y,z));
        float u, v;
        if (Math.abs(normal.y) > .5F) {
            u = (point.x+32)/80; v = (point.z+32)/64;
        } else {
            u = Math.abs(normal.x) > .5F ? (point.z+32)/64 : (point.x+32)/80;
            v = (22-point.y)/64;
        }
        sink.setUv(u,v);
        sink.setNormal(x,y,z);
        return this;
    }
    @Override public VertexConsumer setColor(int r,int g,int b,int a) { sink.setColor(r,g,b,a);return this; }
    @Override public VertexConsumer setUv1(int u,int v) { sink.setUv1(u,v);return this; }
    @Override public VertexConsumer setUv2(int u,int v) { sink.setUv2(u,v);return this; }
}
