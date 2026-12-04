package com.pixy.finisher.network;

import com.pixy.finisher.PixyFinisher;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Server -> clients: impact event used for camera shake / zoom. kind 0 = punch, 1 = landing. */
public record FinisherImpactS2C(int sessionId, int kind, double x, double y, double z) implements CustomPayload {
    public static final int KIND_PUNCH = 0;
    public static final int KIND_LANDING = 1;

    public static final CustomPayload.Id<FinisherImpactS2C> ID =
            new CustomPayload.Id<>(PixyFinisher.id("finisher_impact"));
    public static final PacketCodec<PacketByteBuf, FinisherImpactS2C> CODEC =
            PacketCodec.of(FinisherImpactS2C::write, FinisherImpactS2C::read);

    private void write(PacketByteBuf buf) {
        buf.writeVarInt(sessionId);
        buf.writeVarInt(kind);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
    }

    private static FinisherImpactS2C read(PacketByteBuf buf) {
        int session = buf.readVarInt();
        int kind = buf.readVarInt();
        double x = buf.readDouble();
        double y = buf.readDouble();
        double z = buf.readDouble();
        return new FinisherImpactS2C(session, kind, x, y, z);
    }

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
