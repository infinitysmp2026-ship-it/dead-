package com.pixy.finisher.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.pixy.finisher.PixyFinisher;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.math.MathHelper;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * JSON configuration stored in {@code config/pixy_finisher.json}.
 * <p>
 * Key bindings (target key / finisher key) are vanilla key bindings and are rebound in
 * Options &gt; Controls &gt; "Pixy Deadly Finisher".
 * <p>
 * Server-authoritative values (duration, cooldown, particles, range, damage, pvp) are read from the server's copy of
 * this file. Client-only values (camera, HUD, targeting range) are read from the client's copy.
 */
public final class PixyConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile PixyConfig instance = new PixyConfig();

    // ---- server side ----
    /** Total duration (ticks) of everything after the approach: grab, punch, flight, knockout, walk away. */
    public int animationDurationTicks = 110;
    /** Cooldown between finishers per attacker, in seconds. */
    public float cooldownSeconds = 10.0f;
    /** Purple energy particles on/off. */
    public boolean purpleParticles = true;
    /** Multiplier for particle counts. */
    public float particleDensity = 1.0f;
    /** Maximum distance (blocks) between attacker and target when the finisher is requested. */
    public double finisherRange = 8.0;
    /** Optional non-lethal damage dealt by the punch (0 = none). Never reduces the target below half a heart. */
    public float finisherDamage = 0.0f;

    // ---- client side ----
    /** Camera shake multiplier (0 disables shake and zoom). */
    public float cameraShakeIntensity = 1.0f;
    /** Maximum distance (blocks) at which a player can be targeted. */
    public double targetingRange = 16.0;
    /** Force third-person camera for participants during the finisher. */
    public boolean forceThirdPerson = true;
    /** Draw cinematic letterbox bars during the finisher. */
    public boolean cinematicBars = true;

    public static PixyConfig get() {
        return instance;
    }

    public int cooldownTicks() {
        return Math.round(cooldownSeconds * 20.0f);
    }

    public static void load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("pixy_finisher.json");
        PixyConfig loaded = null;
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path)) {
                loaded = GSON.fromJson(reader, PixyConfig.class);
            } catch (IOException | JsonParseException e) {
                PixyFinisher.LOGGER.warn("Could not read {}; using defaults", path, e);
            }
        }
        if (loaded == null) {
            loaded = new PixyConfig();
        }
        loaded.sanitize();
        instance = loaded;
        try (Writer writer = Files.newBufferedWriter(path)) {
            GSON.toJson(loaded, writer);
        } catch (IOException e) {
            PixyFinisher.LOGGER.warn("Could not write {}", path, e);
        }
    }

    private void sanitize() {
        animationDurationTicks = MathHelper.clamp(animationDurationTicks, 60, 400);
        cooldownSeconds = MathHelper.clamp(cooldownSeconds, 0.0f, 3600.0f);
        particleDensity = MathHelper.clamp(particleDensity, 0.0f, 4.0f);
        finisherRange = MathHelper.clamp(finisherRange, 2.0, 24.0);
        finisherDamage = MathHelper.clamp(finisherDamage, 0.0f, 20.0f);
        cameraShakeIntensity = MathHelper.clamp(cameraShakeIntensity, 0.0f, 3.0f);
        targetingRange = MathHelper.clamp(targetingRange, 3.0, 64.0);
    }
}
