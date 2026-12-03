package net.modzyyy.scarywater.client.rendering.water;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.modzyyy.scarywater.ClientConfig;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;

public final class WaterBlockGrid {
    static final int SIZE_XZ = 64;
    static final int SIZE_Y = 32;
    static final int TILES_X = 8;
    private static final int TEXTURE_WIDTH = SIZE_XZ * TILES_X;
    private static final int TEXTURE_HEIGHT = SIZE_XZ * (SIZE_Y / TILES_X);

    static final byte OPEN = 0;
    static final byte OCCLUDES = 2;
    static final byte UNKNOWN = 3;
    static final byte SOLID_OPEN = 4;
    static final int WATER_BASE = 16;
    static final int WATER_ABOVE_BIT = 64;

    private static final int REBUILD_DISTANCE_XZ = 6;
    private static final int REBUILD_DISTANCE_Y = 6;
    private static final int REFRESH_TICKS = 20;
    private static final int ROWS_PER_FRAME = 8;

    private static final byte[] building = new byte[TEXTURE_WIDTH * TEXTURE_HEIGHT];
    private static final ByteBuffer upload = BufferUtils.createByteBuffer(TEXTURE_WIDTH * TEXTURE_HEIGHT);

    private static int texture = -1;
    private static boolean hasData = false;
    private static int originX;
    private static int originY;
    private static int originZ;

    private static boolean inProgress = false;
    private static int buildOriginX;
    private static int buildOriginY;
    private static int buildOriginZ;
    private static int buildRow;
    private static long lastBuildTime;

    @Nullable
    private static ClientLevel lastLevel;

    private WaterBlockGrid() {
    }

    static int texture() {
        return hasData ? texture : 0;
    }

    static void writeParams(Camera camera, float[] out, boolean enabled, ClientConfig.WaterThicknessMode mode) {
        Vec3 position = camera.getPosition();
        out[0] = (float) (originX - position.x);
        out[1] = (float) (originY - position.y);
        out[2] = (float) (originZ - position.z);
        if (!enabled || !hasData) {
            out[3] = 0.0F;
        } else {
            out[3] = switch (mode) {
                case OFF -> 1.0F;
                case SIDES_ONLY -> 2.0F;
                case FULL -> 3.0F;
            };
        }
    }

    static void update(Camera camera, @Nullable ClientLevel level) {
        if (level != lastLevel) {
            lastLevel = level;
            hasData = false;
            inProgress = false;
        }

        if (level == null) {
            return;
        }

        Vec3 position = camera.getPosition();
        int cameraX = (int) Math.floor(position.x);
        int cameraY = (int) Math.floor(position.y);
        int cameraZ = (int) Math.floor(position.z);
        long now = level.getGameTime();

        if (!inProgress) {
            boolean moved = !hasData
                    || Math.abs(cameraX - (originX + SIZE_XZ / 2)) > REBUILD_DISTANCE_XZ
                    || Math.abs(cameraZ - (originZ + SIZE_XZ / 2)) > REBUILD_DISTANCE_XZ
                    || Math.abs(cameraY - (originY + SIZE_Y / 2)) > REBUILD_DISTANCE_Y;
            boolean stale = now - lastBuildTime > REFRESH_TICKS || now < lastBuildTime;

            if (!moved && !stale) {
                return;
            }

            inProgress = true;
            buildOriginX = cameraX - SIZE_XZ / 2;
            buildOriginY = cameraY - SIZE_Y / 2;
            buildOriginZ = cameraZ - SIZE_XZ / 2;
            buildRow = 0;
        }

        int endRow = Math.min(SIZE_XZ, buildRow + ROWS_PER_FRAME);

        for (int z = buildRow; z < endRow; z++) {
            buildRow(level, z);
        }

        buildRow = endRow;

        if (buildRow == SIZE_XZ) {
            uploadTexture();
            originX = buildOriginX;
            originY = buildOriginY;
            originZ = buildOriginZ;
            hasData = true;
            inProgress = false;
            lastBuildTime = now;
        }
    }

    private static void buildRow(ClientLevel level, int z) {
        int worldZ = buildOriginZ + z;
        int minY = level.getMinBuildHeight();
        int maxY = level.getMaxBuildHeight();
        int minSection = level.getMinSection();

        for (int x = 0; x < SIZE_XZ; x++) {
            int worldX = buildOriginX + x;
            int chunkX = worldX >> 4;
            int chunkZ = worldZ >> 4;

            if (!level.hasChunk(chunkX, chunkZ)) {
                for (int y = 0; y < SIZE_Y; y++) {
                    set(x, y, z, UNKNOWN);
                }
                continue;
            }

            LevelChunk chunk = level.getChunk(chunkX, chunkZ);
            LevelChunkSection[] sections = chunk.getSections();
            boolean aboveIsWater = false;

            for (int y = SIZE_Y - 1; y >= 0; y--) {
                int worldY = buildOriginY + y;

                if (worldY < minY || worldY >= maxY) {
                    set(x, y, z, UNKNOWN);
                    aboveIsWater = false;
                    continue;
                }

                int index = (worldY >> 4) - minSection;

                if (index < 0 || index >= sections.length) {
                    set(x, y, z, UNKNOWN);
                    aboveIsWater = false;
                    continue;
                }

                LevelChunkSection section = sections[index];

                if (section.hasOnlyAir()) {
                    set(x, y, z, OPEN);
                    aboveIsWater = false;
                    continue;
                }

                byte value = classify(section.getBlockState(worldX & 15, worldY & 15, worldZ & 15));
                boolean isWater = value >= WATER_BASE;
                if (isWater && aboveIsWater) {
                    value = (byte) (value | WATER_ABOVE_BIT);
                }
                set(x, y, z, value);
                aboveIsWater = isWater;
            }
        }
    }

    private static byte classify(BlockState state) {
        FluidState fluid = state.getFluidState();

        if (fluid.is(FluidTags.WATER)) {
            return (byte) (WATER_BASE + Math.max(1, Math.min(8, fluid.getAmount())));
        }

        if (state.canOcclude()) {
            return OCCLUDES;
        }

        return state.isSolid() ? SOLID_OPEN : OPEN;
    }

    private static void set(int x, int y, int z, byte value) {
        int texelX = (y % TILES_X) * SIZE_XZ + x;
        int texelY = (y / TILES_X) * SIZE_XZ + z;
        building[texelY * TEXTURE_WIDTH + texelX] = value;
    }

    private static void uploadTexture() {
        upload.clear();
        upload.put(building);
        upload.flip();

        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

        if (texture < 0) {
            texture = GlStateManager._genTexture();
            GlStateManager._bindTexture(texture);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_R8, TEXTURE_WIDTH, TEXTURE_HEIGHT, 0,
                    GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        } else {
            GlStateManager._bindTexture(texture);
        }

        GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 1);
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, TEXTURE_WIDTH, TEXTURE_HEIGHT,
                GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, upload);
        GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 4);

        GlStateManager._bindTexture(previous);
    }
}
