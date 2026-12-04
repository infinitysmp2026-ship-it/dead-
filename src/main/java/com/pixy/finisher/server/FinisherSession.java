package com.pixy.finisher.server;

import com.pixy.finisher.core.Phase;
import net.minecraft.util.math.Vec3d;

import java.util.UUID;

/** Server-side state of one running finisher. Only touched from the server thread. */
final class FinisherSession {
    final int id;
    final UUID attackerId;
    final UUID targetId;
    Phase phase = Phase.APPROACH;
    int phaseTick;
    int phaseDuration;
    float dirX;
    float dirZ;
    boolean grabbed;
    boolean struck;
    Vec3d holdPos;

    FinisherSession(int id, UUID attackerId, UUID targetId) {
        this.id = id;
        this.attackerId = attackerId;
        this.targetId = targetId;
    }
}
