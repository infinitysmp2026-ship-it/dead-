package com.pixy.finisher.client;

import com.pixy.finisher.config.PixyConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;

import java.util.Locale;

/** Target readout (HUD indicator) and cinematic letterbox bars. */
public final class FinisherHud {
    private static final int PURPLE = 0xFFB36BFF;
    private static final int PURPLE_DIM = 0xFF8A5CD6;

    private FinisherHud() {
    }

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) {
            return;
        }
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();

        float cinematic = CameraEffects.cinematic();
        if (cinematic > 0.001f && PixyConfig.get().cinematicBars) {
            int bar = Math.round(h * 0.11f * cinematic);
            ctx.fill(0, 0, w, bar, 0xFF000000);
            ctx.fill(0, h - bar, w, h, 0xFF000000);
        }

        if (FinisherClientState.local() != null) {
            return;
        }
        AbstractClientPlayerEntity target = Targeting.current(mc);
        if (target == null) {
            return;
        }
        TextRenderer tr = mc.textRenderer;
        String dist = String.format(Locale.ROOT, "%.1f", mc.player.distanceTo(target));
        Text line1 = Text.translatable("hud.pixy_finisher.target", target.getName(), dist);
        Text line2 = Text.translatable("hud.pixy_finisher.hint",
                PixyFinisherClient.finisherKey.getBoundKeyLocalizedText());
        int cx = w / 2;
        int y = h - 68;
        ctx.drawCenteredTextWithShadow(tr, line1, cx, y, PURPLE);
        ctx.drawCenteredTextWithShadow(tr, line2, cx, y + 11, PURPLE_DIM);
    }
}
