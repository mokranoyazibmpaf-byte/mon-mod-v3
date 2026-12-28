package com.example.essaimcubes;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.fml.loading.FMLPaths;

/** Clic droit maintenu 2 secondes pour copier, et index des mobs déjà pris (touche ;). */
final class Index {
    private static int duree;

    static void tick(Minecraft mc) {
        if (mc.screen != null || !mc.options.keyUse.isDown() || !mc.player.getMainHandItem().isEmpty()
                || Facultes.actives() || Transfert.mode || Transfert.blocs) {
            duree = 0;
            return;
        }
        HitResult vise = mc.hitResult;
        Entity mob = vise instanceof EntityHitResult e ? e.getEntity() : null;
        if (mob instanceof EnderDragonPart partie) mob = partie.parentMob;
        boolean surMob = mob instanceof LivingEntity && !(mob instanceof Player);
        // en mob, le clic droit sur un bloc sert au pouvoir du mob
        boolean surBloc = vise instanceof BlockHitResult && vise.getType() == HitResult.Type.BLOCK
                && !(EssaimCubes.forme instanceof LivingEntity);
        if (!surMob && !surBloc) {
            duree = 0;
            return;
        }
        duree++;
        if (duree < 40) {
            mc.player.displayClientMessage(Component.literal("Copie " + duree * 100 / 40 + " %"), true);
        } else if (duree == 40) {
            if (surMob) {
                transformer(mc, mob.getType());
            } else {
                var etat = mc.level.getBlockState(((BlockHitResult) vise).getBlockPos());
                if (etat.hasBlockEntity() || etat.getRenderShape() != RenderShape.MODEL) return;
                EssaimCubes.normal();
                EssaimCubes.bloc = etat;
            }
        }
    }

    static boolean transformer(Minecraft mc, EntityType<?> type) {
        Entity copie = type.create(mc.level);
        if (copie == null) return false;
        EssaimCubes.actif = true;
        EssaimCubes.normal();
        EssaimCubes.forme = copie;
        retenir(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
        return true;
    }

    private static java.nio.file.Path fichier() {
        return FMLPaths.CONFIGDIR.get().resolve("essaimcubes").resolve("mobs.txt");
    }

    private static List<String> lire() {
        try {
            if (Files.isRegularFile(fichier())) return new ArrayList<>(Files.readAllLines(fichier()));
        } catch (java.io.IOException e) {
            // illisible : index vide
        }
        return new ArrayList<>();
    }

    static void retenir(String id) {
        List<String> liste = lire();
        if (liste.contains(id)) return;
        liste.add(id);
        try {
            Files.createDirectories(fichier().getParent());
            Files.write(fichier(), liste);
        } catch (java.io.IOException e) {
            // pas grave : le mob ne sera pas gardé dans l'index
        }
    }

    static final class Menu extends Screen {
        private final List<EntityType<?>> mobs = new ArrayList<>();
        private EntityType<?> choisi;
        private int page;

        Menu() {
            super(Component.literal("Mes mobs"));
            for (String id : lire()) {
                ResourceLocation cle = ResourceLocation.tryParse(id);
                if (cle != null) BuiltInRegistries.ENTITY_TYPE.getOptional(cle).ifPresent(mobs::add);
            }
        }

        @Override
        protected void init() {
            int parPage = 3 * Math.max(1, (height - 70) / 22);
            for (int i = page * parPage; i < Math.min(mobs.size(), (page + 1) * parPage); i++) {
                EntityType<?> type = mobs.get(i);
                int n = i - page * parPage;
                bouton(type.getDescription(), width / 2 - 156 + n % 3 * 105, 20 + n / 3 * 22, 102, () -> choisi = type);
            }
            bouton(Component.literal("Transformer"), width / 2 - 156, height - 24, 120, () -> {
                if (choisi != null && transformer(minecraft, choisi)) onClose();
            });
            bouton(Component.literal("Page suivante"), width / 2 - 32, height - 24, 100, () -> {
                page = (page + 1) * parPage < mobs.size() ? page + 1 : 0;
                rebuildWidgets();
            });
            bouton(Component.literal("Fermer"), width / 2 + 72, height - 24, 84, this::onClose);
        }

        private void bouton(Component nom, int x, int y, int large, Runnable action) {
            addRenderableWidget(Button.builder(nom, b -> action.run()).bounds(x, y, large, 20).build());
        }

        @Override
        public void render(GuiGraphics g, int x, int y, float partiel) {
            super.render(g, x, y, partiel);
            String texte = mobs.isEmpty() ? "Aucun mob : maintiens le clic droit 2 s sur un mob"
                    : choisi == null ? "Choisis un mob" : "Choisi : " + choisi.getDescription().getString();
            g.drawCenteredString(font, texte, width / 2, height - 38, 0xFFFFFF);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
