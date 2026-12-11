package net.modzyyy.scarywater;

public final class ServerSettings {
    private static volatile boolean fromServer = false;
    private static double boatWaterSpeed = 1.0;
    private static double boatLandSpeed = 1.0;
    private static boolean staminaEnabled = false;
    private static boolean treadingEnabled = false;
    private static double allowedEyeHeight = 0.30;

    private ServerSettings() {
    }

    static void receive(ServerSettingsPayload payload) {
        boatWaterSpeed = payload.boatWaterSpeed();
        boatLandSpeed = payload.boatLandSpeed();
        staminaEnabled = payload.staminaEnabled();
        treadingEnabled = payload.treadingEnabled();
        allowedEyeHeight = payload.allowedEyeHeight();
        fromServer = true;
    }

    static void forget() {
        fromServer = false;
    }

    public static boolean serverHasMod() {
        return fromServer;
    }

    public static double boatWaterSpeed(boolean clientSide) {
        if (clientSide) {
            return fromServer ? boatWaterSpeed : 1.0;
        }

        return Config.SPEC.isLoaded() ? Config.BOAT_WATER_SPEED.get() : 1.0;
    }

    public static double boatLandSpeed(boolean clientSide) {
        if (clientSide) {
            return fromServer ? boatLandSpeed : 1.0;
        }

        return Config.SPEC.isLoaded() ? Config.BOAT_LAND_SPEED.get() : 1.0;
    }

    public static boolean staminaEnabled(boolean clientSide) {
        if (clientSide) {
            return fromServer && staminaEnabled;
        }

        return Config.SPEC.isLoaded() && Config.STAMINA_ENABLED.getAsBoolean();
    }

    public static boolean treadingEnabled(boolean clientSide) {
        if (clientSide) {
            return fromServer && treadingEnabled;
        }

        return Config.SPEC.isLoaded() && Config.ENABLED.getAsBoolean();
    }

    public static double allowedEyeHeight(boolean clientSide) {
        if (clientSide) {
            return allowedEyeHeight;
        }

        return Config.SPEC.isLoaded() ? Config.ALLOWED_EYE_HEIGHT.get() : 0.30;
    }
}
