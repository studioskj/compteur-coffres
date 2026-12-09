package fr.skj.compteurcoffres;

import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientChunkManager;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Compte les coffres simples et piégés dans tous les chunks chargés par le client.
 * En multijoueur, ce sont les chunks que le serveur t'envoie (sa distance d'affichage).
 */
public class ChestCounter {

	private static final int INTERVALLE_TICKS = 10; // 0,5 s
	/** Couvre la distance d'affichage maximale (32) + la marge du client. */
	private static final int RAYON_CHUNKS = 35;

	private int ticks = INTERVALLE_TICKS;
	private Resultat resultat = Resultat.VIDE;

	public void reset() {
		resultat = Resultat.VIDE;
		ticks = INTERVALLE_TICKS;
	}

	public void tick(MinecraftClient client) {
		if (++ticks >= INTERVALLE_TICKS) {
			ticks = 0;
			resultat = compter(client);
		}
	}

	public Resultat getResultat() {
		return resultat;
	}

	public Resultat compterMaintenant(MinecraftClient client) {
		resultat = compter(client);
		return resultat;
	}

	private static Resultat compter(MinecraftClient client) {
		ClientChunkManager chunks = client.world.getChunkManager();
		ChunkPos centre = client.player.getChunkPos();

		int simplesSeuls = 0, demiSimples = 0, piegesSeuls = 0, demiPieges = 0, nbChunks = 0;
		for (int cx = centre.x - RAYON_CHUNKS; cx <= centre.x + RAYON_CHUNKS; cx++) {
			for (int cz = centre.z - RAYON_CHUNKS; cz <= centre.z + RAYON_CHUNKS; cz++) {
				// create = false : renvoie null si le chunk n'est pas chargé (rien n'est demandé au serveur).
				WorldChunk chunk = chunks.getChunk(cx, cz, ChunkStatus.FULL, false);
				if (chunk == null) continue;
				nbChunks++;
				for (BlockEntity be : chunk.getBlockEntities().values()) {
					BlockEntityType<?> type = be.getType();
					boolean simple = type == BlockEntityType.CHEST;
					boolean piege = type == BlockEntityType.TRAPPED_CHEST;
					if (!simple && !piege) continue;
					boolean moitie = estMoitieDeDouble(be.getCachedState());
					if (simple) {
						if (moitie) demiSimples++; else simplesSeuls++;
					} else {
						if (moitie) demiPieges++; else piegesSeuls++;
					}
				}
			}
		}
		return new Resultat(simplesSeuls, demiSimples, piegesSeuls, demiPieges, nbChunks);
	}

	private static boolean estMoitieDeDouble(BlockState state) {
		return state.contains(ChestBlock.CHEST_TYPE) && state.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE;
	}

	/** Un coffre double compte pour 1 coffre (2 blocs). */
	public static final class Resultat {
		static final Resultat VIDE = new Resultat(0, 0, 0, 0, 0);

		final int simplesSeuls, demiSimples, piegesSeuls, demiPieges;
		public final int chunks;

		Resultat(int simplesSeuls, int demiSimples, int piegesSeuls, int demiPieges, int chunks) {
			this.simplesSeuls = simplesSeuls;
			this.demiSimples = demiSimples;
			this.piegesSeuls = piegesSeuls;
			this.demiPieges = demiPieges;
			this.chunks = chunks;
		}

		// Arrondi au supérieur : un coffre double coupé par la limite des chunks chargés compte quand même.
		public int doublesSimples() { return (demiSimples + 1) / 2; }
		public int doublesPieges() { return (demiPieges + 1) / 2; }
		public int simples() { return simplesSeuls + doublesSimples(); }
		public int pieges() { return piegesSeuls + doublesPieges(); }
		public int total() { return simples() + pieges(); }
		public int blocs() { return simplesSeuls + demiSimples + piegesSeuls + demiPieges; }
	}
}
