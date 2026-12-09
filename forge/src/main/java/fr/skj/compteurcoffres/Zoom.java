package fr.skj.compteurcoffres;

import net.minecraft.client.Minecraft;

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

    private static double multiplicateurPrecedent = 1.0;
    private static double multiplicateur = 1.0;

    private Zoom() {}

    public static void tick(Minecraft mc, boolean touchePressee) {
        boolean doitZoomer = touchePressee && mc.currentScreen == null && mc.thePlayer != null;

        if (doitZoomer && !actif) {
            actif = true;
            cameraFluideAvant = mc.gameSettings.smoothCamera;
            mc.gameSettings.smoothCamera = true;
        } else if (!doitZoomer && actif) {
            actif = false;
            mc.gameSettings.smoothCamera = cameraFluideAvant;
            zoom = ZOOM_DEFAUT;
        }

        multiplicateurPrecedent = multiplicateur;
        double cible = actif ? 1.0 / zoom : 1.0;
        multiplicateur += (cible - multiplicateur) * 0.5;
        if (Math.abs(multiplicateur - cible) < 0.0005) {
            multiplicateur = cible;
        }
    }

    public static double getMultiplicateurFov(float partialTicks) {
        return multiplicateurPrecedent + (multiplicateur - multiplicateurPrecedent) * partialTicks;
    }

    /** Renvoie true si la molette a servi au zoom. */
    public static boolean onMolette(int delta) {
        if (!actif || delta == 0) return false;
        zoom *= delta > 0 ? 1.25 : 0.8;
        zoom = Math.max(ZOOM_MIN, Math.min(ZOOM_MAX, zoom));
        return true;
    }
}
