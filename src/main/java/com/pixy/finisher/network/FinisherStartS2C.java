package com.pixy.finisher.network;

import com.pixy.finisher.PixyFinisher;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Server -> clients: a finisher session begins (entering the APPROACH phase). */
public record FinisherStartS2C(int sessionId, int attackerId, int targetId, float dirX, float dirZ)
        implements CustomPayload {
    public static final CustomPayload.Id<FinisherStartS2C> ID =
            new CustomPayload.Id<>(PixyFinisher.id("finisher_start"));
    public static final PacketCodec<PacketByteBuf, FinisherStartS2C> CODEC =
            PacketCodec.of(FinisherStartS2C::write, FinisherStartS2C::read);

    private void write(PacketByteBuf buf) {
        buf.writeVarInt(sessionId);
        buf.writeVarInt(attackerId);
        buf.writeVarInt(targetId);
        buf.writeFloat(dirX);
        buf.writeFloat(dirZ);
    }

    private static FinisherStartS2C read(PacketByteBuf buf) {
        int session = buf.readVarInt();
        int attacker = buf.readVarInt();
        int target = buf.readVarInt();
        float dx = buf.readFloat();
        float dz = buf.readFloat();
        return new FinisherStartS2C(session, attacker, target, dx, dz);
    }

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
