package net.modzyyy.scarywater.client.rendering.water;

import com.mojang.blaze3d.platform.GlStateManager;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.modzyyy.scarywater.ClientConfig;
import net.modzyyy.scarywater.ScaryWater;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;
import java.util.function.Predicate;

public final class ShoreDistanceField {
    static final int SIZE = 192;
    static final float MAX_DISTANCE = 16.0F;

    private static final int REBUILD_DISTANCE = 32;
    private static final int REFRESH_TICKS = 100;
    private static final int ROWS_PER_FRAME = 16;
    private static final float DIAGONAL = 1.4142135F;
    private static final int MAX_SCAN = 64;

    private static final int LAND = Integer.MIN_VALUE;
    private static final int UNKNOWN = Integer.MAX_VALUE;
    private static final byte UNKNOWN_BYTE = (byte) 255;

    private static final Predicate<BlockState> HAS_WATER = state -> state.getFluidState().is(FluidTags.WATER);

    private static final int[] surfaceLevel = new int[SIZE * SIZE];
    private static final float[] distance = new float[SIZE * SIZE];
    private static final int[] shownLevel = new int[SIZE * SIZE];
    private static final float[] shownDistance = new float[SIZE * SIZE];
    private static final int CHANGE_LOG_RADIUS = 48;
    private static final int MAX_CHANGE_LOGS = 20;
    private static int changeLogs = 0;
    private static final ByteBuffer upload = BufferUtils.createByteBuffer(SIZE * SIZE * 2);
    private static final Long2BooleanOpenHashMap sectionHasWater = new Long2BooleanOpenHashMap();

    private static int texture = -1;
    private static boolean hasData = false;
    private static boolean hasShownData = false;
    private static int originX;
    private static int originZ;

    private static boolean building = false;
    private static int buildOriginX;
    private static int buildOriginZ;
    private static int buildRow;
    private static long lastBuildTime;

    @Nullable
    private static ClientLevel lastLevel;

    private ShoreDistanceField() {
    }

    static int texture() {
        return hasData ? texture : 0;
    }

    static void writeParams(Camera camera, float[] out) {
        Vec3 camera3 = camera.getPosition();
        out[0] = (float) (originX - camera3.x);
        out[1] = (float) (originZ - camera3.z);
        out[2] = 1.0F / SIZE;
        out[3] = hasData ? 1.0F : 0.0F;
    }

    static void update(Camera camera, @Nullable ClientLevel level) {
        if (level != lastLevel) {
            lastLevel = level;
            hasData = false;
            hasShownData = false;
            building = false;
        }

        if (level == null) {
            return;
        }

        Vec3 position = camera.getPosition();
        int cameraX = (int) Math.floor(position.x);
        int cameraZ = (int) Math.floor(position.z);
        long now = level.getGameTime();

        if (!building) {
            boolean moved = !hasData
                    || Math.abs(cameraX - (originX + SIZE / 2)) > REBUILD_DISTANCE
                    || Math.abs(cameraZ - (originZ + SIZE / 2)) > REBUILD_DISTANCE;
            boolean stale = now - lastBuildTime > REFRESH_TICKS || now < lastBuildTime;

            if (!moved && !stale) {
                return;
            }

            building = true;
            buildOriginX = cameraX - SIZE / 2;
            buildOriginZ = cameraZ - SIZE / 2;
            buildRow = 0;
            sectionHasWater.clear();
        }

        int endRow = Math.min(SIZE, buildRow + ROWS_PER_FRAME);

        for (int row = buildRow; row < endRow; row++) {
            int z = buildOriginZ + row;
            int chunkZ = z >> 4;
            int lastChunkX = 0;
            LevelChunk cachedChunk = null;

            for (int column = 0; column < SIZE; column++) {
                int x = buildOriginX + column;
                int chunkX = x >> 4;

                if (column == 0 || chunkX != lastChunkX) {
                    lastChunkX = chunkX;
                    cachedChunk = level.hasChunk(chunkX, chunkZ) ? level.getChunk(chunkX, chunkZ) : null;
                }

                surfaceLevel[row * SIZE + column] = cachedChunk == null
                        ? UNKNOWN
                        : waterSurface(level, cachedChunk, chunkX, chunkZ, x, z);
            }
        }

        buildRow = endRow;

        if (buildRow == SIZE) {
            computeDistances();

            if (ClientConfig.SPEC.isLoaded()
                    && ClientConfig.DEBUG_WATER_FOG.getAsBoolean()
                    && changeLogs < MAX_CHANGE_LOGS) {
                if (hasShownData) {
                    logChanges(cameraX, cameraZ);
                } else {
                    hasShownData = true;
                }

                System.arraycopy(surfaceLevel, 0, shownLevel, 0, surfaceLevel.length);
                System.arraycopy(distance, 0, shownDistance, 0, distance.length);
            }

            fillUpload();
            uploadTexture();
            originX = buildOriginX;
            originZ = buildOriginZ;
            hasData = true;
            building = false;
            lastBuildTime = now;
        }
    }

