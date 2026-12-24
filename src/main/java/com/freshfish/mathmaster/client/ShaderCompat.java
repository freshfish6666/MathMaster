package com.freshfish.mathmaster.client;

import com.freshfish.mathmaster.MathMaster;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import net.neoforged.fml.ModList;

/** Optional, client-only bridge to the public Iris v0 API. No Iris types in our class signatures. */
final class ShaderCompat {
    private static final boolean IRIS = ModList.get().isLoaded("iris");
    private static Api api = IRIS ? connect() : null;

    private ShaderCompat() {}

    static boolean installed() { return IRIS; }

    static boolean active() { return api != null && query(api.enabled()); }

    static boolean shadowPass() { return api != null && query(api.shadow()); }

    private record Api(MethodHandle enabled, MethodHandle shadow) {}

    // Resolve the two public calls once. Query live state on the render thread, including after pack switches.
    private static Api connect() {
        try {
            var type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            var iris = type.getMethod("getInstance").invoke(null);
            var lookup = MethodHandles.lookup();
            return new Api(lookup.unreflect(type.getMethod("isShaderPackInUse")).bindTo(iris),
                    lookup.unreflect(type.getMethod("isRenderingShadowPass")).bindTo(iris));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            MathMaster.LOGGER.warn("Iris v0 API unavailable, using standard MathMaster rendering", failure);
            return null;
        }
    }

    private static boolean query(MethodHandle method) {
        try {
            return (boolean) method.invokeExact();
        } catch (Throwable failure) {
            if (failure instanceof Error error && !(error instanceof LinkageError)) throw error;
            api = null;
            MathMaster.LOGGER.warn("Iris v0 query failed, using standard MathMaster rendering", failure);
            return false;
        }
    }
}
