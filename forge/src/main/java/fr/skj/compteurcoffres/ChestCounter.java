package fr.skj.compteurcoffres;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;

/**
 * Compte les coffres simples et piégés dans tous les chunks chargés par le client,
 * dans le chunk du joueur, et par direction (N, S, E, O).
 */
public class ChestCounter {

    private static final int INTERVALLE_TICKS = 10; // 0,5 s
    /** Couvre la distance d'affichage maximale (32) + une marge. */
    private static final int RAYON_CHUNKS = 35;

    private int ticks = INTERVALLE_TICKS;
    private Resultat resultat = Resultat.VIDE;

    public void reset() {
        resultat = Resultat.VIDE;
        ticks = INTERVALLE_TICKS;
    }

    public void tick(Minecraft mc) {
        if (++ticks >= INTERVALLE_TICKS) {
            ticks = 0;
            resultat = compter(mc);
        }
    }

    public Resultat getResultat() {
        return resultat;
    }

    public Resultat compterMaintenant(Minecraft mc) {
        resultat = compter(mc);
        return resultat;
    }

    private static Resultat compter(Minecraft mc) {
        WorldClient monde = mc.theWorld;
        IChunkProvider chunks = monde.getChunkProvider();
        int centreX = MathHelper.floor_double(mc.thePlayer.posX) >> 4;
        int centreZ = MathHelper.floor_double(mc.thePlayer.posZ) >> 4;

        int simplesSeuls = 0, demiSimples = 0, piegesSeuls = 0, demiPieges = 0, nbChunks = 0;
        int[] ici = new int[4];
        int[] parDirection = new int[4]; // N, S, E, O
        int procheDx = 0, procheDz = 0, procheNb = 0;
        long procheDist2 = Long.MAX_VALUE;

        for (int cx = centreX - RAYON_CHUNKS; cx <= centreX + RAYON_CHUNKS; cx++) {
            for (int cz = centreZ - RAYON_CHUNKS; cz <= centreZ + RAYON_CHUNKS; cz++) {
                // On ne lit que les chunks déjà présents sur le client (rien n'est demandé au serveur).
                if (!chunks.chunkExists(cx, cz)) continue;
                Chunk chunk = chunks.provideChunk(cx, cz);
                if (chunk == null || chunk.isEmpty()) continue;
                nbChunks++;
                boolean chunkDuJoueur = cx == centreX && cz == centreZ;
                int seulsChunk = 0, demisChunk = 0;

                for (TileEntity te : chunk.getTileEntityMap().values()) {
                    if (!(te instanceof TileEntityChest)) continue;
                    TileEntityChest coffre = (TileEntityChest) te;
                    boolean piege = coffre.getChestType() == 1;
                    boolean moitie = estMoitieDeDouble(monde, coffre.getPos());
                    if (!piege) {
                        if (moitie) demiSimples++; else simplesSeuls++;
                    } else {
                        if (moitie) demiPieges++; else piegesSeuls++;
                    }
                    if (chunkDuJoueur) {
                        ici[(piege ? 2 : 0) + (moitie ? 1 : 0)]++;
                    }
                    if (moitie) demisChunk++; else seulsChunk++;
                }

                int coffresChunk = seulsChunk + (demisChunk + 1) / 2;
                if (coffresChunk > 0 && !chunkDuJoueur) {
                    int dx = cx - centreX;
                    int dz = cz - centreZ; // z négatif = Nord
                    int dir = Math.abs(dz) >= Math.abs(dx) ? (dz < 0 ? 0 : 1) : (dx > 0 ? 2 : 3);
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

        Resultat chunkActuel = new Resultat(ici[0], ici[1], ici[2], ici[3], 1, centreX, centreZ, null);
        Resultat r = new Resultat(simplesSeuls, demiSimples, piegesSeuls, demiPieges, nbChunks, centreX, centreZ, chunkActuel);
        r.parDirection = parDirection;
        r.procheNb = procheNb;
        r.procheDx = procheDx;
        r.procheDz = procheDz;
        return r;
    }

    /** Un coffre est la moitié d'un double s'il touche un coffre du même type sur un côté. */
    private static boolean estMoitieDeDouble(WorldClient monde, BlockPos pos) {
        Block bloc = monde.getBlockState(pos).getBlock();
        for (EnumFacing face : EnumFacing.Plane.HORIZONTAL) {
            if (monde.getBlockState(pos.offset(face)).getBlock() == bloc) {
                return true;
            }
        }
        return false;
    }

    /** Un coffre double compte pour 1 coffre (2 blocs). */
    public static final class Resultat {
        static final Resultat VIDE_CHUNK = new Resultat(0, 0, 0, 0, 0, 0, 0, null);
        static final Resultat VIDE = new Resultat(0, 0, 0, 0, 0, 0, 0, VIDE_CHUNK);

        final int simplesSeuls, demiSimples, piegesSeuls, demiPieges;
        public final int chunks, chunkX, chunkZ;
        public final Resultat chunkActuel;
        public int[] parDirection = new int[4];
        public int procheNb, procheDx, procheDz;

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

        public int doublesSimples() { return (demiSimples + 1) / 2; }
        public int doublesPieges() { return (demiPieges + 1) / 2; }
        public int simples() { return simplesSeuls + doublesSimples(); }
        public int pieges() { return piegesSeuls + doublesPieges(); }
        public int total() { return simples() + pieges(); }

        public String directionProche() {
            double angle = Math.toDegrees(Math.atan2(procheDx, -procheDz)); // 0 = Nord, sens horaire
            String[] noms = {"N", "NE", "E", "SE", "S", "SO", "O", "NO"};
            int i = (int) Math.round(angle / 45.0) % 8;
            if (i < 0) i += 8;
            return noms[i];
        }

        public int distanceProcheBlocs() {
            return (int) Math.round(Math.sqrt((double) procheDx * procheDx + (double) procheDz * procheDz) * 16);
        }
    }
}
