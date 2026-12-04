package com.pixy.finisher.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

/** Registers all payload types. Must run on both sides, before any packet is sent. */
public final class FinisherNetworking {
    private FinisherNetworking() {
    }

    public static void registerPayloads() {
        PayloadTypeRegistry.playC2S().register(RequestFinisherC2S.ID, RequestFinisherC2S.CODEC);
        PayloadTypeRegistry.playS2C().register(FinisherStartS2C.ID, FinisherStartS2C.CODEC);
        PayloadTypeRegistry.playS2C().register(FinisherPhaseS2C.ID, FinisherPhaseS2C.CODEC);
        PayloadTypeRegistry.playS2C().register(FinisherEndS2C.ID, FinisherEndS2C.CODEC);
        PayloadTypeRegistry.playS2C().register(FinisherImpactS2C.ID, FinisherImpactS2C.CODEC);
    }
}