    private static void logChanges(int cameraX, int cameraZ) {
        if (changeLogs >= MAX_CHANGE_LOGS) {
            return;
        }

        int changedLevel = 0;
        int changedDistance = 0;
        String example = null;

        for (int z = cameraZ - CHANGE_LOG_RADIUS; z <= cameraZ + CHANGE_LOG_RADIUS; z++) {
            for (int x = cameraX - CHANGE_LOG_RADIUS; x <= cameraX + CHANGE_LOG_RADIUS; x++) {
                int newRow = z - buildOriginZ;
                int newColumn = x - buildOriginX;
                int oldRow = z - originZ;
                int oldColumn = x - originX;

                if (newRow < 0 || newRow >= SIZE || newColumn < 0 || newColumn >= SIZE
                        || oldRow < 0 || oldRow >= SIZE || oldColumn < 0 || oldColumn >= SIZE) {
                    continue;
                }

                int now = surfaceLevel[newRow * SIZE + newColumn];
                int before = shownLevel[oldRow * SIZE + oldColumn];
                float nowDistance = Math.min(distance[newRow * SIZE + newColumn], MAX_DISTANCE);
                float beforeDistance = Math.min(shownDistance[oldRow * SIZE + oldColumn], MAX_DISTANCE);

                if (now != before) {
                    changedLevel++;
                } else if (Math.abs(nowDistance - beforeDistance) > 0.01F) {
                    changedDistance++;
                } else {
                    continue;
                }

                if (example == null) {
                    example = "x=" + x + " z=" + z + " level " + describe(before) + " -> " + describe(now)
                            + ", distance " + beforeDistance + " -> " + nowDistance;
                }
            }
        }

        if (changedLevel + changedDistance > 0) {
            changeLogs++;
            ScaryWater.LOGGER.info("[Scary Water] Shore map rebuild changed {} columns' water level and {} columns' "
                    + "distance within {} blocks of the camera (x={}, z={}); e.g. {}",
                    changedLevel, changedDistance, CHANGE_LOG_RADIUS, cameraX, cameraZ, example);
        }
    }

    private static String describe(int surface) {
        return surface == LAND ? "land" : surface == UNKNOWN ? "unknown" : Integer.toString(surface);
    }

    private static int waterSurface(ClientLevel level, LevelChunk chunk, int chunkX, int chunkZ, int x, int z) {
        LevelChunkSection[] sections = chunk.getSections();
        int minSection = level.getMinSection();
        int localX = x & 15;
        int localZ = z & 15;

        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        int bottom = Math.max(level.getMinBuildHeight(), top - MAX_SCAN);

        for (int y = top; y >= bottom; y--) {
            int index = (y >> 4) - minSection;

            if (index < 0 || index >= sections.length) {
                continue;
            }

            LevelChunkSection section = sections[index];

            if (!mayHaveWater(chunkX, chunkZ, index, section)) {
                y = (y >> 4) << 4;
                continue;
            }

            if (section.getBlockState(localX, y & 15, localZ).getFluidState().is(FluidTags.WATER)) {
                return y;
            }
        }

        return LAND;
    }

