package fr.skj.compteurcoffres.mixin;

import fr.skj.compteurcoffres.Zoom;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pendant le zoom, la molette règle le zoom au lieu de changer d'objet. */
@Mixin(Mouse.class)
public abstract class MouseMixin {

	@Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
	private void compteurcoffres$molette(long window, double horizontal, double vertical, CallbackInfo ci) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (window == client.getWindow().getHandle() && client.currentScreen == null && Zoom.onMolette(vertical)) {
			ci.cancel();
		}
	}
}
