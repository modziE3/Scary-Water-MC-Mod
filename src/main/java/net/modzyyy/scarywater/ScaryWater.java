package net.modzyyy.scarywater;

import com.mojang.logging.LogUtils;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

import java.util.Map;
import java.util.WeakHashMap;

@Mod(ScaryWater.MODID)
public class ScaryWater {
    public static final String MODID = "scarywater";

    public static final Logger LOGGER = LogUtils.getLogger();

    private static final String NETWORK_VERSION = "3";
    private static final int GEAR_CHECK_TICKS = 10;
    private static final int RESEND_TICKS = 40;

    private static final Map<Player, PlayerState> STATES = new WeakHashMap<>();

    public ScaryWater(
            IEventBus modEventBus,
            ModContainer modContainer
    ) {
        modContainer.registerConfig(
                ModConfig.Type.STARTUP,
                StartupConfig.SPEC
        );

        NeoForge.EVENT_BUS.register(this);

        modEventBus.addListener(this::registerPayloads);
        modEventBus.addListener(this::onConfigReloaded);
        ModAttributes.register(modEventBus);

        modContainer.registerConfig(
                ModConfig.Type.COMMON,
                Config.SPEC
        );

        modContainer.registerConfig(
                ModConfig.Type.CLIENT,
                ClientConfig.SPEC
        );
    }

    private static final class PlayerState {
        int gearCheckIn = 0;
        boolean divingHelmet;
        boolean noStaminaGear;
        boolean easierSwimming;
        boolean easierTreading;

        final VanillaClientSupport.State vanilla = new VanillaClientSupport.State();

        double sentStamina = -1.0;
        double sentMax = -1.0;
        boolean sentSuspended;
        int sendIn = 0;
    }

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();

        if (player.level().isClientSide() || player instanceof FakePlayer) {
            return;
        }

        StaminaManager.syncBaseMaxStamina(player);
        PlayerState state = STATES.computeIfAbsent(player, p -> new PlayerState());
        ServerPlayer serverPlayer = player instanceof ServerPlayer sp ? sp : null;
        boolean modded = serverPlayer == null || hasScaryWater(serverPlayer);

        if (!modded) {
            VanillaClientSupport.trackMovement(serverPlayer, state.vanilla);
        }

        boolean suspended = false;

        if (Config.STAMINA_ENABLED.getAsBoolean()) {
            suspended = updateStamina(player, state);
        }

        if (serverPlayer == null) {
            return;
        }

