package fr.skj.compteurcoffres;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Matrix4f;
import net.minecraft.world.Heightmap;

/**
 * Minimap vue du dessus, nord en haut, centrée sur le joueur.
 * Les couleurs sont celles des cartes Minecraft, avec un léger relief.
 * Elle se base uniquement sur les chunks déjà chargés par le client.
 */
public class Minimap {

	/** Rayon en blocs autour du joueur. */
	private static final int RAYON = 64;
	/** Taille de l'image en pixels (1 pixel = 1 bloc). */
	private static final int TAILLE = RAYON * 2;
	/** Taille d'affichage à l'écran (en pixels d'interface). */
	public static final int TAILLE_ECRAN = 80;

	/** Mise à jour quand le joueur a bougé (au plus 2 fois par seconde)… */
	private static final int INTERVALLE_TICKS = 10;
	/** …et au moins toutes les 2 secondes pour suivre les blocs posés/cassés. */
	private static final int INTERVALLE_MAX_TICKS = 40;
	private static final int PAS_DE_DONNEE = Integer.MIN_VALUE;
	private static final int COULEUR_VIDE = 0xFF101010; // ABGR

	private NativeImageBackedTexture texture;
	private Identifier textureId;
	private int ticks = INTERVALLE_MAX_TICKS;
	private int dernierX = Integer.MIN_VALUE, dernierZ = Integer.MIN_VALUE;

	private final int[] hauteursLignePrecedente = new int[TAILLE];
	private final int[] hauteursLigne = new int[TAILLE];
	private final BlockPos.Mutable pos = new BlockPos.Mutable();

	private void initSiBesoin(MinecraftClient client) {
		if (texture == null) {
			texture = new NativeImageBackedTexture(TAILLE, TAILLE, true);
			textureId = client.getTextureManager().registerDynamicTexture("compteurcoffres_minimap", texture);
		}
	}

	public void tick(MinecraftClient client) {
		ticks++;
		if (ticks < INTERVALLE_TICKS) return;
		BlockPos ici = client.player.getBlockPos();
		boolean aBouge = ici.getX() != dernierX || ici.getZ() != dernierZ;
		if (!aBouge && ticks < INTERVALLE_MAX_TICKS) return;
		ticks = 0;
		dernierX = ici.getX();
		dernierZ = ici.getZ();
		initSiBesoin(client);
		actualiser(client.world, client.player);
	}

	private void actualiser(ClientWorld world, ClientPlayerEntity player) {
		NativeImage image = texture.getImage();
		if (image == null) return;

		BlockPos joueur = player.getBlockPos();
		int px = joueur.getX();
		int py = joueur.getY();
		int pz = joueur.getZ();
		boolean plafond = world.getDimension().hasCeiling(); // Nether

		// Ligne -1 : sert seulement de référence pour le relief de la première ligne.
		for (int i = 0; i < TAILLE; i++) {
			hauteursLignePrecedente[i] = hauteur(world, px - RAYON + i, pz - RAYON - 1, py, plafond);
		}

		for (int j = 0; j < TAILLE; j++) {
			int z = pz - RAYON + j;
			for (int i = 0; i < TAILLE; i++) {
				int x = px - RAYON + i;
				int h = hauteur(world, x, z, py, plafond);
				hauteursLigne[i] = h;

				int couleur;
				if (h == PAS_DE_DONNEE) {
					couleur = COULEUR_VIDE;
				} else {
					pos.set(x, h, z);
					BlockState state = world.getBlockState(pos);
					MapColor mc = state.getMapColor(world, pos);
					int rgb = mc == MapColor.CLEAR ? 0x303030 : mc.color;

					// Relief comme sur les cartes : plus haut que le bloc au nord = plus clair.
					int nord = hauteursLignePrecedente[i];
					int luminosite = nord == PAS_DE_DONNEE || h == nord ? 220 : (h > nord ? 255 : 180);
					couleur = versAbgr(rgb, luminosite);
				}
				image.setColor(i, j, couleur);
			}
			System.arraycopy(hauteursLigne, 0, hauteursLignePrecedente, 0, TAILLE);
		}
		texture.upload();
	}

