package com.pixy.finisher.server;

import com.pixy.finisher.config.PixyConfig;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** Purple energy particles and sounds. Spawned server-side so every nearby client sees the same thing. */
final class FinisherEffects {
    private static final DustParticleEffect PURPLE = new DustParticleEffect(0xA02EFF, 1.5f);
    private static final DustParticleEffect DEEP = new DustParticleEffect(0x5C0DC7, 1.2f);

    private FinisherEffects() {
    }

    private static boolean enabled() {
        PixyConfig cfg = PixyConfig.get();
        return cfg.purpleParticles && cfg.particleDensity > 0.0f;
    }

    private static int n(int base) {
        return Math.max(1, Math.round(base * PixyConfig.get().particleDensity));
    }

    static void sound(ServerWorld world, Vec3d pos, String path, float volume, float pitch) {
        SoundEvent event = Registries.SOUND_EVENT.get(Identifier.of("minecraft", path));
        if (event != null) {
            world.playSound(null, pos.x, pos.y, pos.z, event, SoundCategory.PLAYERS, volume, pitch);
        }
    }

    /** Burst on the moment the punch connects. */
    static void punchImpact(ServerWorld world, Vec3d chest, float dirX, float dirZ) {
        sound(world, chest, "entity.player.attack.knockback", 1.5f, 0.6f);
        sound(world, chest, "entity.lightning_bolt.impact", 0.55f, 1.7f);
        if (!enabled()) {
            return;
        }
        world.spawnParticles(PURPLE, chest.x, chest.y, chest.z, n(45), 0.35, 0.45, 0.35, 0.15);
        world.spawnParticles(ParticleTypes.WITCH, chest.x, chest.y, chest.z, n(25), 0.3, 0.4, 0.3, 0.2);
        world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, chest.x, chest.y, chest.z, n(20), 0.3, 0.4, 0.3, 0.6);
        world.spawnParticles(ParticleTypes.EXPLOSION, chest.x, chest.y, chest.z, 1, 0, 0, 0, 0);
        int streak = n(14);
        for (int i = 0; i < streak; i++) {
            double d = i * 0.2;
            world.spawnParticles(DEEP, chest.x + dirX * d, chest.y, chest.z + dirZ * d, 1, 0.05, 0.05, 0.05, 0.02);
        }
        ring(world, chest, 0.55, n(24));
    }

    /** Particles trailing the flying target. */
    static void trail(ServerWorld world, Vec3d pos) {
        if (!enabled()) {
            return;
        }
        world.spawnParticles(PURPLE, pos.x, pos.y + 1.0, pos.z, n(4), 0.25, 0.4, 0.25, 0.02);
        world.spawnParticles(ParticleTypes.WITCH, pos.x, pos.y + 1.0, pos.z, n(2), 0.2, 0.3, 0.2, 0.05);
    }

    /** Big purple energy burst on landing. */
    static void landingBurst(ServerWorld world, Vec3d pos) {
        sound(world, pos, "entity.lightning_bolt.impact", 1.0f, 0.8f);
        sound(world, pos, "entity.generic.explode", 0.7f, 1.2f);
        sound(world, pos, "block.respawn_anchor.charge", 0.9f, 0.6f);
        if (!enabled()) {
            return;
        }
        world.spawnParticles(PURPLE, pos.x, pos.y + 0.3, pos.z, n(90), 0.7, 0.25, 0.7, 0.12);
        world.spawnParticles(DEEP, pos.x, pos.y + 0.3, pos.z, n(60), 0.5, 0.35, 0.5, 0.2);
        world.spawnParticles(ParticleTypes.REVERSE_PORTAL, pos.x, pos.y + 0.4, pos.z, n(60), 0.5, 0.4, 0.5, 0.35);
        world.spawnParticles(ParticleTypes.END_ROD, pos.x, pos.y + 0.5, pos.z, n(20), 0.4, 0.5, 0.4, 0.15);
        world.spawnParticles(ParticleTypes.EXPLOSION, pos.x, pos.y + 0.3, pos.z, 2, 0.3, 0.1, 0.3, 0);
        ring(world, pos.add(0, 0.15, 0), 0.9, n(36));
        ring(world, pos.add(0, 0.15, 0), 0.5, n(24));
    }

    /** Faint energy dissipating around the knocked-out target. */
    static void ambient(ServerWorld world, Vec3d pos) {
        if (!enabled()) {
            return;
        }
        world.spawnParticles(ParticleTypes.REVERSE_PORTAL, pos.x, pos.y + 0.2, pos.z, n(4), 0.5, 0.15, 0.5, 0.05);
        world.spawnParticles(DEEP, pos.x, pos.y + 0.3, pos.z, n(2), 0.45, 0.15, 0.45, 0.01);
    }

    private static void ring(ServerWorld world, Vec3d center, double speed, int points) {
        for (int i = 0; i < points; i++) {
            double angle = i * (Math.PI * 2.0 / points);
            world.spawnParticles(ParticleTypes.WITCH, center.x, center.y, center.z,
                    0, Math.cos(angle), 0.02, Math.sin(angle), speed);
        }
    }
}
