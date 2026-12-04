package com.pixy.finisher.client;

import com.pixy.finisher.PixyFinisher;
import com.pixy.finisher.network.FinisherEndS2C;
import com.pixy.finisher.network.FinisherImpactS2C;
import com.pixy.finisher.network.FinisherPhaseS2C;
import com.pixy.finisher.network.FinisherStartS2C;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Client entrypoint: key bindings, packet receivers, tick and render hooks. */
public class PixyFinisherClient implements ClientModInitializer {
    private static final KeyBinding.Category CATEGORY = KeyBinding.Category.create(PixyFinisher.id("main"));

    public static KeyBinding targetKey;
    public static KeyBinding finisherKey;

    @Override
    public void onInitializeClient() {
        targetKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pixy_finisher.target", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY));
        finisherKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pixy_finisher.finisher", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY));

        ClientPlayNetworking.registerGlobalReceiver(FinisherStartS2C.ID,
                (payload, context) -> FinisherClientState.onStart(payload));
        ClientPlayNetworking.registerGlobalReceiver(FinisherPhaseS2C.ID,
                (payload, context) -> FinisherClientState.onPhase(payload));
        ClientPlayNetworking.registerGlobalReceiver(FinisherImpactS2C.ID,
                (payload, context) -> FinisherClientState.onImpact(payload));
        ClientPlayNetworking.registerGlobalReceiver(FinisherEndS2C.ID,
                (payload, context) -> FinisherClientState.onEnd(payload));

        ClientTickEvents.START_CLIENT_TICK.register(FinisherClientState::startTick);
        ClientTickEvents.END_CLIENT_TICK.register(PixyFinisherClient::endTick);

        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,
                PixyFinisher.id("finisher_hud"), FinisherHud::render);

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            FinisherClientState.reset();
            Targeting.clear();
        });
    }

    private static void endTick(MinecraftClient mc) {
        CameraEffects.tick();
        while (targetKey.wasPressed()) {
            Targeting.onTargetKey(mc);
        }
        while (finisherKey.wasPressed()) {
            Targeting.onFinisherKey(mc);
        }
        Targeting.validate(mc);
    }
}
