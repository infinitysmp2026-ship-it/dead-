package com.pixy.finisher.network;

import com.pixy.finisher.PixyFinisher;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

import java.util.UUID;

/** Client -> server: "please execute a finisher on this player". The server validates everything. */
public record RequestFinisherC2S(UUID target) implements CustomPayload {
    public static final CustomPayload.Id<RequestFinisherC2S> ID =
            new CustomPayload.Id<>(PixyFinisher.id("request_finisher"));
    public static final PacketCodec<PacketByteBuf, RequestFinisherC2S> CODEC =
            PacketCodec.of(RequestFinisherC2S::write, RequestFinisherC2S::read);

    private void write(PacketByteBuf buf) {
        buf.writeUuid(target);
    }

    private static RequestFinisherC2S read(PacketByteBuf buf) {
        return new RequestFinisherC2S(buf.readUuid());
    }

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
