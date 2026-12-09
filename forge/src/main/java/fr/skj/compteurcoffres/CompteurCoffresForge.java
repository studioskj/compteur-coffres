package fr.skj.compteurcoffres;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;

/**
 * Compteur de coffres — version Forge 1.8.9 (100 % client).
 *
 * Le mod n'enregistre aucun canal réseau et n'envoie aucun paquet :
 * il lit seulement le monde déjà présent sur le client et dessine à l'écran.
 * clientSideOnly + acceptableRemoteVersions="*" : aucun besoin du mod côté serveur.
 */
@Mod(modid = CompteurCoffresForge.MODID, name = "Compteur de coffres", version = "1.0.0",
        clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]", acceptableRemoteVersions = "*")
public class CompteurCoffresForge {

    public static final String MODID = "compteurcoffres";

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ClientHandler handler = new ClientHandler();
        handler.enregistrerTouches();
        MinecraftForge.EVENT_BUS.register(handler);
    }
}
