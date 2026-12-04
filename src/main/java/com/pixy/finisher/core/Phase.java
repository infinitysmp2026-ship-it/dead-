package com.pixy.finisher.core;

/**
 * The cinematic phases (plus the walking approach that precedes them).
 * Shared by server and client so that timings are identical on both sides.
 */
public enum Phase {
    /** Attacker walks up to the target. Ends when close enough (server decides). */
    APPROACH(0.00f),
    /** Phase 2: cinematic grab. */
    GRAB(0.20f),
    /** Phase 3: wind-up and powerful punch. The hit lands at {@link #STRIKE_FRACTION}. */
    PUNCH(0.14f),
    /** Target flies backward. */
    FLIGHT(0.17f),
    /** Phase 4: landing, energy burst, knockout. */
    KNOCKOUT(0.27f),
    /** Phase 5: attacker turns around and walks away; target gets back up. */
    WALK_AWAY(0.22f);

    /** Fraction of the PUNCH phase at which the punch connects. */
    public static final float STRIKE_FRACTION = 0.62f;

    private static final Phase[] VALUES = values();
    private final float fraction;

    Phase(float fraction) {
        this.fraction = fraction;
    }

    /** Duration of this phase in ticks for a given total post-approach duration. */
    public int ticks(int totalTicks) {
        return Math.max(4, Math.round(totalTicks * fraction));
    }

    public static Phase byId(int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }
}
