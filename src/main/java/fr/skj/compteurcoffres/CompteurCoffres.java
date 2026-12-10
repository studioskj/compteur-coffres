package fr.skj.compteurcoffres;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

/**
 * Cœur du mod (100 % client, sans Fabric API).
 *
 * - Compteur de coffres simples et piégés dans TOUS les chunks chargés
 * - Minimap (nord en haut) + coordonnées
 * - Zoom façon OptiFine (maintenir C, molette pour régler)
 *
 * Le mod n'envoie AUCUN paquet au serveur : il ne fait que lire le monde
 * déjà présent sur ton client et dessiner à l'écran.
 *
 * Touches (actives seulement en jeu, pas dans le chat ni les menus) :
 *   C (maintenir) zoom · M minimap · K compteur · J détail dans le chat · O mode performance
 */
public final class CompteurCoffres {

	private static final ChestCounter COMPTEUR = new ChestCounter();
	private static final Minimap MINIMAP = new Minimap();

	private static boolean compteurVisible = true;
	private static boolean minimapVisible = true;

	private static boolean mAvant, kAvant, jAvant, oAvant;

	private CompteurCoffres() {}

	/** Appelé à la fin de chaque tick client (MinecraftClientMixin). */
	public static void tick(MinecraftClient client) {
		boolean enJeu = client.currentScreen == null && client.player != null && client.world != null;
		long fenetre = client.getWindow().getHandle();

		Zoom.tick(client, enJeu && InputUtil.isKeyPressed(fenetre, GLFW.GLFW_KEY_C));

		if (client.world == null || client.player == null) {
			COMPTEUR.reset();
			return;
		}

		COMPTEUR.tick(client);
		if (minimapVisible) {
			MINIMAP.tick(client);
		}

		boolean m = enJeu && InputUtil.isKeyPressed(fenetre, GLFW.GLFW_KEY_M);
		boolean k = enJeu && InputUtil.isKeyPressed(fenetre, GLFW.GLFW_KEY_K);
		boolean j = enJeu && InputUtil.isKeyPressed(fenetre, GLFW.GLFW_KEY_J);
		boolean o = enJeu && InputUtil.isKeyPressed(fenetre, GLFW.GLFW_KEY_O);

		if (o && !oAvant) {
			boolean actif = ModePerformance.basculer(client);
			barreAction(client, actif ? "Mode performance activé" : "Mode performance désactivé (réglages restaurés)");
		}

		if (m && !mAvant) {
			minimapVisible = !minimapVisible;
			barreAction(client, minimapVisible ? "Minimap affichée" : "Minimap masquée");
		}
		if (k && !kAvant) {
			compteurVisible = !compteurVisible;
			barreAction(client, compteurVisible ? "Compteur de coffres affiché" : "Compteur de coffres masqué");
		}
		if (j && !jAvant) {
			ChestCounter.Resultat r = COMPTEUR.compterMaintenant(client);
			// Message local : il s'affiche dans TON chat, rien n'est envoyé au serveur.
			client.player.sendMessage(new LiteralText(r.total() + " coffres dans " + r.chunks + " chunks chargés : "
					+ r.simples() + " simples (dont " + r.doublesSimples() + " doubles), "
					+ r.pieges() + " piégés (dont " + r.doublesPieges() + " doubles). "
					+ r.blocs() + " blocs de coffre au total. Ce chunk (" + r.chunkX + ", " + r.chunkZ + ") : "
					+ r.chunkActuel.total() + " coffres (" + r.chunkActuel.simples() + " simples, "
					+ r.chunkActuel.pieges() + " piégés)."), false);
		}
		mAvant = m;
		kAvant = k;
		jAvant = j;
		oAvant = o;
	}

	private static void barreAction(MinecraftClient client, String texte) {
		client.player.sendMessage(new LiteralText(texte), true);
	}

	/** Appelé à la fin du rendu de l'interface (InGameHudMixin). */
	public static void render(MatrixStack matrices) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientPlayerEntity player = client.player;
		if (player == null || client.world == null || client.options.hudHidden || client.options.debugEnabled) {
			return;
		}
		TextRenderer tr = client.textRenderer;
		int largeurEcran = client.getWindow().getScaledWidth();

		// Compteur de coffres, en haut à gauche
		if (compteurVisible) {
			ChestCounter.Resultat r = COMPTEUR.getResultat();
			tr.drawWithShadow(matrices, "Coffres : " + r.total(), 4, 4, 0xFFD27F);
			tr.drawWithShadow(matrices, r.simples() + " simples · " + r.pieges() + " piégés · "
					+ r.chunks + " chunks", 4, 4 + tr.fontHeight + 2, 0xE0E0E0);
			ChestCounter.Resultat ici = r.chunkActuel;
			String ligneChunk = "Ce chunk (" + r.chunkX + ", " + r.chunkZ + ") : " + ici.total()
					+ (ici.total() > 1 ? " coffres" : " coffre");
			if (ici.pieges() > 0) {
				ligneChunk += " dont " + ici.pieges() + (ici.pieges() > 1 ? " piégés" : " piégé");
			}
			tr.drawWithShadow(matrices, ligneChunk, 4, 4 + 2 * (tr.fontHeight + 2), 0x9FE0A8);

			// Répartition par direction (hors chunk actuel)
			int[] d = r.parDirection;
			tr.drawWithShadow(matrices, "N " + d[0] + " · S " + d[1] + " · E " + d[2] + " · O " + d[3],
					4, 4 + 3 * (tr.fontHeight + 2), 0xE0E0E0);

			// Chunk avec coffres le plus proche
			String proche = r.procheNb > 0
					? "Plus proche : " + r.procheNb + (r.procheNb > 1 ? " coffres" : " coffre")
						+ " à ~" + r.distanceProcheBlocs() + " blocs au " + r.directionProche()
					: "Aucun autre chunk avec des coffres";
			tr.drawWithShadow(matrices, proche, 4, 4 + 4 * (tr.fontHeight + 2), 0xE0E0E0);
		}

		// Coordonnées (+ minimap), en haut à droite
		BlockPos p = player.getBlockPos();
		String coords = p.getX() + ", " + p.getY() + ", " + p.getZ() + "  " + direction(player.getYaw())
				+ "  " + ModePerformance.fps(client) + " FPS" + (ModePerformance.estActif() ? " · perf" : "");

		if (minimapVisible) {
			int t = Minimap.TAILLE_ECRAN;
			int x = largeurEcran - t - 6;
			int y = 6;
			MINIMAP.render(matrices, x, y, player);
			tr.drawWithShadow(matrices, coords, x + (t - tr.getWidth(coords)) / 2f, y + t + 5, 0xFFFFFF);
		} else {
			tr.drawWithShadow(matrices, coords, largeurEcran - tr.getWidth(coords) - 6, 6, 0xFFFFFF);
		}
	}

	/** Direction du regard en français (yaw 0 = sud dans Minecraft). */
	private static String direction(float yaw) {
		String[] noms = {"S", "SO", "O", "NO", "N", "NE", "E", "SE"};
		int i = Math.floorMod(Math.round(yaw / 45f), 8);
		return noms[i];
	}
}
