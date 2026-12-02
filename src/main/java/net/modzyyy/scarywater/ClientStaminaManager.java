package net.modzyyy.scarywater;

public class ClientStaminaManager {
    private static double stamina = 100.0;
    private static double maxStamina = 100.0;
    private static boolean suspended = false;
    private static boolean received = false;

    public static double getStamina() {
        return received ? stamina : getMaxStamina();
    }

    public static double getMaxStamina() {
        if (received) {
            return maxStamina;
        }

        return Config.SPEC.isLoaded() ? Config.MAX_STAMINA.get() : 100.0;
    }

    public static boolean isSuspended() {
        return suspended;
    }

    static void receive(StaminaPayload payload) {
        maxStamina = Math.max(payload.maxStamina(), 1.0);
        stamina = Math.max(0.0, Math.min(payload.stamina(), maxStamina));
        suspended = payload.suspended();
        received = true;
    }

    static void forget() {
        received = false;
        suspended = false;
    }

    public static boolean hasStamina() {
        return getStamina() > 0.0;
    }
}
