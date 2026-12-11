package net.modzyyy.scarywater;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;

public final class WaterSurface {
    private WaterSurface() {
    }

    public static double highestAround(Player player) {
        AABB box = player.getBoundingBox();

        int minX = (int) Math.floor(box.minX);
        int maxX = (int) Math.floor(box.maxX);
        int minZ = (int) Math.floor(box.minZ);
        int maxZ = (int) Math.floor(box.maxZ);
        int minY = (int) Math.floor(box.minY) - 1;
        int maxY = (int) Math.ceil(box.maxY) + 1;

        double highestSurface = Double.NaN;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    pos.set(x, y, z);
                    FluidState fluid = player.level().getFluidState(pos);

                    if (fluid.is(FluidTags.WATER)) {
                        double surface = y + fluid.getHeight(player.level(), pos);

                        if (Double.isNaN(highestSurface) || surface > highestSurface) {
                            highestSurface = surface;
                        }
                    }
                }
            }
        }

        return highestSurface;
    }

    public static boolean isTooHighWhileTreading(Player player, double allowedEyeHeight) {
        if (player.horizontalCollision) {
            return false;
        }

        double surface = highestAround(player);
        return !Double.isNaN(surface) && player.getEyeY() > surface + allowedEyeHeight;
    }
}
