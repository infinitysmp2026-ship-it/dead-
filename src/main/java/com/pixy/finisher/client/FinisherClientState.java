package com.pixy.finisher.client;

import com.pixy.finisher.config.PixyConfig;
import com.pixy.finisher.core.Phase;
import com.pixy.finisher.network.FinisherEndS2C;
import com.pixy.finisher.network.FinisherImpactS2C;
import com.pixy.finisher.network.FinisherPhaseS2C;
import com.pixy.finisher.network.FinisherStartS2C;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;

/** All client-side finisher state: running sessions, scripted control of the local player, perspective handling. */
public final class FinisherClientState {
    /** Client tick counter (incremented at the start of every client tick). */
    public static long tick;

    private static final Map<Integer, ClientSession> SESSIONS = new HashMap<>();
    private static Perspective savedPerspective;
    /** Hard safety net: a session never lives longer than this many ticks without an end packet. */
    private static final int MAX_SESSION_TICKS = 20 * 40;

    private FinisherClientState() {
    }

    // ------------------------------------------------------------------ queries

    public static ClientSession byEntity(int entityId) {
        if (SESSIONS.isEmpty()) {
            return null;
        }
        for (ClientSession s : SESSIONS.values()) {
            if (s.involves(entityId)) {
                return s;
            }
        }
        return null;
    }

    /** The session the local player participates in, or null. */
    public static ClientSession local() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player == null ? null : byEntity(mc.player.getId());
    }

    public static float partial() {
        return MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false);
    }

    /** True while the local player is the attacker of a running finisher (look direction is script-controlled). */
    public static boolean shouldLockLook(Entity entity) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (entity != mc.player || mc.player == null) {
            return false;
        }
        ClientSession s = byEntity(mc.player.getId());
        return s != null && s.attackerId == mc.player.getId();
    }

    /** Forward input (0 or 1) that the scripted controller wants for the local player. */
    public static float scriptedForward(ClientSession s, int localId) {
        if (s.attackerId != localId) {
            return 0.0f;
        }
        if (s.phase == Phase.APPROACH) {
            return 1.0f;
        }
        if (s.phase == Phase.WALK_AWAY && s.phaseTicks(0.0f) > s.phaseDuration * 0.38f) {
            return 1.0f;
        }
        return 0.0f;
    }

    // ------------------------------------------------------------------ packet handlers

    public static void onStart(FinisherStartS2C p) {
        ClientSession s = new ClientSession(p.sessionId(), p.attackerId(), p.targetId(), p.dirX(), p.dirZ());
        SESSIONS.put(s.id, s);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && s.involves(mc.player.getId()) && PixyConfig.get().forceThirdPerson) {
            if (savedPerspective == null) {
                savedPerspective = mc.options.getPerspective();
            }
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        }
        if (mc.player != null && s.involves(mc.player.getId())) {
            Targeting.clear();
        }
    }

    public static void onPhase(FinisherPhaseS2C p) {
        ClientSession s = SESSIONS.get(p.sessionId());
        if (s != null) {
            s.setPhase(Phase.byId(p.phaseId()), p.durationTicks(), p.dirX(), p.dirZ());
        }
    }

    public static void onImpact(FinisherImpactS2C p) {
        ClientSession s = SESSIONS.get(p.sessionId());
        if (s != null) {
            CameraEffects.impact(p.kind(), new Vec3d(p.x(), p.y(), p.z()), s);
        }
    }

    public static void onEnd(FinisherEndS2C p) {
        ClientSession s = SESSIONS.remove(p.sessionId());
        if (s != null) {
            restorePerspective(s);
        }
    }

    public static void reset() {
        SESSIONS.clear();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (savedPerspective != null && mc.options != null) {
            mc.options.setPerspective(savedPerspective);
        }
        savedPerspective = null;
        CameraEffects.reset();
    }

    private static void restorePerspective(ClientSession ended) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && ended.involves(mc.player.getId()) && local() == null && savedPerspective != null) {
            mc.options.setPerspective(savedPerspective);
            savedPerspective = null;
        }
    }

    // ------------------------------------------------------------------ per-tick control

    /** Called at the start of every client tick (before input is read). */
    public static void startTick(MinecraftClient mc) {
        tick++;
        if (mc.player == null || mc.world == null) {
            if (!SESSIONS.isEmpty() || savedPerspective != null) {
                reset();
            }
            return;
        }
        if (SESSIONS.isEmpty()) {
            return;
        }
        // Drop sessions that somehow never received an end packet.
        SESSIONS.values().removeIf(s -> {
            boolean stale = tick - s.createdTick > MAX_SESSION_TICKS;
            if (stale) {
                restorePerspective(s);
            }
            return stale;
        });

        ClientSession s = local();
        if (s != null && s.attackerId == mc.player.getId()) {
            driveAttacker(mc, mc.player, s);
        }
    }

    /** Smoothly steers the local attacker's facing. Walking itself is injected via KeyboardInputMixin. */
    private static void driveAttacker(MinecraftClient mc, ClientPlayerEntity player, ClientSession s) {
        player.setSprinting(false);
        Entity target = mc.world.getEntityById(s.targetId);
        float desired;
        float rate;
        switch (s.phase) {
            case APPROACH, GRAB, PUNCH -> {
                if (target == null) {
                    return;
                }
                desired = yawOf(target.getX() - player.getX(), target.getZ() - player.getZ());
                rate = s.phase == Phase.APPROACH ? 0.35f : 0.5f;
            }
            case FLIGHT, KNOCKOUT -> {
                desired = yawOf(s.dirX, s.dirZ);
                rate = 0.2f;
            }
            case WALK_AWAY -> {
                if (!s.walkYawCaptured) {
                    s.walkYawCaptured = true;
                    s.walkStartYaw = player.getYaw();
                }
                float turnTicks = Math.max(2.0f, s.phaseDuration * 0.36f);
                float t = MathHelper.clamp(s.phaseTicks(1.0f) / turnTicks, 0.0f, 1.0f);
                float eased = t * t * (3.0f - 2.0f * t);
                float end = yawOf(s.dirX, s.dirZ) + 180.0f;
                float yaw = s.walkStartYaw + MathHelper.wrapDegrees(end - s.walkStartYaw) * eased;
                applyYaw(player, yaw);
                player.setPitch(MathHelper.lerp(0.2f, player.getPitch(), 4.0f));
                return;
            }
            default -> {
                return;
            }
        }
        float yaw = MathHelper.lerpAngleDegrees(rate, player.getYaw(), desired);
        applyYaw(player, yaw);
        player.setPitch(MathHelper.lerp(0.2f, player.getPitch(), 6.0f));
    }

    private static void applyYaw(ClientPlayerEntity player, float yaw) {
        player.setYaw(yaw);
        player.setBodyYaw(yaw);
        player.setHeadYaw(yaw);
    }

    /** Minecraft yaw (degrees) for a horizontal direction vector. */
    public static float yawOf(double dx, double dz) {
        return (float) (MathHelper.atan2(dz, dx) * 180.0 / Math.PI) - 90.0f;
    }
}
