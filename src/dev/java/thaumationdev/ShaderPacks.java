package thaumationdev;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.function.BooleanSupplier;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Changes the shader pack. By reflection, because Iris is not needed to build or run the rest. */
final class ShaderPacks {
    private static final Logger LOG = LoggerFactory.getLogger("thaumationdev");

    private ShaderPacks() {
    }

    static boolean shadowPass() {
        return ModList.get().isLoaded("iris") && Shadow.pass();
    }

    static boolean entityShadows() {
        return (boolean) mod("entityShadows");
    }

    static void outsideTerrain(Runnable draw) {
        mod("outsideTerrain", draw);
    }

    /** Calls the mod's own link to Iris, which is not public. */
    private static Object mod(String name, Object... arguments) {
        try {
            for (Method method : Class.forName("thaumation.client.ShaderPack").getDeclaredMethods()) {
                if (method.getName().equals(name)) {
                    method.setAccessible(true);
                    return method.invoke(null, arguments);
                }
            }
            throw new NoSuchMethodException(name);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class Shadow {
        private static final BooleanSupplier PASS = find();

        static boolean pass() {
            return PASS.getAsBoolean();
        }

        private static BooleanSupplier find() {
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                Object iris = api.getMethod("getInstance").invoke(null);
                var method = api.getMethod("isRenderingShadowPass");
                return () -> {
                    try {
                        return (boolean) method.invoke(iris);
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e);
                    }
                };
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    static void use(String pack) {
        try {
            Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
            Object config = iris.getMethod("getIrisConfig").invoke(null);
            boolean on = !pack.equals("off");
            if (on) {
                config.getClass().getMethod("setShaderPackName", String.class).invoke(config, pack);
            }
            config.getClass().getMethod("setShadersEnabled", boolean.class).invoke(config, on);
            config.getClass().getMethod("save").invoke(config);
            iris.getMethod("reload").invoke(null);
            boolean used = (boolean) iris.getMethod("isPackInUseQuick").invoke(null);
            LOG.info("SCRIPT shaders {}, in use {}, fallback {}, error {}", iris.getMethod("getCurrentPackName").invoke(null),
                    used, iris.getMethod("isFallback").invoke(null), iris.getMethod("getStoredError").invoke(null));
            if (used != on) {
                throw new IllegalStateException("shader pack not as asked: " + pack);
            }
        } catch (InvocationTargetException e) {
            throw new IllegalStateException("changing the shader pack to " + pack, e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("this needs Iris", e);
        }
    }
}
