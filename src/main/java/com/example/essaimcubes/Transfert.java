package com.example.essaimcubes;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/** K : téléportation. Virgule : transfert de blocs. Clic droit maintenu = viser, clic gauche = valider. */
final class Transfert {
    static boolean mode, blocs;
    static Vec3 cible;          // là où la silhouette apparaît

    private record Leve(BlockPos pos, BlockState etat, int debut) {}

    private static final List<Leve> leves = new ArrayList<>();

    static void basculer(Minecraft mc) {
        boolean voulu = !mode;
        arreter();
        mode = voulu;
        dire(mc, voulu ? "Activation de la téléportation" : "Téléportation désactivée");
    }

    static void basculerBlocs(Minecraft mc) {
        boolean voulu = !blocs;
        arreter();
        blocs = voulu;
        dire(mc, voulu ? "Activation du transfert de blocs" : "Transfert de blocs désactivé");
    }

    static void arreter() {
        mode = blocs = false;
        cible = null;
        leves.clear();          // les blocs n'ont pas bougé : rien n'est perdu
    }

    static void tick(Minecraft mc) {
        boolean droit = mc.screen == null && mc.options.keyUse.isDown();
        if (!droit) {           // clic droit relâché : on annule
            cible = null;
            leves.clear();
            return;
        }
        if (mode) {
            var vise = mc.player.pick(64, 1, false);
            Vec3 point = vise.getLocation().subtract(mc.player.getLookAngle().scale(0.6));
            var boite = mc.player.getBoundingBox().move(point.subtract(mc.player.position()));
            cible = mc.level.noCollision(mc.player, boite) ? point : vise.getLocation().add(0, 1, 0);
        } else if (blocs && leves.size() < 64
                && mc.player.pick(32, 1, false) instanceof BlockHitResult vise && vise.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = vise.getBlockPos();
            BlockState etat = mc.level.getBlockState(pos);
            // on laisse les coffres, portes, lits et la bedrock
            if (etat.getRenderShape() == RenderShape.MODEL && !etat.hasBlockEntity()
                    && !etat.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && etat.getDestroySpeed(mc.level, pos) >= 0
                    && leves.stream().noneMatch(l -> l.pos().equals(pos))) {
                leves.add(new Leve(pos.immutable(), etat, mc.player.tickCount));
            }
        }
    }

    private static void dire(Minecraft mc, String texte) {
        mc.player.displayClientMessage(Component.literal(texte), true);
    }

    static void enregistrer() {
        // priorité haute : les autres pouvoirs ignorent ces clics
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (InputEvent.InteractionKeyMappingTriggered e) -> {
            if ((mode || blocs) && (e.isUseItem() || e.isAttack() && (cible != null || !leves.isEmpty()))) {
                e.setCanceled(true);
                e.setSwingHand(false);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (InputEvent.MouseButton.Pre e) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen != null || mc.player == null || e.getAction() != 1) return;
            if (e.getButton() == 1 && (mode || blocs)) {
                return;
            }
            if (e.getButton() != 0) return;
            if (cible != null) {
                Vec3 but = cible;
                cible = null;
                Miettes.envoler(mc);
                EssaimCubes.surServeur(mc, p -> p.teleportTo(but.x, but.y, but.z));
                e.setCanceled(true);
            } else if (!leves.isEmpty()) {
                poser(mc);
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(Transfert::dessiner);
    }

    private static void poser(Minecraft mc) {
        if (!(mc.player.pick(48, 1, false) instanceof BlockHitResult vise) || vise.getType() != HitResult.Type.BLOCK) return;
        BlockPos arrivee = vise.getBlockPos().relative(vise.getDirection());
        List<Leve> copie = new ArrayList<>(leves);
        copie.sort((a, b) -> Integer.compare(a.pos().getY(), b.pos().getY()));
        BlockPos base = copie.get(0).pos();
        leves.clear();
        EssaimCubes.surServeur(mc, p -> {
            var monde = p.serverLevel();
            for (Leve l : copie) {
                BlockPos but = arrivee.offset(l.pos().subtract(base));
                // on ne remplace que le vide, l'eau ou l'herbe
                if (monde.getBlockState(l.pos()) != l.etat() || !monde.getBlockState(but).canBeReplaced()) continue;
                monde.setBlock(but, l.etat(), 3);
                monde.setBlock(l.pos(), Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    private static void dessiner(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || leves.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        float partiel = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        Vec3 devant = mc.player.getEyePosition(partiel).add(mc.player.getViewVector(partiel).scale(5));
        MultiBufferSource.BufferSource tampon = mc.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        for (int i = 0; i < leves.size(); i++) {
            Leve l = leves.get(i);
            float age = mc.player.tickCount - l.debut() + partiel;
            double t = Math.min(1, age / 20.0), tour = i * 2.4 + age * 0.08 + (1 - t) * 6;
            Vec3 orbite = devant.add(Math.cos(tour) * 1.5, Math.sin(age * 0.12 + i) * 0.3 + i % 4 * 0.4, Math.sin(tour) * 1.5);
            Vec3 p = Vec3.atCenterOf(l.pos()).lerp(orbite, t).subtract(camera);
            pose.pushPose();
            pose.translate(p.x, p.y, p.z);
            pose.scale(0.5F, 0.5F, 0.5F);
            pose.translate(-0.5, -0.5, -0.5);
            mc.getBlockRenderer().renderSingleBlock(l.etat(), pose, tampon,
                    LevelRenderer.getLightColor(mc.level, l.pos().above()), OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        tampon.endBatch();
    }
}
