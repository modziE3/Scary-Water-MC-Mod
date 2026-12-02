package net.modzyyy.scarywater.client.rendering.water;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.modzyyy.scarywater.ClientConfig;
import org.joml.Vector3f;

public final class WaterSurfaceClip {
    private static final double NEAR_PLANE = 0.05;
    private static final double FOV_HEADROOM = 30.0;
    private static final double SAFETY = 0.005;

    private static final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

    private WaterSurfaceClip() {
    }

    public static double adjustedY(Camera camera, BlockGetter level) {
        Vec3 position = camera.getPosition();

        if (!ClientConfig.SPEC.isLoaded() || !ClientConfig.FIX_SURFACE_CLIPPING.getAsBoolean()) {
            return position.y;
        }

        double reach = nearPlaneVerticalReach(camera);
        double y = position.y;
        int x = Mth.floor(position.x);
        int z = Mth.floor(position.z);

        for (int blockY = Mth.floor(y - reach); blockY <= Mth.floor(y + reach); blockY++) {
            pos.set(x, blockY, z);
            FluidState fluid = level.getFluidState(pos);

            if (!fluid.is(FluidTags.WATER)) {
                continue;
            }

            pos.setY(blockY + 1);
            if (level.getFluidState(pos).is(FluidTags.WATER)) {
                continue;
            }

            pos.setY(blockY);
            double surface = blockY + fluid.getHeight(level, pos);
            double offset = y - surface;

            if (Math.abs(offset) < reach) {
                return offset >= 0.0 ? surface + reach : surface - reach;
            }
        }

        return y;
    }

    private static double nearPlaneVerticalReach(Camera camera) {
        Minecraft minecraft = Minecraft.getInstance();
        double fov = Math.min(minecraft.options.fov().get() + FOV_HEADROOM, 170.0);
        double tanVertical = Math.tan(Math.toRadians(fov / 2.0));

        Window window = minecraft.getWindow();
        double aspect = (double) window.getWidth() / Math.max(1, window.getHeight());
        double tanHorizontal = tanVertical * aspect;

        Vector3f look = camera.getLookVector();
        Vector3f up = camera.getUpVector();
        Vector3f left = camera.getLeftVector();

        return NEAR_PLANE * (Math.abs(look.y()) + tanVertical * Math.abs(up.y()) + tanHorizontal * Math.abs(left.y()))
                + SAFETY;
    }
}