    private static boolean mayHaveWater(int chunkX, int chunkZ, int index, LevelChunkSection section) {
        if (section.hasOnlyAir()) {
            return false;
        }

        long key = ((long) chunkX & 0xFFFFFFL) | (((long) chunkZ & 0xFFFFFFL) << 24) | ((long) index << 48);

        if (sectionHasWater.containsKey(key)) {
            return sectionHasWater.get(key);
        }

        boolean water = section.maybeHas(HAS_WATER);
        sectionHasWater.put(key, water);
        return water;
    }

    private static boolean sameWater(int a, int b) {
        return b != LAND && (a == b || a == UNKNOWN || b == UNKNOWN);
    }

    private static void computeDistances() {
        float far = MAX_DISTANCE * 4.0F;

        for (int i = 0; i < surfaceLevel.length; i++) {
            distance[i] = surfaceLevel[i] == LAND ? 0.0F : far;
        }

        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                int i = z * SIZE + x;

                if (surfaceLevel[i] == LAND) {
                    continue;
                }

                float d = distance[i];

                if (x > 0) {
                    d = Math.min(d, step(i, i - 1, 1.0F));
                }

                if (z > 0) {
                    d = Math.min(d, step(i, i - SIZE, 1.0F));

                    if (x > 0) {
                        d = Math.min(d, step(i, i - SIZE - 1, DIAGONAL));
                    }

                    if (x < SIZE - 1) {
                        d = Math.min(d, step(i, i - SIZE + 1, DIAGONAL));
                    }
                }

                distance[i] = d;
            }
        }

        for (int z = SIZE - 1; z >= 0; z--) {
            for (int x = SIZE - 1; x >= 0; x--) {
                int i = z * SIZE + x;

                if (surfaceLevel[i] == LAND) {
                    continue;
                }

                float d = distance[i];

                if (x < SIZE - 1) {
                    d = Math.min(d, step(i, i + 1, 1.0F));
                }

                if (z < SIZE - 1) {
                    d = Math.min(d, step(i, i + SIZE, 1.0F));

                    if (x < SIZE - 1) {
                        d = Math.min(d, step(i, i + SIZE + 1, DIAGONAL));
                    }

                    if (x > 0) {
                        d = Math.min(d, step(i, i + SIZE - 1, DIAGONAL));
                    }
                }

                distance[i] = d;
            }
        }
    }

    private static float step(int i, int n, float weight) {
        return sameWater(surfaceLevel[i], surfaceLevel[n]) ? distance[n] + weight : weight;
    }

    private static void fillUpload() {
        upload.clear();

        for (int i = 0; i < SIZE * SIZE; i++) {
            upload.put((byte) Math.round(Math.min(distance[i], MAX_DISTANCE) / MAX_DISTANCE * 255.0F));
            upload.put(levelByte(surfaceLevel[i]));
        }

        upload.flip();
    }

    private static byte levelByte(int surface) {
        if (surface == LAND) {
            return 0;
        }

        if (surface == UNKNOWN) {
            return UNKNOWN_BYTE;
        }

        int value = surface & 0xFF;
        return (byte) (value == 255 ? 254 : value);
    }

    private static void uploadTexture() {
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

        if (texture < 0) {
            texture = GlStateManager._genTexture();
            GlStateManager._bindTexture(texture);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RG8, SIZE, SIZE, 0,
                    GL30.GL_RG, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        } else {
            GlStateManager._bindTexture(texture);
        }

        GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 1);
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, SIZE, SIZE,
                GL30.GL_RG, GL11.GL_UNSIGNED_BYTE, upload);
        GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 4);

        GlStateManager._bindTexture(previous);
    }
}
