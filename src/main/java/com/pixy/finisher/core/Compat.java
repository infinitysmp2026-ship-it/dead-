package com.pixy.finisher.core;

import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/** Version-sensitive Minecraft calls live here so a future mapping change needs a one-line fix. */
public final class Compat {
    private Compat() {
    }

    public static ServerWorld world(ServerPlayerEntity player) {
        return player.getEntityWorld();
    }

    public static MinecraftServer server(ServerPlayerEntity player) {
        return player.getEntityWorld().getServer();
    }

    /** Entity position (renamed from getPos in 1.21.9). */
    public static Vec3d pos(Entity entity) {
        return entity.getEntityPos();
    }

    public static void teleport(ServerPlayerEntity player, double x, double y, double z, float yaw, float pitch) {
        player.networkHandler.requestTeleport(x, y, z, yaw, pitch);
    }
}
