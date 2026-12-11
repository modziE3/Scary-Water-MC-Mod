package net.modzyyy.scarywater;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Player;

public class StaminaManager {
    private static final String STAMINA_KEY = "ScaryWaterStamina";

    public static double getMaxStamina(Player player) {
        AttributeInstance attribute = ModAttributes.instance(player, ModAttributes.MAX_SWIM_STAMINA);
        return attribute != null ? Math.max(attribute.getValue(), 1.0) : Config.MAX_STAMINA.get();
    }

    static void syncBaseMaxStamina(Player player) {
        AttributeInstance attribute = ModAttributes.instance(player, ModAttributes.MAX_SWIM_STAMINA);
        double configured = Config.MAX_STAMINA.get();

        if (attribute != null && attribute.getBaseValue() != configured) {
            attribute.setBaseValue(configured);
        }
    }

    public static double getStamina(Player player) {
        CompoundTag data = player.getPersistentData();

        if (!data.contains(STAMINA_KEY)) {
            setStamina(player, getMaxStamina(player));
        }

        return Math.min(data.getDouble(STAMINA_KEY), getMaxStamina(player));
    }

    public static void setStamina(Player player, double stamina) {
        stamina = Math.max(0.0, Math.min(stamina, getMaxStamina(player)));

        player.getPersistentData().putDouble(STAMINA_KEY, stamina);
    }

    public static void drain(Player player, double amount) {
        setStamina(player, getStamina(player) - amount);
    }

    public static void regenerate(Player player, double amount) {
        setStamina(player, getStamina(player) + amount);
    }

    public static boolean hasStamina(Player player) {
        return getStamina(player) > 0.0;
    }
}
