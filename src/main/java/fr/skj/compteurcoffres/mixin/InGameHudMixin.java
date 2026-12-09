package fr.skj.compteurcoffres.mixin;

import fr.skj.compteurcoffres.CompteurCoffres;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dessine le compteur, la minimap et les coordonnées par-dessus l'interface. */
@Mixin(InGameHud.class)
public abstract class InGameHudMixin {

	@Inject(method = "render", at = @At("TAIL"))
	private void skj$render(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
		CompteurCoffres.render(matrices);
	}
}
