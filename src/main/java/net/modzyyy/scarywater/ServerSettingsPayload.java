package net.modzyyy.scarywater;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ServerSettingsPayload(
        double boatWaterSpeed,
        double boatLandSpeed,
        boolean staminaEnabled,
        boolean treadingEnabled,
        double allowedEyeHeight
) implements CustomPacketPayload {
    public static final Type<ServerSettingsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ScaryWater.MODID, "server_settings"));

    public static final StreamCodec<ByteBuf, ServerSettingsPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.DOUBLE,
                    ServerSettingsPayload::boatWaterSpeed,
                    ByteBufCodecs.DOUBLE,
                    ServerSettingsPayload::boatLandSpeed,
                    ByteBufCodecs.BOOL,
                    ServerSettingsPayload::staminaEnabled,
                    ByteBufCodecs.BOOL,
                    ServerSettingsPayload::treadingEnabled,
                    ByteBufCodecs.DOUBLE,
                    ServerSettingsPayload::allowedEyeHeight,
                    ServerSettingsPayload::new
            );

    static ServerSettingsPayload fromConfig() {
        return new ServerSettingsPayload(
                Config.BOAT_WATER_SPEED.get(),
                Config.BOAT_LAND_SPEED.get(),
                Config.STAMINA_ENABLED.getAsBoolean(),
                Config.ENABLED.getAsBoolean(),
                Config.ALLOWED_EYE_HEIGHT.get()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
