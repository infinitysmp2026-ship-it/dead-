package com.pixy.finisher.mixin.client;

import com.pixy.finisher.client.ClientSession;
import com.pixy.finisher.client.FinisherClientState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the local player's movement input while they take part in a finisher: the attacker walks by script
 * (real walking, so vanilla leg animation and server movement validation stay correct); the target is frozen.
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"))
    private void pixy$scriptedInput(CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return;
        }
        ClientSession session = FinisherClientState.local();
        if (session == null) {
            return;
        }
        float forward = FinisherClientState.scriptedForward(session, mc.player.getId());
        this.playerInput = new PlayerInput(forward > 0.0f, false, false, false, false, false, false);
        this.movementVector = new Vec2f(0.0f, forward);
    }
}
