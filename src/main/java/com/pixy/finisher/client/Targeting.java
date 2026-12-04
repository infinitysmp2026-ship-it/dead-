package com.pixy.finisher.client;

import com.pixy.finisher.config.PixyConfig;
import com.pixy.finisher.network.RequestFinisherC2S;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Client-side target selection. Purely a convenience: the server re-validates the target from scratch. */
public final class Targeting {
    private static UUID targetId;

    private Targeting() {
    }

    /** True if the entity is the currently locked target (used for the purple outline). */
    public static boolean isTarget(Entity entity) {
        if (targetId == null || entity == null || !entity.getUuid().equals(targetId)) {
            return false;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player != null && FinisherClientState.local() == null && current(mc) != null;
    }

    public static void clear() {
        targetId = null;
    }

    /** The currently targeted player if still valid, else null (and the selection is cleared). */
    public static AbstractClientPlayerEntity current(MinecraftClient mc) {
        if (targetId == null || mc.world == null || mc.player == null) {
            return null;
        }
        if (mc.world.getPlayerByUuid(targetId) instanceof AbstractClientPlayerEntity player
                && isValid(mc, player, 1.25)) {
            return player;
        }
        targetId = null;
        return null;
    }

    private static boolean isValid(MinecraftClient mc, AbstractClientPlayerEntity p, double rangeScale) {
        double range = PixyConfig.get().targetingRange * rangeScale;
        return p != mc.player && p.isAlive() && !p.isSpectator() && !p.isRemoved()
                && mc.player.squaredDistanceTo(p) <= range * range;
    }

    /** Target key: aim at a player to lock on, otherwise cycle through nearby players. Sneak + key clears. */
    public static void onTargetKey(MinecraftClient mc) {
        if (mc.player == null || mc.world == null || FinisherClientState.local() != null) {
            return;
        }
        if (mc.player.isSneaking() && targetId != null) {
            targetId = null;
            mc.player.sendMessage(Text.translatable("message.pixy_finisher.target_cleared"), true);
            return;
        }

        Entity looked = mc.targetedEntity;
        if (looked instanceof AbstractClientPlayerEntity p && isValid(mc, p, 1.0)) {
            lock(mc, p);
            return;
        }

        List<AbstractClientPlayerEntity> candidates = new ArrayList<>();
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            if (isValid(mc, p, 1.0)) {
                candidates.add(p);
            }
        }
        if (candidates.isEmpty()) {
            mc.player.sendMessage(Text.translatable("message.pixy_finisher.none_nearby"), true);
            return;
        }
        candidates.sort(Comparator.comparingDouble(p -> mc.player.squaredDistanceTo(p)));
        int next = 0;
        if (targetId != null) {
            for (int i = 0; i < candidates.size(); i++) {
                if (candidates.get(i).getUuid().equals(targetId)) {
                    next = (i + 1) % candidates.size();
                    break;
                }
            }
        }
        lock(mc, candidates.get(next));
    }

    private static void lock(MinecraftClient mc, AbstractClientPlayerEntity p) {
        targetId = p.getUuid();
        mc.player.sendMessage(Text.translatable("message.pixy_finisher.target_set", p.getName()), true);
    }

    /** Finisher key: ask the server to run the finisher on the current target. */
    public static void onFinisherKey(MinecraftClient mc) {
        if (mc.player == null || FinisherClientState.local() != null) {
            return;
        }
        AbstractClientPlayerEntity target = current(mc);
        if (target == null) {
            mc.player.sendMessage(Text.translatable("message.pixy_finisher.no_target",
                    PixyFinisherClient.targetKey.getBoundKeyLocalizedText()), true);
            return;
        }
        if (!ClientPlayNetworking.canSend(RequestFinisherC2S.ID)) {
            mc.player.sendMessage(Text.translatable("message.pixy_finisher.no_server"), true);
            return;
        }
        ClientPlayNetworking.send(new RequestFinisherC2S(target.getUuid()));
    }

    /** Called every tick so stale targets are dropped promptly. */
    public static void validate(MinecraftClient mc) {
        current(mc);
    }
}
