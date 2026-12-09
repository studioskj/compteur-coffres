package fr.skj.compteurcoffres.mixin;

import fr.skj.compteurcoffres.Zoom;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Réduit le champ de vision quand le zoom est actif. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void compteurcoffres$zoom(Camera camera, float tickDelta, boolean changingFov,
									  CallbackInfoReturnable<Double> cir) {
		double m = Zoom.getMultiplicateurFov(tickDelta);
		if (m != 1.0) {
			cir.setReturnValue(cir.getReturnValueD() * m);
		}
	}
}
