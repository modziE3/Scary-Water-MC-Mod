package net.modzyyy.scarywater.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.modzyyy.scarywater.ClientConfig;
import net.modzyyy.scarywater.ClientStaminaManager;
import net.modzyyy.scarywater.Config;
import net.modzyyy.scarywater.ServerSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class GuiMixin {
    @Unique
    private static final ResourceLocation SCARYWATER$BAR_BACKGROUND =
            ResourceLocation.withDefaultNamespace("hud/experience_bar_background");

    @Unique
    private static final int SCARYWATER$DEFAULT_COLOUR = 0x03C0FF;

    @Inject(
            method = "renderExperienceLevel",
            at = @At("HEAD"),
            cancellable = true
    )
    private void scarywater$cancelExpLevelForStaminaBar(
            GuiGraphics guiGraphics,
            DeltaTracker deltaTracker,
            CallbackInfo ci
    ) {
        if (scarywater$showStamina()) {
            ci.cancel();
        }
    }

    @Inject(
            method = "renderExperienceBar",
            at = @At("HEAD"),
            cancellable = true
    )
    private void scarywater$renderStaminaBar(
            GuiGraphics guiGraphics,
            int x,
            CallbackInfo ci
    ) {
        if (!scarywater$showStamina()) {
            return;
        }

        int y = guiGraphics.guiHeight() - 32 + 3;
        scarywater$drawBar(guiGraphics, x, y, ClientStaminaManager.getStamina(), ClientStaminaManager.getMaxStamina());
        ci.cancel();
    }

    @Unique
    private static boolean scarywater$showStamina() {
        Player player = Minecraft.getInstance().player;

        if (player == null || player.isCreative() || player.isSpectator()) {
            return false;
        }

        if (!ServerSettings.staminaEnabled(true) || ClientStaminaManager.isSuspended()) {
            return false;
        }

        return player.isInWater() || ClientStaminaManager.getStamina() < ClientStaminaManager.getMaxStamina();
    }

    @Unique
    private static void scarywater$drawBar(GuiGraphics graphics, int x, int y, double stamina, double maxStamina) {
        int filled = (int) Math.round(stamina / Math.max(maxStamina, 1.0) * 182.0);
        filled = Math.max(0, Math.min(filled, 182));

        RenderSystem.enableBlend();
        graphics.blitSprite(SCARYWATER$BAR_BACKGROUND, x, y, 182, 5);

        if (filled > 0) {
            int colour = ClientConfig.parseHexColor(Config.STAMINA_COLOR.get(), SCARYWATER$DEFAULT_COLOUR);
            int rim = 0xFF000000 | scarywater$shade(colour, 0.55F);
            int body = 0xFF000000 | colour;
            int highlight = 0xFF000000 | scarywater$tint(colour, 0.35F);

            graphics.fill(x, y, x + filled, y + 5, rim);
            graphics.fill(x + 1, y + 1, x + filled - 1, y + 2, highlight);
            graphics.fill(x + 1, y + 2, x + filled - 1, y + 4, body);
        }

        RenderSystem.disableBlend();
    }

    @Unique
    private static int scarywater$shade(int rgb, float keep) {
        int r = (int) (((rgb >> 16) & 0xFF) * keep);
        int g = (int) (((rgb >> 8) & 0xFF) * keep);
        int b = (int) ((rgb & 0xFF) * keep);
        return (r << 16) | (g << 8) | b;
    }

    @Unique
    private static int scarywater$tint(int rgb, float amount) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        r += (int) ((255 - r) * amount);
        g += (int) ((255 - g) * amount);
        b += (int) ((255 - b) * amount);
        return (r << 16) | (g << 8) | b;
    }
}