        if (modded) {
            sendStamina(serverPlayer, state, suspended);
        } else {
            VanillaClientSupport.enforce(serverPlayer, state.vanilla, suspended);
            VanillaClientSupport.display(serverPlayer, state.vanilla, suspended);
        }
    }

    private static boolean updateStamina(Player player, PlayerState state) {
        if (--state.gearCheckIn <= 0) {
            state.gearCheckIn = GEAR_CHECK_TICKS;
            state.divingHelmet = Config.DIVING_GEAR_NO_STAMINA.getAsBoolean() && StaminaGear.hasWorkingDivingHelmet(player);
            state.noStaminaGear = StaminaGear.isWearing(player, StaminaGear.NO_SWIM_STAMINA);
            state.easierSwimming = StaminaGear.isWearing(player, StaminaGear.EASIER_SWIMMING);
            state.easierTreading = StaminaGear.isWearing(player, StaminaGear.EASIER_TREADING);
        }

        double regenMultiplier = ModAttributes.value(player, ModAttributes.SWIM_STAMINA_REGEN, 1.0);

        if (!player.isInWater()) {
            StaminaManager.regenerate(player, Config.STAMINA_REGEN.get() / 20.0 * regenMultiplier);
            return false;
        }

        boolean headUnder = player.isEyeInFluid(FluidTags.WATER);
        boolean suspended = player.hasEffect(MobEffects.CONDUIT_POWER)
                || player.isCreative()
                || player.isSpectator()
                || state.noStaminaGear
                || (state.divingHelmet && headUnder);

        if (suspended) {
            StaminaManager.regenerate(player, Config.STAMINA_REGEN.get() / 20.0 * regenMultiplier);
            return true;
        }

        if (player.hasEffect(MobEffects.DOLPHINS_GRACE)) {
            StaminaManager.regenerate(player, Config.DOLPHINS_GRACE_REGEN.get() / 20.0 * regenMultiplier);
            return false;
        }

        if (player.onGround()) {
            StaminaManager.regenerate(player, Config.GROUND_REGEN.get() / 20.0 * regenMultiplier);
            return false;
        }

        boolean moving = player.getPersistentData().getBoolean("ScaryWaterMoving");

        if (!moving) {
            if (hasAquaAffinity(player)) {
                StaminaManager.regenerate(player, Config.AQUA_AFFINITY_REGEN.get() / 20.0 * regenMultiplier);
            }

            return false;
        }

        double drain;

        if (player.isSwimming()) {
            drain = Config.SWIMMING_DRAIN.get();

            if (state.easierSwimming) {
                drain *= Config.EASIER_SWIMMING_MULTIPLIER.get();
            }
        } else {
            drain = Config.BOBBING_DRAIN.get();

            if (state.easierTreading) {
                drain *= Config.EASIER_TREADING_MULTIPLIER.get();
            }
        }

        double oxygenBonus = Math.max(player.getAttributeValue(Attributes.OXYGEN_BONUS), 0.0);
        drain /= 1.0 + Config.RESPIRATION_DRAIN_REDUCTION.get() * oxygenBonus;
        drain *= ModAttributes.value(player, ModAttributes.SWIM_STAMINA_DRAIN, 1.0);

        StaminaManager.drain(player, drain / 20.0);
        return false;
    }

    private static boolean hasAquaAffinity(Player player) {
        if (Config.AQUA_AFFINITY_REGEN.get() <= 0.0) {
            return false;
        }

        Holder<Enchantment> aquaAffinity = player.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.AQUA_AFFINITY);
        return EnchantmentHelper.getEnchantmentLevel(aquaAffinity, player) > 0;
    }

    private static void sendStamina(ServerPlayer player, PlayerState state, boolean suspended) {
        double stamina = StaminaManager.getStamina(player);
        double max = StaminaManager.getMaxStamina(player);
        boolean changed = Math.abs(stamina - state.sentStamina) > 0.01
                || max != state.sentMax
                || suspended != state.sentSuspended;

        if (!changed && --state.sendIn > 0) {
            return;
        }

        state.sentStamina = stamina;
        state.sentMax = max;
        state.sentSuspended = suspended;
        state.sendIn = RESEND_TICKS;
        PacketDistributor.sendToPlayer(player, new StaminaPayload(stamina, max, suspended));
    }

    static boolean hasScaryWater(ServerPlayer player) {
        return player.connection != null && player.connection.hasChannel(StaminaPayload.TYPE);
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && hasScaryWater(player)) {
            PacketDistributor.sendToPlayer(player, ServerSettingsPayload.fromConfig());
        }
    }

    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer original) {
            PlayerState state = STATES.remove(original);

            if (state != null) {
                VanillaClientSupport.forget(original, state.vanilla);
            }
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerState state = STATES.remove(player);

            if (state != null) {
                VanillaClientSupport.forget(player, state.vanilla);
            }
        }
    }

    private void onConfigReloaded(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() != Config.SPEC) {
            return;
        }

        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();

        if (server != null) {
            server.execute(() -> {
                ServerSettingsPayload payload = ServerSettingsPayload.fromConfig();

                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    if (hasScaryWater(player)) {
                        PacketDistributor.sendToPlayer(player, payload);
                    }
                }
            });
        }
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(NETWORK_VERSION).optional();

        registrar.playToServer(
                PlayerInputPayload.TYPE,
                PlayerInputPayload.STREAM_CODEC,
                ScaryWater::handlePlayerInput
        );

        registrar.playToClient(
                StaminaPayload.TYPE,
                StaminaPayload.STREAM_CODEC,
                ScaryWater::handleStamina
        );

        registrar.playToClient(
                ServerSettingsPayload.TYPE,
                ServerSettingsPayload.STREAM_CODEC,
                ScaryWater::handleServerSettings
        );
    }

    private static void handlePlayerInput(
            PlayerInputPayload payload,
            IPayloadContext context
    ) {
        context.enqueueWork(() -> {
            if (context.player() instanceof Player player) {
                player.getPersistentData().putBoolean(
                        "ScaryWaterMoving",
                        payload.moving()
                );

                player.getPersistentData().putBoolean(
                        "ScaryWaterJumping",
                        payload.jumping()
                );
            }
        });
    }

    private static void handleStamina(
            StaminaPayload payload,
            IPayloadContext context
    ) {
        context.enqueueWork(() -> ClientStaminaManager.receive(payload));
    }

    private static void handleServerSettings(
            ServerSettingsPayload payload,
            IPayloadContext context
    ) {
        context.enqueueWork(() -> ServerSettings.receive(payload));
    }
}
