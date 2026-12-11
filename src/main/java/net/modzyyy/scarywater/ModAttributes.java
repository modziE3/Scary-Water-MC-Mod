package net.modzyyy.scarywater;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

public final class ModAttributes {
    private static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(Registries.ATTRIBUTE, ScaryWater.MODID);

    public static final DeferredHolder<Attribute, Attribute> MAX_SWIM_STAMINA = ATTRIBUTES.register(
            "max_swim_stamina",
            () -> new RangedAttribute("attribute.name.scarywater.max_swim_stamina", 100.0, 1.0, 10000.0));

    public static final DeferredHolder<Attribute, Attribute> SWIM_STAMINA_DRAIN = ATTRIBUTES.register(
            "swim_stamina_drain",
            () -> new RangedAttribute("attribute.name.scarywater.swim_stamina_drain", 1.0, 0.0, 100.0)
                    .setSentiment(Attribute.Sentiment.NEGATIVE));

    public static final DeferredHolder<Attribute, Attribute> SWIM_STAMINA_REGEN = ATTRIBUTES.register(
            "swim_stamina_regen",
            () -> new RangedAttribute("attribute.name.scarywater.swim_stamina_regen", 1.0, 0.0, 100.0));

    private static boolean enabled = false;

    private ModAttributes() {
    }

    static void register(IEventBus modEventBus) {
        enabled = StartupConfig.STAMINA_ATTRIBUTES.getAsBoolean();

        if (!enabled) {
            ScaryWater.LOGGER.info("[Scary Water] Swim stamina attributes are turned off in scarywater-startup.toml.");
            return;
        }

        ATTRIBUTES.register(modEventBus);
        modEventBus.addListener(ModAttributes::addToPlayers);
    }

    public static boolean isEnabled() {
        return enabled;
    }

    @Nullable
    public static AttributeInstance instance(Player player, Holder<Attribute> attribute) {
        return enabled ? player.getAttribute(attribute) : null;
    }

    public static double value(Player player, Holder<Attribute> attribute, double fallback) {
        AttributeInstance instance = instance(player, attribute);
        return instance != null ? instance.getValue() : fallback;
    }

    private static void addToPlayers(EntityAttributeModificationEvent event) {
        event.add(EntityType.PLAYER, MAX_SWIM_STAMINA);
        event.add(EntityType.PLAYER, SWIM_STAMINA_DRAIN);
        event.add(EntityType.PLAYER, SWIM_STAMINA_REGEN);
    }
}
