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

	private static final int INTERVALLE_TICKS = 20; // 1 s (allégé)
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
		// Compteurs du seul chunk où se trouve le joueur
		int[] ici = new int[4]; // simplesSeuls, demiSimples, piegesSeuls, demiPieges
		// Coffres par direction (0 = Nord, 1 = Sud, 2 = Est, 3 = Ouest), hors chunk du joueur
		int[] parDirection = new int[4];
		// Chunk avec des coffres le plus proche (hors chunk du joueur)
		int procheDx = 0, procheDz = 0, procheNb = 0;
		long procheDist2 = Long.MAX_VALUE;
		for (int cx = centre.x - RAYON_CHUNKS; cx <= centre.x + RAYON_CHUNKS; cx++) {
			for (int cz = centre.z - RAYON_CHUNKS; cz <= centre.z + RAYON_CHUNKS; cz++) {
				// create = false : renvoie null si le chunk n'est pas chargé (rien n'est demandé au serveur).
				WorldChunk chunk = chunks.getChunk(cx, cz, ChunkStatus.FULL, false);
				if (chunk == null) continue;
				nbChunks++;
				boolean chunkDuJoueur = cx == centre.x && cz == centre.z;
				int seulsChunk = 0, demisChunk = 0;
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
					if (chunkDuJoueur) {
						ici[(simple ? 0 : 2) + (moitie ? 1 : 0)]++;
					}
					if (moitie) demisChunk++; else seulsChunk++;
				}
				int coffresChunk = seulsChunk + (demisChunk + 1) / 2;
				if (coffresChunk > 0 && !chunkDuJoueur) {
					int dx = cx - centre.x;
					int dz = cz - centre.z; // z négatif = Nord
					int dir;
					if (Math.abs(dz) >= Math.abs(dx)) {
						dir = dz < 0 ? 0 : 1;
					} else {
						dir = dx > 0 ? 2 : 3;
					}
					parDirection[dir] += coffresChunk;
					long d2 = (long) dx * dx + (long) dz * dz;
					if (d2 < procheDist2) {
						procheDist2 = d2;
						procheDx = dx;
						procheDz = dz;
						procheNb = coffresChunk;
					}
				}
			}
		}
		Resultat chunkActuel = new Resultat(ici[0], ici[1], ici[2], ici[3], 1, centre.x, centre.z, null);
		Resultat r = new Resultat(simplesSeuls, demiSimples, piegesSeuls, demiPieges, nbChunks, centre.x, centre.z, chunkActuel);
		r.parDirection = parDirection;
		r.procheNb = procheNb;
		r.procheDx = procheDx;
		r.procheDz = procheDz;
		return r;
	}

	private static boolean estMoitieDeDouble(BlockState state) {
		return state.contains(ChestBlock.CHEST_TYPE) && state.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE;
	}

	/** Un coffre double compte pour 1 coffre (2 blocs). */
	public static final class Resultat {
		static final Resultat VIDE_CHUNK = new Resultat(0, 0, 0, 0, 0, 0, 0, null);
		static final Resultat VIDE = new Resultat(0, 0, 0, 0, 0, 0, 0, VIDE_CHUNK);

		final int simplesSeuls, demiSimples, piegesSeuls, demiPieges;
		public final int chunks;
		/** Coordonnées du chunk du joueur au moment du comptage. */
		public final int chunkX, chunkZ;
		/** Comptage du seul chunk où se trouve le joueur. */
		public final Resultat chunkActuel;
		/** Coffres hors chunk du joueur, par direction : Nord, Sud, Est, Ouest. */
		public int[] parDirection = new int[4];
		/** Chunk avec coffres le plus proche : nombre de coffres et décalage en chunks. */
		public int procheNb, procheDx, procheDz;

		/** Direction du chunk le plus proche en 8 points (N, NE, E…). */
		public String directionProche() {
			double angle = Math.toDegrees(Math.atan2(procheDx, -procheDz)); // 0 = Nord, sens horaire
			String[] noms = {"N", "NE", "E", "SE", "S", "SO", "O", "NO"};
			return noms[Math.floorMod((int) Math.round(angle / 45.0), 8)];
		}

		/** Distance approximative en blocs jusqu'au chunk le plus proche (centre à centre). */
		public int distanceProcheBlocs() {
			return (int) Math.round(Math.sqrt((double) procheDx * procheDx + (double) procheDz * procheDz) * 16);
		}

		Resultat(int simplesSeuls, int demiSimples, int piegesSeuls, int demiPieges, int chunks,
				 int chunkX, int chunkZ, Resultat chunkActuel) {
			this.simplesSeuls = simplesSeuls;
			this.demiSimples = demiSimples;
			this.piegesSeuls = piegesSeuls;
			this.demiPieges = demiPieges;
			this.chunks = chunks;
			this.chunkX = chunkX;
			this.chunkZ = chunkZ;
			this.chunkActuel = chunkActuel;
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
