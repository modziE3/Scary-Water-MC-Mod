package net.modzyyy.scarywater.client.rendering.water;

import net.modzyyy.scarywater.ClientConfig;
import net.modzyyy.scarywater.ScaryWater;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

public final class DistantHorizonsCompat {
    private static final String DH_MOD_ID = "distanthorizons";
    private static final String DH_DELAYED_API = "com.seibel.distanthorizons.api.DhApi$Delayed";

    private static final int MAX_WAIT_FRAMES = 3600;

    private static final boolean LOADED = ModList.get().isLoaded(DH_MOD_ID);

    private static boolean overridden = false;
    private static boolean gaveUp = false;
    private static int waitedFrames = 0;

    private DistantHorizonsCompat() {
    }

    public static boolean isLoaded() {
        return LOADED;
    }

    static void update(boolean murkyWaterOn) {
        if (!LOADED || gaveUp) {
            return;
        }

        boolean wanted = murkyWaterOn && ClientConfig.DH_OPAQUE_WATER.getAsBoolean();

        if (wanted == overridden) {
            return;
        }

        try {
            Object transparency = transparencyConfig();

            if (transparency == null) {
                if (++waitedFrames > MAX_WAIT_FRAMES) {
                    gaveUp = true;
                    ScaryWater.LOGGER.warn("[Scary Water] Distant Horizons' config API never became available; "
                            + "set DH's Transparency to Disabled by hand if nearby water is invisible.");
                }
                return;
            }

            if (wanted) {
                Object current = call(transparency, "getValue");
                Object disabled = enumConstant(current, "DISABLED");
                callWithArg(transparency, "setValue", disabled);
                ScaryWater.LOGGER.info("[Scary Water] Distant Horizons transparency overridden to DISABLED (was {}).",
                        current);
            } else {
                call(transparency, "clearValue");
                ScaryWater.LOGGER.info("[Scary Water] Distant Horizons transparency override cleared.");
            }

            overridden = wanted;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            gaveUp = true;
            ScaryWater.LOGGER.warn("[Scary Water] Could not change Distant Horizons' transparency through its API; "
                    + "set DH's Transparency to Disabled by hand if nearby water is invisible.", exception);
        }
    }

    private static Object transparencyConfig() throws ReflectiveOperationException {
        Class<?> delayed = Class.forName(DH_DELAYED_API);
        Object configs = delayed.getField("configs").get(null);

        if (configs == null) {
            return null;
        }

        Object graphics = call(configs, "graphics");
        return graphics == null ? null : call(graphics, "transparency");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object enumConstant(Object sample, String name) {
        if (!(sample instanceof Enum<?> value)) {
            throw new IllegalStateException("DH transparency value is not an enum: " + sample);
        }

        return Enum.valueOf((Class) value.getDeclaringClass(), name);
    }

    private static Object call(Object target, String name) throws ReflectiveOperationException {
        return publicMethod(target.getClass(), name).invoke(target);
    }

    private static Object callWithArg(Object target, String name, Object arg) throws ReflectiveOperationException {
        return publicMethod(target.getClass(), name, Object.class).invoke(target, arg);
    }

    private static Method publicMethod(Class<?> type, String name, Class<?>... params) throws NoSuchMethodException {
        Method method = type.getMethod(name, params);

        if (Modifier.isPublic(method.getDeclaringClass().getModifiers())) {
            return method;
        }

        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Class<?> anInterface : current.getInterfaces()) {
                if (!Modifier.isPublic(anInterface.getModifiers())) {
                    continue;
                }

                try {
                    return anInterface.getMethod(name, params);
                } catch (NoSuchMethodException ignored) {
                }
            }
        }

        return method;
    }
}
