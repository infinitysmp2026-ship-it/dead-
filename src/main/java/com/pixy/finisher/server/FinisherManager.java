package com.pixy.finisher.server;

import com.pixy.finisher.config.PixyConfig;
import com.pixy.finisher.core.Compat;
import com.pixy.finisher.core.Phase;
import com.pixy.finisher.network.FinisherEndS2C;
import com.pixy.finisher.network.FinisherImpactS2C;
import com.pixy.finisher.network.FinisherPhaseS2C;
import com.pixy.finisher.network.FinisherStartS2C;
import com.pixy.finisher.network.RequestFinisherC2S;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server-authoritative finisher logic.
 * <ul>
 *   <li>The client only ever sends "I want a finisher on player X"; everything else is decided here.</li>
 *   <li>One session per attacker and per target at a time (duplicate activation is rejected).</li>
 *   <li>Phase changes, the punch, knockback, damage, particles and sounds all originate here.</li>
 *   <li>Sessions end safely on disconnect, death, dimension change, invalid state or timeout.</li>
 * </ul>
 * All state is touched only from the server thread.
 */
public final class FinisherManager {
    /** Attacker must reach the target within this many ticks or the finisher is cancelled. */
    private static final int APPROACH_TIMEOUT_TICKS = 100;
    /** Horizontal distance at which the attacker is considered "in grab range". */
    private static final double GRAB_DISTANCE = 1.55;
    /** Distance at which the target is held in front of the attacker during the grab. */
    private static final double HOLD_DISTANCE = 1.2;
    /** Horizontal launch speed of the target. */
    private static final double LAUNCH_HORIZONTAL = 0.95;
    /** Vertical launch speed of the target. */
    private static final double LAUNCH_VERTICAL = 0.42;

    private static final Map<UUID, FinisherSession> BY_ATTACKER = new HashMap<>();
    private static final Map<UUID, FinisherSession> BY_TARGET = new HashMap<>();
    private static final Map<UUID, Integer> COOLDOWN_UNTIL = new HashMap<>();
    private static int nextSessionId = 1;

    private FinisherManager() {
    }

