package net.modzyyy.scarywater;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

final class VanillaClientSupport {
    private static final ResourceLocation SINK_MODIFIER =
            ResourceLocation.fromNamespaceAndPath(ScaryWater.MODID, "vanilla_client_sink");
    private static final double SINK_GRAVITY = 0.6;
    private static final double TREADING_RELEASE = 0.1;
    private static final double MOVING_HORIZONTAL_SQR = 0.0001;
    private static final double MOVING_UP = 0.01;
    private static final int SWIM_DAMP_TICKS = 5;
    private static final int ACTION_BAR_SEGMENTS = 20;
    private static final int ACTION_BAR_RESEND_TICKS = 20;

    private VanillaClientSupport() {
    }

    static final class State {
        @Nullable
        Vec3 lastPosition;
        boolean treadingTooHigh;
        boolean sinking;
        int swimDampIn;

        boolean showingXp;
        float sentXpFraction = -1.0F;
        int sentXpTotal;
        int xpIn;
        @Nullable
        ServerBossEvent bossBar;
        int actionBarIn;
        int lastActionBarFilled = -1;
    }

    static void trackMovement(ServerPlayer player, State state) {
        Vec3 position = player.position();
        Vec3 last = state.lastPosition;
        state.lastPosition = position;

        if (last == null) {
            return;
        }

        Vec3 delta = position.subtract(last);
        boolean moving = delta.horizontalDistanceSqr() > MOVING_HORIZONTAL_SQR || delta.y > MOVING_UP;
        player.getPersistentData().putBoolean("ScaryWaterMoving", moving);
    }

    static void enforce(ServerPlayer player, State state, boolean suspended) {
        boolean sink = false;

        if (Config.VANILLA_CLIENT_ENFORCEMENT.getAsBoolean()
                && player.isInWater()
                && !player.onGround()
                && !player.isCreative()
                && !player.isSpectator()
                && !player.getAbilities().flying) {
            sink = exhausted(player, suspended) || treadingTooHigh(player, state);
        } else {
            state.treadingTooHigh = false;
        }

        setSinking(player, state, sink);

        if (sink && player.isSwimming() && exhausted(player, suspended) && --state.swimDampIn <= 0) {
            state.swimDampIn = SWIM_DAMP_TICKS;
            Vec3 motion = player.getDeltaMovement();
            player.setDeltaMovement(motion.x * 0.5, Math.min(motion.y, -0.05), motion.z * 0.5);
            player.hurtMarked = true;
        }
    }

    private static boolean exhausted(ServerPlayer player, boolean suspended) {
        return Config.STAMINA_ENABLED.getAsBoolean()
                && !suspended
                && !player.horizontalCollision
                && !StaminaManager.hasStamina(player);
    }

    private static boolean treadingTooHigh(ServerPlayer player, State state) {
        if (!Config.ENABLED.getAsBoolean() || player.isSwimming()) {
            state.treadingTooHigh = false;
            return false;
        }

        double allowed = Config.ALLOWED_EYE_HEIGHT.get();

        if (state.treadingTooHigh) {
            state.treadingTooHigh = WaterSurface.isTooHighWhileTreading(player, allowed - TREADING_RELEASE);
        } else {
            state.treadingTooHigh = WaterSurface.isTooHighWhileTreading(player, allowed);
        }

        return state.treadingTooHigh;
    }

    private static void setSinking(ServerPlayer player, State state, boolean sink) {
        if (sink == state.sinking) {
            return;
        }

        state.sinking = sink;
        AttributeInstance gravity = player.getAttribute(Attributes.GRAVITY);

        if (gravity == null) {
            return;
        }

        gravity.removeModifier(SINK_MODIFIER);

        if (sink) {
            gravity.addTransientModifier(new AttributeModifier(
                    SINK_MODIFIER, SINK_GRAVITY, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    static void display(ServerPlayer player, State state, boolean suspended) {
        Config.StaminaBarStyle style = Config.VANILLA_CLIENT_STAMINA_BAR.get();
        double stamina = StaminaManager.getStamina(player);
        double max = StaminaManager.getMaxStamina(player);
        boolean show = Config.STAMINA_ENABLED.getAsBoolean()
                && !suspended
                && !player.isCreative()
                && !player.isSpectator()
                && (player.isInWater() || stamina < max);
        float fraction = (float) Math.max(0.0, Math.min(stamina / Math.max(max, 1.0), 1.0));

        showXpBar(player, state, show && style == Config.StaminaBarStyle.XP_BAR, fraction);
        showBossBar(player, state, show && style == Config.StaminaBarStyle.BOSS_BAR, fraction);
        showActionBar(player, state, show && style == Config.StaminaBarStyle.ACTION_BAR, fraction);
    }

    private static void showXpBar(ServerPlayer player, State state, boolean show, float fraction) {
        if (show) {
            boolean changed = !state.showingXp
                    || Math.abs(fraction - state.sentXpFraction) > 0.002F
                    || player.totalExperience != state.sentXpTotal;

            if (changed || --state.xpIn <= 0) {
                player.connection.send(new ClientboundSetExperiencePacket(fraction, player.totalExperience, 0));
                state.sentXpFraction = fraction;
                state.sentXpTotal = player.totalExperience;
                state.xpIn = ACTION_BAR_RESEND_TICKS;
            }

            state.showingXp = true;
        } else if (state.showingXp) {
            restoreXp(player);
            state.showingXp = false;
        }
    }

    private static void restoreXp(ServerPlayer player) {
        player.connection.send(new ClientboundSetExperiencePacket(
                player.experienceProgress, player.totalExperience, player.experienceLevel));
    }

    private static void showBossBar(ServerPlayer player, State state, boolean show, float fraction) {
        if (show) {
            if (state.bossBar == null) {
                state.bossBar = new ServerBossEvent(
                        Component.literal("Swim Stamina"),
                        BossEvent.BossBarColor.BLUE,
                        BossEvent.BossBarOverlay.NOTCHED_10
                );
                state.bossBar.addPlayer(player);
            }

            state.bossBar.setProgress(fraction);
        } else if (state.bossBar != null) {
            state.bossBar.removeAllPlayers();
            state.bossBar = null;
        }
    }

    private static void showActionBar(ServerPlayer player, State state, boolean show, float fraction) {
        if (!show) {
            if (state.lastActionBarFilled >= 0) {
                player.displayClientMessage(Component.empty(), true);
                state.lastActionBarFilled = -1;
            }

            return;
        }

        int filled = Math.round(fraction * ACTION_BAR_SEGMENTS);

        if (filled == state.lastActionBarFilled && --state.actionBarIn > 0) {
            return;
        }

        state.lastActionBarFilled = filled;
        state.actionBarIn = ACTION_BAR_RESEND_TICKS;

        MutableComponent bar = Component.empty()
                .append(Component.literal("|".repeat(filled)).withStyle(ChatFormatting.AQUA))
                .append(Component.literal("|".repeat(ACTION_BAR_SEGMENTS - filled)).withStyle(ChatFormatting.DARK_GRAY));
        player.displayClientMessage(bar, true);
    }

    static void forget(ServerPlayer player, State state) {
        setSinking(player, state, false);

        if (state.showingXp) {
            restoreXp(player);
            state.showingXp = false;
        }

        if (state.bossBar != null) {
            state.bossBar.removeAllPlayers();
            state.bossBar = null;
        }
    }
}
