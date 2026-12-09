package fr.skj.compteurcoffres;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

/**
 * Zoom façon OptiFine : on maintient C, le champ de vision est divisé
 * (x4 par défaut), la caméra devient fluide, et la molette règle le zoom.
 */
public final class Zoom {

	private static final double ZOOM_DEFAUT = 4.0;
	private static final double ZOOM_MIN = 1.5;
	private static final double ZOOM_MAX = 50.0;

	private static boolean actif;
	private static double zoom = ZOOM_DEFAUT;
	private static boolean cameraFluideAvant;

	// Multiplicateur de FOV, interpolé entre deux ticks pour une transition douce.
	private static double multiplicateurPrecedent = 1.0;
	private static double multiplicateur = 1.0;

	private Zoom() {}

	public static void tick(MinecraftClient client, boolean touchePressee) {
		boolean doitZoomer = touchePressee && client.currentScreen == null && client.player != null;

		if (doitZoomer && !actif) {
			actif = true;
			cameraFluideAvant = client.options.smoothCameraEnabled;
			client.options.smoothCameraEnabled = true;
		} else if (!doitZoomer && actif) {
			actif = false;
			client.options.smoothCameraEnabled = cameraFluideAvant;
			zoom = ZOOM_DEFAUT;
		}

		multiplicateurPrecedent = multiplicateur;
		double cible = actif ? 1.0 / zoom : 1.0;
		multiplicateur += (cible - multiplicateur) * 0.5;
		if (Math.abs(multiplicateur - cible) < 0.0005) {
			multiplicateur = cible;
		}
	}

	/** Appelé par GameRendererMixin à chaque image. */
	public static double getMultiplicateurFov(float tickDelta) {
		return MathHelper.lerp(tickDelta, multiplicateurPrecedent, multiplicateur);
	}

	/** Appelé par MouseMixin. Renvoie true si la molette a servi au zoom. */
	public static boolean onMolette(double vertical) {
		if (!actif || vertical == 0) {
			return false;
		}
		zoom *= vertical > 0 ? 1.25 : 0.8;
		zoom = MathHelper.clamp(zoom, ZOOM_MIN, ZOOM_MAX);
		return true;
	}
}