    // ------------------------------------------------------------------ setup

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(FinisherManager::tick);

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                abortInvolving(server, handler.getPlayer().getUuid(), handler.getPlayer().getUuid()));

        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            BY_ATTACKER.clear();
            BY_TARGET.clear();
            COOLDOWN_UNTIL.clear();
        });

        // Participants cannot be interrupted or cheat extra hits in during the cinematic.
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient()) {
                return ActionResult.PASS;
            }
            if (isInSession(player.getUuid()) || isInSession(entity.getUuid())) {
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });

        ServerPlayNetworking.registerGlobalReceiver(RequestFinisherC2S.ID,
                (payload, context) -> handleRequest(context.player(), payload.target()));
    }

    public static boolean isInSession(UUID playerId) {
        return BY_ATTACKER.containsKey(playerId) || BY_TARGET.containsKey(playerId);
    }

    // ------------------------------------------------------------------ request validation

    private static void handleRequest(ServerPlayerEntity attacker, UUID targetUuid) {
        MinecraftServer server = Compat.server(attacker);
        if (server == null || targetUuid == null) {
            return;
        }
        PixyConfig cfg = PixyConfig.get();

        if (isInSession(attacker.getUuid())) {
            fail(attacker, "busy");
            return;
        }
        Integer cooldownEnd = COOLDOWN_UNTIL.get(attacker.getUuid());
        if (cooldownEnd != null && server.getTicks() < cooldownEnd) {
            float seconds = (cooldownEnd - server.getTicks()) / 20.0f;
            attacker.sendMessage(Text.translatable("message.pixy_finisher.cooldown",
                    String.format("%.1f", seconds)), true);
            return;
        }

        ServerPlayerEntity target = server.getPlayerManager().getPlayer(targetUuid);
        if (target == null || target == attacker || target.isCreative() || target.isSpectator()
                || !target.isAlive() || target.isRemoved()) {
            fail(attacker, "invalid_target");
            return;
        }
        if (isInSession(target.getUuid())) {
            fail(attacker, "busy");
            return;
        }
        if (Compat.world(attacker) != Compat.world(target)) {
            fail(attacker, "invalid_target");
            return;
        }
        if (attacker.squaredDistanceTo(target) > cfg.finisherRange * cfg.finisherRange) {
            fail(attacker, "too_far");
            return;
        }
        if (!attacker.canSee(target)) {
            fail(attacker, "no_line_of_sight");
            return;
        }
        if (!canParticipate(attacker) || !canParticipate(target)) {
            fail(attacker, "bad_state");
            return;
        }

        FinisherSession session = new FinisherSession(nextSessionId++, attacker.getUuid(), target.getUuid());
        double dx = target.getX() - attacker.getX();
        double dz = target.getZ() - attacker.getZ();
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-4) {
            float yawRad = attacker.getYaw() * MathHelper.RADIANS_PER_DEGREE;
            session.dirX = -MathHelper.sin(yawRad);
            session.dirZ = MathHelper.cos(yawRad);
        } else {
            session.dirX = (float) (dx / len);
            session.dirZ = (float) (dz / len);
        }
        BY_ATTACKER.put(attacker.getUuid(), session);
        BY_TARGET.put(target.getUuid(), session);

        broadcast(attacker, target, null, new FinisherStartS2C(session.id, attacker.getId(), target.getId(),
                session.dirX, session.dirZ));
        enterPhase(session, attacker, target, Phase.APPROACH, null);
    }

    private static boolean canParticipate(ServerPlayerEntity p) {
        return p.isAlive() && !p.isSpectator() && !p.hasVehicle() && !p.isSleeping()
                && !p.isGliding() && !p.isTouchingWater() && !p.isInLava() && p.isOnGround();
    }

    private static void fail(ServerPlayerEntity player, String key) {
        player.sendMessage(Text.translatable("message.pixy_finisher." + key), true);
    }

    // ------------------------------------------------------------------ tick

    private static void tick(MinecraftServer server) {
        if (BY_ATTACKER.isEmpty()) {
            return;
        }
        for (FinisherSession session : new ArrayList<>(BY_ATTACKER.values())) {
            tickSession(server, session);
        }
    }

    private static void tickSession(MinecraftServer server, FinisherSession s) {
        ServerPlayerEntity attacker = server.getPlayerManager().getPlayer(s.attackerId);
        ServerPlayerEntity target = server.getPlayerManager().getPlayer(s.targetId);
        if (attacker == null || target == null || !attacker.isAlive() || !target.isAlive()
                || attacker.isRemoved() || target.isRemoved() || attacker.isSpectator() || target.isSpectator()
                || Compat.world(attacker) != Compat.world(target)) {
            finish(server, s, attacker, target, true, null);
            return;
        }
        ServerWorld world = Compat.world(attacker);
        PixyConfig cfg = PixyConfig.get();
        s.phaseTick++;

        switch (s.phase) {
            case APPROACH -> {
                double dx = target.getX() - attacker.getX();
                double dz = target.getZ() - attacker.getZ();
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (s.phaseTick > APPROACH_TIMEOUT_TICKS || dist > cfg.finisherRange + 4.0
                        || attacker.hasVehicle() || target.hasVehicle()) {
                    finish(server, s, attacker, target, true, null);
                    return;
                }
                if (dist <= GRAB_DISTANCE && Math.abs(target.getY() - attacker.getY()) < 1.5) {
                    beginGrab(s, attacker, target, dx, dz, dist);
                    enterPhase(s, attacker, target, Phase.GRAB, null);
                }
            }
            case GRAB -> {
                holdTarget(s, target);
                if (s.phaseTick >= s.phaseDuration) {
                    enterPhase(s, attacker, target, Phase.PUNCH, null);
                }
            }
            case PUNCH -> {
                if (!s.struck) {
                    holdTarget(s, target);
                    int strikeTick = Math.round(s.phaseDuration * Phase.STRIKE_FRACTION);
                    if (s.phaseTick >= strikeTick) {
                        strike(s, attacker, target, world);
                    }
                }
                if (s.phaseTick >= s.phaseDuration) {
                    enterPhase(s, attacker, target, Phase.FLIGHT, null);
                }
            }
            case FLIGHT -> {
                FinisherEffects.trail(world, Compat.pos(target));
                if (s.phaseTick >= s.phaseDuration) {
                    enterPhase(s, attacker, target, Phase.KNOCKOUT, world);
                }
            }
            case KNOCKOUT -> {
                if (s.phaseTick % 4 == 0) {
                    FinisherEffects.ambient(world, Compat.pos(target));
                }
                if (s.phaseTick >= s.phaseDuration) {
                    enterPhase(s, attacker, target, Phase.WALK_AWAY, null);
                }
            }
            case WALK_AWAY -> {
                if (s.phaseTick % 6 == 0) {
                    FinisherEffects.ambient(world, Compat.pos(target));
                }
                if (s.phaseTick >= s.phaseDuration) {
                    finish(server, s, attacker, target, false, null);
                }
            }
        }
    }

    /** Places the target directly in front of the attacker, facing them. Skipped if the spot is not free. */
    private static void beginGrab(FinisherSession s, ServerPlayerEntity attacker, ServerPlayerEntity target,
                                  double dx, double dz, double dist) {
        if (dist > 1.0E-4) {
            s.dirX = (float) (dx / dist);
            s.dirZ = (float) (dz / dist);
        }
        double hx = attacker.getX() + s.dirX * HOLD_DISTANCE;
        double hz = attacker.getZ() + s.dirZ * HOLD_DISTANCE;
        double hy = target.getY();
        Vec3d desired = new Vec3d(hx, hy, hz);
        Vec3d offset = desired.subtract(Compat.pos(target));
        boolean free = Compat.world(attacker).isSpaceEmpty(target, target.getBoundingBox().offset(offset));
        Vec3d hold = free ? desired : Compat.pos(target);
        float yaw = yawOf(-s.dirX, -s.dirZ);
        Compat.teleport(target, hold.x, hold.y, hold.z, yaw, 0.0f);
        target.setVelocity(Vec3d.ZERO);
        s.holdPos = hold;
        s.grabbed = true;
    }

    /** Keeps the grabbed target from drifting (e.g. due to lag) while it is being held. */
    private static void holdTarget(FinisherSession s, ServerPlayerEntity target) {
        if (s.holdPos != null && Compat.pos(target).squaredDistanceTo(s.holdPos) > 0.6 * 0.6) {
            Compat.teleport(target, s.holdPos.x, s.holdPos.y, s.holdPos.z, yawOf(-s.dirX, -s.dirZ), 0.0f);
        }
    }

    /** The punch connects: damage (optional, never lethal), launch, effects and camera impact. */
    private static void strike(FinisherSession s, ServerPlayerEntity attacker, ServerPlayerEntity target,
                               ServerWorld world) {
        s.struck = true;
        PixyConfig cfg = PixyConfig.get();
        Vec3d chest = Compat.pos(target).add(0, target.getHeight() * 0.65, 0);

        if (cfg.finisherDamage > 0.0f) {
            float dmg = Math.min(cfg.finisherDamage, target.getHealth() - 1.0f);
            if (dmg > 0.0f) {
                target.damage(world, world.getDamageSources().playerAttack(attacker), dmg);
            }
        }
        target.setVelocity(s.dirX * LAUNCH_HORIZONTAL, LAUNCH_VERTICAL, s.dirZ * LAUNCH_HORIZONTAL);
        target.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(target));

        FinisherEffects.punchImpact(world, chest, s.dirX, s.dirZ);
        broadcast(attacker, target, null,
                new FinisherImpactS2C(s.id, FinisherImpactS2C.KIND_PUNCH, chest.x, chest.y, chest.z));
    }

    // ------------------------------------------------------------------ phases / lifecycle

    private static void enterPhase(FinisherSession s, ServerPlayerEntity attacker, ServerPlayerEntity target,
                                   Phase phase, ServerWorld landingWorld) {
        s.phase = phase;
        s.phaseTick = 0;
        s.phaseDuration = phase.ticks(PixyConfig.get().animationDurationTicks);
        broadcast(attacker, target, null,
                new FinisherPhaseS2C(s.id, phase.ordinal(), s.phaseDuration, s.dirX, s.dirZ));

        if (phase == Phase.KNOCKOUT && landingWorld != null) {
            // Stop any residual sliding, then play the landing burst.
            target.setVelocity(Vec3d.ZERO);
                target.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(target));
            Vec3d pos = Compat.pos(target);
            FinisherEffects.landingBurst(landingWorld, pos);
            broadcast(attacker, target, null,
                    new FinisherImpactS2C(s.id, FinisherImpactS2C.KIND_LANDING, pos.x, pos.y + 0.3, pos.z));
        }
    }

    private static void abortInvolving(MinecraftServer server, UUID playerId, UUID exclude) {
        FinisherSession s = BY_ATTACKER.get(playerId);
        if (s == null) {
            s = BY_TARGET.get(playerId);
        }
        if (s == null) {
            return;
        }
        ServerPlayerEntity a = server.getPlayerManager().getPlayer(s.attackerId);
        ServerPlayerEntity t = server.getPlayerManager().getPlayer(s.targetId);
        finish(server, s, a, t, true, exclude);
    }

    /** Ends a session: tells clients to release control, applies cooldown, cleans up. */
    private static void finish(MinecraftServer server, FinisherSession s, ServerPlayerEntity attacker,
                               ServerPlayerEntity target, boolean aborted, UUID exclude) {
        if (BY_ATTACKER.remove(s.attackerId) == null) {
            return; // already finished
        }
        BY_TARGET.remove(s.targetId);

        broadcast(attacker, target, exclude, new FinisherEndS2C(s.id));

        if (target != null && target.isAlive() && s.struck) {
            target.setVelocity(Vec3d.ZERO);
        }
        if (s.grabbed || !aborted) {
            COOLDOWN_UNTIL.put(s.attackerId, server.getTicks() + PixyConfig.get().cooldownTicks());
        }
        if (aborted && attacker != null && !s.attackerId.equals(exclude)) {
            attacker.sendMessage(Text.translatable("message.pixy_finisher.aborted"), true);
        }
        if (COOLDOWN_UNTIL.size() > 256) {
            COOLDOWN_UNTIL.values().removeIf(end -> end <= server.getTicks());
        }
    }

    // ------------------------------------------------------------------ helpers

    private static void broadcast(ServerPlayerEntity attacker, ServerPlayerEntity target, UUID exclude,
                                  CustomPayload payload) {
        Set<ServerPlayerEntity> recipients = new HashSet<>();
        if (attacker != null) {
            recipients.add(attacker);
            recipients.addAll(PlayerLookup.tracking(attacker));
        }
        if (target != null) {
            recipients.add(target);
            recipients.addAll(PlayerLookup.tracking(target));
        }
        for (ServerPlayerEntity p : recipients) {
            if (p.getUuid().equals(exclude)) {
                continue;
            }
            if (ServerPlayNetworking.canSend(p, payload.getId())) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    /** Minecraft yaw (degrees) for a horizontal direction vector. */
    private static float yawOf(double dx, double dz) {
        return (float) (MathHelper.atan2(dz, dx) * 180.0 / Math.PI) - 90.0f;
    }
}
