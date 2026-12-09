package fr.skj.compteurcoffres.mixin;

import net.minecraft.block.ChestBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Affiche en haut à gauche de l'écran le nombre de coffres du chunk courant.
 * Un coffre double compte pour 1. Caché quand l'écran F3 ou F1 est actif.
 */
@Mixin(InGameHud.class)
public abstract class InGameHudMixin {

    @Unique private int skj$frame = 0;
    @Unique private String skj$line1 = "";
    @Unique private String skj$line2 = "";

    @Inject(method = "render", at = @At("TAIL"))
    private void skj$renderCounter(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;
        if (mc.options.debugEnabled || mc.options.hudHidden) return;

        // Recalcul toutes les 10 images : largement assez réactif, quasi gratuit.
        if (skj$frame++ % 10 == 0) {
            ChunkPos pos = mc.player.getChunkPos();
            WorldChunk chunk = mc.world.getChunk(pos.x, pos.z);
            int chests = 0, doubles = 0, trapped = 0, barrels = 0, ender = 0, shulkers = 0;
            for (BlockEntity be : chunk.getBlockEntities().values()) {
                if (be instanceof ChestBlockEntity) {
                    // ChestBlockEntity couvre aussi le coffre piégé.
                    BlockState st = be.getCachedState();
                    ChestType type = st.contains(ChestBlock.CHEST_TYPE) ? st.get(ChestBlock.CHEST_TYPE) : ChestType.SINGLE;
                    if (type == ChestType.LEFT) continue; // l'autre moitié est comptée
                    chests++;
                    if (type == ChestType.RIGHT) doubles++;
                    if (be.getType() == net.minecraft.block.entity.BlockEntityType.TRAPPED_CHEST) trapped++;
                } else if (be instanceof BarrelBlockEntity) {
                    barrels++;
                } else if (be instanceof EnderChestBlockEntity) {
                    ender++;
                } else if (be instanceof ShulkerBoxBlockEntity) {
                    shulkers++;
                }
            }
            skj$line1 = "Coffres : " + chests + "   (chunk " + pos.x + ", " + pos.z + ")";
            StringBuilder sb = new StringBuilder();
            sb.append(doubles).append(doubles > 1 ? " doubles" : " double");
            if (trapped > 0) sb.append(" · ").append(trapped).append(trapped > 1 ? " piégés" : " piégé");
            if (barrels > 0) sb.append(" · ").append(barrels).append(barrels > 1 ? " tonneaux" : " tonneau");
            if (ender > 0) sb.append(" · ").append(ender).append(" ender");
            if (shulkers > 0) sb.append(" · ").append(shulkers).append(" shulker");
            skj$line2 = sb.toString();
        }

        mc.textRenderer.drawWithShadow(matrices, skj$line1, 4, 4, 0xFFD23F);
        mc.textRenderer.drawWithShadow(matrices, skj$line2, 4, 15, 0xBFBFBF);
    }
}
