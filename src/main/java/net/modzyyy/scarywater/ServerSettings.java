package net.modzyyy.scarywater;

public final class ServerSettings {
    private static boolean fromServer = false;
    private static double boatWaterSpeed = 1.0;
    private static double boatLandSpeed = 1.0;

    private ServerSettings() {
    }

    static void receive(ServerSettingsPayload payload) {
        boatWaterSpeed = payload.boatWaterSpeed();
        boatLandSpeed = payload.boatLandSpeed();
        fromServer = true;
    }

    static void forget() {
        fromServer = false;
    }

    public static double boatWaterSpeed(boolean clientSide) {
        if (clientSide && fromServer) {
            return boatWaterSpeed;
        }

        return Config.SPEC.isLoaded() ? Config.BOAT_WATER_SPEED.get() : 1.0;
    }

    public static double boatLandSpeed(boolean clientSide) {
        if (clientSide && fromServer) {
            return boatLandSpeed;
        }

        return Config.SPEC.isLoaded() ? Config.BOAT_LAND_SPEED.get() : 1.0;
    }
}
