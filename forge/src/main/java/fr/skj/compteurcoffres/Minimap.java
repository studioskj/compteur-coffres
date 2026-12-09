package fr.skj.compteurcoffres;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Minimap vue du dessus, nord en haut, centrée sur le joueur.
 * Couleurs des cartes Minecraft avec un léger relief, à partir des chunks déjà chargés.
 */
public class Minimap {

    private static final int RAYON = 64;
    private static final int TAILLE = RAYON * 2;
    public static final int TAILLE_ECRAN = 80;

    private static final int INTERVALLE_TICKS = 5;
    private static final int PAS_DE_DONNEE = Integer.MIN_VALUE;
    private static final int COULEUR_VIDE = 0xFF101010; // ARGB

    private DynamicTexture texture;
    private ResourceLocation textureId;
    private int ticks = INTERVALLE_TICKS;

    private final int[] hauteursLignePrecedente = new int[TAILLE];
    private final int[] hauteursLigne = new int[TAILLE];

    public void tick(Minecraft mc) {
        if (++ticks < INTERVALLE_TICKS) return;
        ticks = 0;
        if (texture == null) {
            texture = new DynamicTexture(TAILLE, TAILLE);
            textureId = mc.getTextureManager().getDynamicTextureLocation("compteurcoffres_minimap", texture);
        }
        actualiser(mc.theWorld, mc.thePlayer);
    }

    private void actualiser(WorldClient monde, EntityPlayerSP joueur) {
        int[] pixels = texture.getTextureData();
        int px = MathHelper.floor_double(joueur.posX);
        int py = MathHelper.floor_double(joueur.posY);
        int pz = MathHelper.floor_double(joueur.posZ);
        boolean plafond = monde.provider.getHasNoSky(); // Nether

        for (int i = 0; i < TAILLE; i++) {
            hauteursLignePrecedente[i] = hauteur(monde, px - RAYON + i, pz - RAYON - 1, py, plafond);
        }

        for (int j = 0; j < TAILLE; j++) {
            int z = pz - RAYON + j;
            for (int i = 0; i < TAILLE; i++) {
                int x = px - RAYON + i;
                int h = hauteur(monde, x, z, py, plafond);
                hauteursLigne[i] = h;

                int couleur;
                if (h == PAS_DE_DONNEE) {
                    couleur = COULEUR_VIDE;
                } else {
                    BlockPos pos = new BlockPos(x, h, z);
                    IBlockState state = monde.getBlockState(pos);
                    MapColor mc = state.getBlock().getMapColor(state);
                    int rgb = mc == MapColor.airColor ? 0x303030 : mc.colorValue;
                    int nord = hauteursLignePrecedente[i];
                    int luminosite = nord == PAS_DE_DONNEE || h == nord ? 220 : (h > nord ? 255 : 180);
                    couleur = versArgb(rgb, luminosite);
                }
                pixels[j * TAILLE + i] = couleur;
            }
            System.arraycopy(hauteursLigne, 0, hauteursLignePrecedente, 0, TAILLE);
        }
        texture.updateDynamicTexture();
    }

    private int hauteur(WorldClient monde, int x, int z, int py, boolean plafond) {
        if (!monde.getChunkProvider().chunkExists(x >> 4, z >> 4)) {
            return PAS_DE_DONNEE;
        }
        if (!plafond) {
            int h = monde.getHeight(new BlockPos(x, 0, z)).getY() - 1;
            return h < 0 ? PAS_DE_DONNEE : h;
        }
        boolean airVu = false;
        int yMin = Math.max(0, py - 32);
        for (int y = Math.min(py + 2, 255); y >= yMin; y--) {
            if (monde.isAirBlock(new BlockPos(x, y, z))) {
                airVu = true;
            } else if (airVu) {
                return y;
            }
        }
        return PAS_DE_DONNEE;
    }

    private static int versArgb(int rgb, int luminosite) {
        int r = ((rgb >> 16) & 0xFF) * luminosite / 255;
        int g = ((rgb >> 8) & 0xFF) * luminosite / 255;
        int b = (rgb & 0xFF) * luminosite / 255;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public void render(Minecraft mc, int x, int y, EntityPlayerSP joueur) {
        int t = TAILLE_ECRAN;

        Gui.drawRect(x - 2, y - 2, x + t + 2, y + t + 2, 0xFF303F36);
        Gui.drawRect(x - 1, y - 1, x + t + 1, y + t + 1, 0xFF000000);

        if (textureId != null) {
            GlStateManager.enableTexture2D();
            GlStateManager.color(1f, 1f, 1f, 1f);
            mc.getTextureManager().bindTexture(textureId);
            Gui.drawScaledCustomSizeModalRect(x, y, 0f, 0f, TAILLE, TAILLE, t, t, TAILLE, TAILLE);
        }

        float cx = x + t / 2f;
        float cy = y + t / 2f;
        double yaw = Math.toRadians(joueur.rotationYaw);
        float dx = (float) -Math.sin(yaw);
        float dy = (float) Math.cos(yaw);
        float perpX = -dy, perpY = dx;
        dessinerTriangle(
                cx + dx * 5f, cy + dy * 5f,
                cx - dx * 3f + perpX * 3.5f, cy - dy * 3f + perpY * 3.5f,
                cx - dx * 3f - perpX * 3.5f, cy - dy * 3f - perpY * 3.5f);

        mc.fontRendererObj.drawStringWithShadow("N", cx - mc.fontRendererObj.getStringWidth("N") / 2f, y + 2, 0xEEE9DC);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    private static void dessinerTriangle(float x1, float y1, float x2, float y2, float x3, float y3) {
        GlStateManager.disableTexture2D();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1f, 1f, 1f, 1f);

        Tessellator tes = Tessellator.getInstance();
        WorldRenderer wr = tes.getWorldRenderer();
        wr.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION);
        wr.pos(x1, y1, 0).endVertex();
        wr.pos(x2, y2, 0).endVertex();
        wr.pos(x3, y3, 0).endVertex();
        tes.draw();

        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }
}
