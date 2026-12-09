package fr.skj.compteurcoffres.mixin;

import fr.skj.compteurcoffres.CompteurCoffres;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fait tourner la logique du mod à chaque tick client (20 fois par seconde). */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {

	@Inject(method = "tick", at = @At("TAIL"))
	private void skj$tick(CallbackInfo ci) {
		CompteurCoffres.tick((MinecraftClient) (Object) this);
	}
}
