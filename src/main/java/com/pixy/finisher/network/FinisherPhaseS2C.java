package com.pixy.finisher.network;

import com.pixy.finisher.PixyFinisher;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Server -> clients: the session entered a new phase. Keeps all clients locked to the server timeline. */
public record FinisherPhaseS2C(int sessionId, int phaseId, int durationTicks, float dirX, float dirZ)
        implements CustomPayload {
    public static final CustomPayload.Id<FinisherPhaseS2C> ID =
            new CustomPayload.Id<>(PixyFinisher.id("finisher_phase"));
    public static final PacketCodec<PacketByteBuf, FinisherPhaseS2C> CODEC =
            PacketCodec.of(FinisherPhaseS2C::write, FinisherPhaseS2C::read);

    private void write(PacketByteBuf buf) {
        buf.writeVarInt(sessionId);
        buf.writeVarInt(phaseId);
        buf.writeVarInt(durationTicks);
        buf.writeFloat(dirX);
        buf.writeFloat(dirZ);
    }

    private static FinisherPhaseS2C read(PacketByteBuf buf) {
        int session = buf.readVarInt();
        int phase = buf.readVarInt();
        int duration = buf.readVarInt();
        float dx = buf.readFloat();
        float dz = buf.readFloat();
        return new FinisherPhaseS2C(session, phase, duration, dx, dz);
    }

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
