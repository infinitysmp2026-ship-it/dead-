package com.pixy.finisher.network;

import com.pixy.finisher.PixyFinisher;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Server -> clients: the session ended (completed or aborted). Clients must release all control. */
public record FinisherEndS2C(int sessionId) implements CustomPayload {
    public static final CustomPayload.Id<FinisherEndS2C> ID =
            new CustomPayload.Id<>(PixyFinisher.id("finisher_end"));
    public static final PacketCodec<PacketByteBuf, FinisherEndS2C> CODEC =
            PacketCodec.of(FinisherEndS2C::write, FinisherEndS2C::read);

    private void write(PacketByteBuf buf) {
        buf.writeVarInt(sessionId);
    }

    private static FinisherEndS2C read(PacketByteBuf buf) {
        return new FinisherEndS2C(buf.readVarInt());
    }

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
