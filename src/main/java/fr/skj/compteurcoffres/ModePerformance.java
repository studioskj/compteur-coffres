package fr.skj.compteurcoffres;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.AoMode;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.option.ParticlesMode;

/**
 * « Mode performance » (touche O) : passe les réglages vidéo les plus gourmands
 * en mode rapide, puis remet exactement les réglages d'avant au second appui.
 *
 * Ne touche pas à la distance d'affichage ni au FOV : seulement ce qui coûte
 * beaucoup de FPS pour peu de différence visible. Tout reste côté client.
 */
public final class ModePerformance {

	private static boolean actif;

	// Réglages sauvegardés avant activation
	private static GraphicsMode graphismesAvant;
	private static AoMode lissageAvant;
	private static CloudRenderMode nuagesAvant;
	private static ParticlesMode particulesAvant;
	private static float distanceEntitesAvant;
	private static int fonduBiomesAvant;
	private static boolean ombresAvant;

	private ModePerformance() {}

	public static boolean estActif() {
		return actif;
	}

	/** Bascule le mode et renvoie le nouvel état. */
	public static boolean basculer(MinecraftClient client) {
		GameOptions o = client.options;
		if (!actif) {
			graphismesAvant = o.graphicsMode;
			lissageAvant = o.ao;
			nuagesAvant = o.cloudRenderMode;
			particulesAvant = o.particles;
			distanceEntitesAvant = o.entityDistanceScaling;
			fonduBiomesAvant = o.biomeBlendRadius;
			ombresAvant = o.entityShadows;

			o.graphicsMode = GraphicsMode.FAST;          // feuilles opaques, pas d'effets « Détaillés »
			o.ao = AoMode.OFF;                           // pas d'éclairage doux
			o.cloudRenderMode = CloudRenderMode.OFF;     // pas de nuages
			o.particles = ParticlesMode.MINIMAL;         // particules réduites
			o.entityDistanceScaling = Math.min(o.entityDistanceScaling, 0.75F); // entités lointaines non dessinées
			o.biomeBlendRadius = 0;                      // pas de fondu de couleurs entre biomes
			o.entityShadows = false;                     // pas d'ombres sous les entités
			actif = true;
		} else {
			o.graphicsMode = graphismesAvant;
			o.ao = lissageAvant;
			o.cloudRenderMode = nuagesAvant;
			o.particles = particulesAvant;
			o.entityDistanceScaling = distanceEntitesAvant;
			o.biomeBlendRadius = fonduBiomesAvant;
			o.entityShadows = ombresAvant;
			actif = false;
		}
		// Les graphismes, le lissage et le fondu des biomes demandent de reconstruire les chunks affichés.
		if (client.worldRenderer != null) {
			client.worldRenderer.reload();
		}
		o.write();
		return actif;
	}

	/** FPS actuels, lus dans la chaîne de debug du jeu (« 60 fps T: ... »). */
	public static String fps(MinecraftClient client) {
		String s = client.fpsDebugString;
		if (s == null || s.isEmpty()) return "?";
		int espace = s.indexOf(' ');
		return espace > 0 ? s.substring(0, espace) : s;
	}
}