	/** Hauteur du bloc visible du dessus, ou PAS_DE_DONNEE si le chunk n'est pas chargé. */
	private int hauteur(ClientWorld world, int x, int z, int py, boolean plafond) {
		if (!world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) {
			return PAS_DE_DONNEE;
		}
		if (!plafond) {
			return world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - 1;
		}
		// Dimension avec plafond (Nether) : on cherche le sol sous le joueur.
		boolean airVu = false;
		int yMin = Math.max(world.getBottomY(), py - 32);
		for (int y = Math.min(py + 2, world.getTopY() - 1); y >= yMin; y--) {
			pos.set(x, y, z);
			if (world.getBlockState(pos).isAir()) {
				airVu = true;
			} else if (airVu) {
				return y;
			}
		}
		return PAS_DE_DONNEE;
	}

	private static int versAbgr(int rgb, int luminosite) {
		int r = ((rgb >> 16) & 0xFF) * luminosite / 255;
		int g = ((rgb >> 8) & 0xFF) * luminosite / 255;
		int b = (rgb & 0xFF) * luminosite / 255;
		return 0xFF000000 | (b << 16) | (g << 8) | r;
	}

	public void render(MatrixStack matrices, int x, int y, ClientPlayerEntity player) {
		int t = TAILLE_ECRAN;

		// Cadre
		DrawableHelper.fill(matrices, x - 2, y - 2, x + t + 2, y + t + 2, 0xFF303F36);
		DrawableHelper.fill(matrices, x - 1, y - 1, x + t + 1, y + t + 1, 0xFF000000);

		if (textureId != null) {
			RenderSystem.setShader(GameRenderer::getPositionTexShader);
			RenderSystem.setShaderTexture(0, textureId);
			RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
			DrawableHelper.drawTexture(matrices, x, y, t, t, 0f, 0f, TAILLE, TAILLE, TAILLE, TAILLE);
		}

		// Flèche du joueur (tournée selon son regard)
		float cx = x + t / 2f;
		float cy = y + t / 2f;
		double yaw = Math.toRadians(player.getYaw());
		float dx = (float) -Math.sin(yaw); // est = droite
		float dy = (float) Math.cos(yaw);  // sud = bas
		float perpX = -dy, perpY = dx;
		dessinerTriangle(matrices,
				cx + dx * 5f, cy + dy * 5f,
				cx - dx * 3f + perpX * 3.5f, cy - dy * 3f + perpY * 3.5f,
				cx - dx * 3f - perpX * 3.5f, cy - dy * 3f - perpY * 3.5f,
				0xFFFFFFFF);

		// Repère « N »
		MinecraftClient client = MinecraftClient.getInstance();
		String n = "N";
		client.textRenderer.drawWithShadow(matrices, n, cx - client.textRenderer.getWidth(n) / 2f, y + 2, 0xFFEEE9DC);
	}

	private static void dessinerTriangle(MatrixStack matrices, float x1, float y1, float x2, float y2,
										 float x3, float y3, int argb) {
		float a = (argb >>> 24) / 255f;
		float r = ((argb >> 16) & 0xFF) / 255f;
		float g = ((argb >> 8) & 0xFF) / 255f;
		float b = (argb & 0xFF) / 255f;
		Matrix4f mat = matrices.peek().getModel();

		RenderSystem.enableBlend();
		RenderSystem.disableTexture();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableCull();
		RenderSystem.setShader(GameRenderer::getPositionColorShader);

		BufferBuilder bb = Tessellator.getInstance().getBuffer();
		bb.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
		bb.vertex(mat, x1, y1, 0f).color(r, g, b, a).next();
		bb.vertex(mat, x2, y2, 0f).color(r, g, b, a).next();
		bb.vertex(mat, x3, y3, 0f).color(r, g, b, a).next();
		bb.end();
		BufferRenderer.draw(bb);

		RenderSystem.enableCull();
		RenderSystem.enableTexture();
		RenderSystem.disableBlend();
	}
}
