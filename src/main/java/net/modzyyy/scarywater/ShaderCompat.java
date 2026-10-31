package net.modzyyy.scarywater;

import java.lang.reflect.Method;

/**
 * Detects whether a shader pack is currently active, using reflection so the
 * mod has no compile-time or runtime dependency on Iris or OptiFine.
 */
public final class ShaderCompat {

    private static boolean resolved = false;

    // Iris: IrisApi.getInstance().isShaderPackInUse()
    private static Object irisApiInstance;
    private static Method irisIsShaderPackInUse;

    // OptiFine: net.optifine.Config.isShaders()
    private static Method optifineIsShaders;

    private ShaderCompat() {
    }

    public static boolean isShaderPackActive() {

        resolve();

        try {
            if (irisIsShaderPackInUse != null
                    && (Boolean) irisIsShaderPackInUse.invoke(irisApiInstance)) {
                return true;
            }

            if (optifineIsShaders != null
                    && (Boolean) optifineIsShaders.invoke(null)) {
                return true;
            }

        } catch (Throwable t) {
            // Never let a compat check break rendering. Stop probing after one failure.
            ScaryWater.LOGGER.warn(
                    "Shader pack detection failed; assuming no shader pack is active.", t
            );
            irisIsShaderPackInUse = null;
            optifineIsShaders = null;
        }

        return false;
    }

    private static void resolve() {

        if (resolved) {
            return;
        }

        resolved = true;

        try {
            Class<?> irisApi =
                    Class.forName("net.irisshaders.iris.api.v0.IrisApi");

            irisApiInstance =
                    irisApi.getMethod("getInstance").invoke(null);

            irisIsShaderPackInUse =
                    irisApi.getMethod("isShaderPackInUse");

        } catch (ClassNotFoundException ignored) {
            // Iris not installed.
        } catch (Throwable t) {
            ScaryWater.LOGGER.warn("Iris found but its API could not be read.", t);
        }

        try {
            Class<?> optifineConfig =
                    Class.forName("net.optifine.Config");

            optifineIsShaders =
                    optifineConfig.getMethod("isShaders");

        } catch (ClassNotFoundException ignored) {
            // OptiFine not installed.
        } catch (Throwable t) {
            ScaryWater.LOGGER.warn("OptiFine found but its API could not be read.", t);
        }
    }
}
