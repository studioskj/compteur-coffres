package fr.skj.compteurcoffres;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

/**
 * Événements côté client : touches, tick, affichage, zoom.
 * Touches modifiables dans Options > Commandes > « Compteur de coffres ».
 */
public class ClientHandler {

    private static final String CATEGORIE = "key.categories.compteurcoffres";

    private KeyBinding toucheZoom;
    private KeyBinding toucheMinimap;
    private KeyBinding toucheCompteur;
    private KeyBinding toucheDetails;

    private boolean compteurVisible = true;
    private boolean minimapVisible = true;

    private final ChestCounter compteur = new ChestCounter();
    private final Minimap minimap = new Minimap();

    public void enregistrerTouches() {
        toucheZoom = new KeyBinding("key.compteurcoffres.zoom", Keyboard.KEY_C, CATEGORIE);
        toucheMinimap = new KeyBinding("key.compteurcoffres.minimap", Keyboard.KEY_M, CATEGORIE);
        toucheCompteur = new KeyBinding("key.compteurcoffres.toggle", Keyboard.KEY_K, CATEGORIE);
        toucheDetails = new KeyBinding("key.compteurcoffres.details", Keyboard.KEY_J, CATEGORIE);
        ClientRegistry.registerKeyBinding(toucheZoom);
        ClientRegistry.registerKeyBinding(toucheMinimap);
        ClientRegistry.registerKeyBinding(toucheCompteur);
        ClientRegistry.registerKeyBinding(toucheDetails);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();

        Zoom.tick(mc, toucheZoom.isKeyDown());

        if (mc.theWorld == null || mc.thePlayer == null) {
            compteur.reset();
            return;
        }
        compteur.tick(mc);
        if (minimapVisible) {
            minimap.tick(mc);
        }

        while (toucheMinimap.isPressed()) {
            minimapVisible = !minimapVisible;
            mc.ingameGUI.setRecordPlaying(minimapVisible ? "Minimap affichée" : "Minimap masquée", false);
        }
        while (toucheCompteur.isPressed()) {
            compteurVisible = !compteurVisible;
            mc.ingameGUI.setRecordPlaying(compteurVisible ? "Compteur de coffres affiché" : "Compteur de coffres masqué", false);
        }
        while (toucheDetails.isPressed()) {
            ChestCounter.Resultat r = compteur.compterMaintenant(mc);
            // Message local : visible uniquement dans TON chat, rien n'est envoyé au serveur.
            mc.thePlayer.addChatMessage(new ChatComponentText(r.total() + " coffres dans " + r.chunks + " chunks chargés : "
                    + r.simples() + " simples (dont " + r.doublesSimples() + " doubles), "
                    + r.pieges() + " piégés (dont " + r.doublesPieges() + " doubles). Ce chunk (" + r.chunkX + ", " + r.chunkZ
                    + ") : " + r.chunkActuel.total() + " coffres."));
        }
    }

    @SubscribeEvent
    public void onFov(EntityViewRenderEvent.FOVModifier event) {
        double m = Zoom.getMultiplicateurFov((float) event.renderPartialTicks);
        if (m != 1.0) {
            event.setFOV((float) (event.getFOV() * m));
        }
    }

    @SubscribeEvent
    public void onSouris(MouseEvent event) {
        if (event.dwheel != 0 && Minecraft.getMinecraft().currentScreen == null && Zoom.onMolette(event.dwheel)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || mc.theWorld == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) return;

        FontRenderer font = mc.fontRendererObj;
        int largeurEcran = new ScaledResolution(mc).getScaledWidth();
        int ligne = font.FONT_HEIGHT + 2;

        // Compteur de coffres, en haut à gauche
        if (compteurVisible) {
            ChestCounter.Resultat r = compteur.getResultat();
            font.drawStringWithShadow("Coffres : " + r.total(), 4, 4, 0xFFD27F);
            font.drawStringWithShadow(r.simples() + " simples · " + r.pieges() + " piégés · " + r.chunks + " chunks",
                    4, 4 + ligne, 0xE0E0E0);

            ChestCounter.Resultat ici = r.chunkActuel;
            String ligneChunk = "Ce chunk (" + r.chunkX + ", " + r.chunkZ + ") : " + ici.total()
                    + (ici.total() > 1 ? " coffres" : " coffre");
            if (ici.pieges() > 0) {
                ligneChunk += " dont " + ici.pieges() + (ici.pieges() > 1 ? " piégés" : " piégé");
            }
            font.drawStringWithShadow(ligneChunk, 4, 4 + 2 * ligne, 0x9FE0A8);

            int[] d = r.parDirection;
            font.drawStringWithShadow("N " + d[0] + " · S " + d[1] + " · E " + d[2] + " · O " + d[3],
                    4, 4 + 3 * ligne, 0xE0E0E0);

            String proche = r.procheNb > 0
                    ? "Plus proche : " + r.procheNb + (r.procheNb > 1 ? " coffres" : " coffre")
                        + " à ~" + r.distanceProcheBlocs() + " blocs au " + r.directionProche()
                    : "Aucun autre chunk avec des coffres";
            font.drawStringWithShadow(proche, 4, 4 + 4 * ligne, 0xE0E0E0);
        }

        // Coordonnées (+ minimap), en haut à droite
        BlockPos p = new BlockPos(player);
        String coords = p.getX() + ", " + p.getY() + ", " + p.getZ() + "  " + direction(player.rotationYaw);
        if (minimapVisible) {
            int t = Minimap.TAILLE_ECRAN;
            int x = largeurEcran - t - 6;
            int y = 6;
            minimap.render(mc, x, y, player);
            font.drawStringWithShadow(coords, x + (t - font.getStringWidth(coords)) / 2f, y + t + 5, 0xFFFFFF);
        } else {
            font.drawStringWithShadow(coords, largeurEcran - font.getStringWidth(coords) - 6, 6, 0xFFFFFF);
        }
    }

    /** Direction du regard en français (yaw 0 = sud dans Minecraft). */
    private static String direction(float yaw) {
        String[] noms = {"S", "SO", "O", "NO", "N", "NE", "E", "SE"};
        int i = Math.round(yaw / 45f) % 8;
        if (i < 0) i += 8;
        return noms[i];
    }
}
