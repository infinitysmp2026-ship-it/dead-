package com.pixy.finisher.client;

import com.pixy.finisher.core.Phase;
import net.minecraft.util.math.MathHelper;

/** Client-side mirror of a server finisher session. Driven entirely by server packets. */
public final class ClientSession {
    public enum Role { ATTACKER, TARGET }

    public final int id;
    public final int attackerId;
    public final int targetId;
    public final long createdTick;

    public Phase phase = Phase.APPROACH;
    public int phaseDuration = 1;
    public long phaseStartTick;
    public float dirX;
    public float dirZ;

    /** Yaw captured when the walk-away phase began (client-driven turn-around). */
    public boolean walkYawCaptured;
    public float walkStartYaw;

    public ClientSession(int id, int attackerId, int targetId, float dirX, float dirZ) {
        this.id = id;
        this.attackerId = attackerId;
        this.targetId = targetId;
        this.dirX = dirX;
        this.dirZ = dirZ;
        this.createdTick = FinisherClientState.tick;
        this.phaseStartTick = FinisherClientState.tick;
    }

    public void setPhase(Phase phase, int duration, float dirX, float dirZ) {
        this.phase = phase;
        this.phaseDuration = Math.max(1, duration);
        this.phaseStartTick = FinisherClientState.tick;
        this.dirX = dirX;
        this.dirZ = dirZ;
        this.walkYawCaptured = false;
    }

    public boolean involves(int entityId) {
        return entityId == attackerId || entityId == targetId;
    }

    public Role roleOf(int entityId) {
        if (entityId == attackerId) {
            return Role.ATTACKER;
        }
        return entityId == targetId ? Role.TARGET : null;
    }

    /** Ticks elapsed in the current phase, including the partial tick. */
    public float phaseTicks(float partial) {
        return Math.max(0.0f, (FinisherClientState.tick - phaseStartTick) + partial);
    }

    /** Progress 0..1 in the current phase. */
    public float progress(float partial) {
        return MathHelper.clamp(phaseTicks(partial) / phaseDuration, 0.0f, 1.0f);
    }
}
