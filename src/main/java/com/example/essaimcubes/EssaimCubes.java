package com.example.essaimcubes;

import net.minecraft.client.player.RemotePlayer;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.FallingBlockEntity;
import com.mojang.math.Axis;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.projectile.DragonFireball;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

@Mod(value = "essaimcubes", dist = Dist.CLIENT)
public class EssaimCubes {
    private static final KeyMapping POUVOIR = touche("activer", GLFW.GLFW_KEY_B);
    private static final KeyMapping SLIME = touche("forme_slime", GLFW.GLFW_KEY_Z);
    private static final KeyMapping HELICE = touche("helice", GLFW.GLFW_KEY_R);
    static boolean helice;
    private static final KeyMapping INDEX = touche("index_mobs", GLFW.GLFW_KEY_COMMA);
    private static final KeyMapping BLOCS = touche("transfert_blocs", GLFW.GLFW_KEY_M);
    private static double sommet;
    private static final KeyMapping AILES = touche("ailes", GLFW.GLFW_KEY_G);

    private static final KeyMapping FANTOME = touche("fantome", GLFW.GLFW_KEY_J);
    private static final KeyMapping ELASTIQUE = touche("elastique", GLFW.GLFW_KEY_H);
    private static final KeyMapping MUR = touche("mur", GLFW.GLFW_KEY_N);
    // volatile : lus aussi par le serveur du monde solo
    static volatile boolean actif;
    static volatile boolean ailes;
    private static volatile boolean slime, bateau, fantome, elastique;
    private static boolean sautEnfonce, etaitAuSol = true, doubleSautUtilise;
    private static double vitesseY;
    static Entity forme;       // animal, slime ou bateau
    static BlockState bloc;    // forme en bloc

    private static KeyMapping touche(String nom, int code) {
        return new KeyMapping("key.essaimcubes." + nom, code, "key.categories.misc");
    }

    public EssaimCubes(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(POUVOIR);
            e.register(SLIME);
            e.register(HELICE);
            e.register(INDEX);
            e.register(BLOCS);
            e.register(AILES);
            e.register(FANTOME);
            e.register(ELASTIQUE);
            e.register(MUR);
            e.register(TRANSFO);
            e.register(FACULTES);
            e.register(TELEPORT);
            e.register(ESSAIM);
            for (KeyMapping k : new KeyMapping[] {GEANT, MINI, INVISIBLE, VITESSE,
                    FORCE, BOUCLIER, GEL, AIMANT, MENU, GRAPPIN, CLONE, ONDE}) e.register(k);
        });
        NeoForge.EVENT_BUS.addListener(EssaimCubes::tick);
        NeoForge.EVENT_BUS.addListener(EssaimCubes::clicDroit);
        NeoForge.EVENT_BUS.addListener(EssaimCubes::dessiner);
        NeoForge.EVENT_BUS.addListener(EssaimCubes::apresDessin);
        NeoForge.EVENT_BUS.addListener(EssaimCubes::dessinerClone);
        NeoForge.EVENT_BUS.addListener(Miettes::dessiner);
        Facultes.enregistrer();
        Transfert.enregistrer();
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> {
            porte = null;
            oublier();
        });
        NeoForge.EVENT_BUS.addListener((LivingIncomingDamageEvent e) -> {
            if (actif && bouclier && e.getEntity() instanceof Player) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((ProjectileImpactEvent e) -> {
            if (actif && fantome && e.getRayTraceResult() instanceof EntityHitResult h
                    && h.getEntity() instanceof Player) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((LivingFallEvent e) -> {
            // pouvoir activé : jamais de dégâts de chute
            if (actif && e.getEntity() instanceof Player) e.setCanceled(true);
        });
    }

    private static boolean planeur() {
        Entity f = forme;
        if (f == null) return false;
        EntityType<?> t = f.getType();
        return t == EntityType.CHICKEN || vole(t);
    }

    private static boolean vole(EntityType<?> t) {
        return t == EntityType.BAT || t == EntityType.PARROT || t == EntityType.BEE
                || t == EntityType.ALLAY || t == EntityType.VEX || t == EntityType.PHANTOM
                || t == EntityType.GHAST || t == EntityType.BLAZE || t == EntityType.WITHER
                || t == EntityType.ENDER_DRAGON;
    }

    static void normal() {
        Miettes.type = Miettes.HUMAIN;
        forme = null;
        bloc = null;
        slime = false;
        bateau = false;
    }

    static void oublier() {
        helice = false;
        Transfert.arreter();
        actif = ailes = fantome = elastique = false;
        invisible = vitesse = force = bouclier = aimant = chuteOnde = false;
        taille = 1;
        ancre = null;
        trajet = attenteClone = 0;
        Facultes.retirer();
        Miettes.main = Miettes.pattes = Miettes.ailes = false;
        Miettes.queue = Miettes.cornes = Miettes.tentacules = false;
        normal();
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer j = mc.player;
        if (j == null || mc.level == null) {
            actif = false;
            ailes = false;
            normal();
            return;
        }
        if (mc.isPaused()) return;

        while (POUVOIR.consumeClick()) {
            boolean voulu = !actif;
            oublier();
            actif = voulu;
            appliquer(mc);
        }
        while (FANTOME.consumeClick()) {
            if (actif) fantome = !fantome;
        }
        while (ELASTIQUE.consumeClick()) {
            if (actif) elastique = !elastique;
        }
        while (MUR.consumeClick()) {
            if (actif) traverser(mc);
        }
        while (MENU.consumeClick()) mc.setScreen(new Menu());
        while (GRAPPIN.consumeClick()) {
            if (!actif) continue;
            HitResult vise = j.pick(40, 1, false);
            if (ancre != null || vise.getType() == HitResult.Type.MISS) ancre = null;
            else {
                ancre = vise.getLocation();
                tempsGrappin = 40;
            }
        }
        if (ancre != null) {
            Vec3 vers = ancre.subtract(j.position());
            if (!actif || --tempsGrappin <= 0 || vers.length() < 2) ancre = null;
            else {
                j.setDeltaMovement(vers.normalize().scale(1.1));
                for (double d = 0.1; d < 1; d += 0.1) {
                    nuage(mc, j, j.position().add(0, 1, 0).lerp(ancre, d), 1, 0.05, 0.05);
                }
            }
        }
        while (ONDE.consumeClick()) {
            if (!actif) continue;
            if (j.onGround()) onde(mc);
            else {
                chuteOnde = true;
                j.setDeltaMovement(j.getDeltaMovement().x, -1.5, j.getDeltaMovement().z);
            }
        }
        if (chuteOnde && (j.onGround() || j.isInWater())) {
            onde(mc);
            chuteOnde = false;
            protection = 20;
        }
        if (protection > 0) protection--;
        if (j.isDeadOrDying()) oublier();
        while (TRANSFO.consumeClick()) mc.setScreen(new Miettes.Menu());
        while (FACULTES.consumeClick()) mc.setScreen(new Facultes.Menu());
        if (actif) Facultes.tick(mc);
        // Un appui : un clone de plus. Deux appuis rapides : tous disparaissent.
        while (CLONE.consumeClick()) {
            if (!actif) continue;
            if (attenteClone > 0) {
                attenteClone = 0;
                gererClones(mc, true);
            } else {
                attenteClone = 7;
            }
        }
        if (attenteClone > 0 && --attenteClone == 0) creerClone(mc);
        if (j.tickCount % 20 == 0) gererClones(mc, false);
        boolean change = false;
        while (GEANT.consumeClick()) { if (actif) { taille = taille == 3 ? 1 : 3; change = true; } }
        while (MINI.consumeClick()) { if (actif) { taille = taille == 0.3 ? 1 : 0.3; change = true; } }
        while (INVISIBLE.consumeClick()) { if (actif) { invisible = !invisible; change = true; } }
        while (VITESSE.consumeClick()) { if (actif) { vitesse = !vitesse; change = true; } }
        while (FORCE.consumeClick()) { if (actif) { force = !force; change = true; } }
        if (change) appliquer(mc);
        while (BOUCLIER.consumeClick()) { if (actif) bouclier = !bouclier; }
        while (AIMANT.consumeClick()) { if (actif) aimant = !aimant; }
        while (GEL.consumeClick()) { if (actif) geler(mc); }
        if (aimant && actif) attirer(mc);
        if (bouclier && actif) {
            double a = j.tickCount * 0.3;
            for (int i = 0; i < 6; i++) {
                double b = a + i * Math.PI / 3;
                nuage(mc, j, j.position().add(Math.cos(b) * 1.3 * taille, 0.8 * taille,
                        Math.sin(b) * 1.3 * taille), 2, 0.1, 0.4);
            }
        }
        while (ESSAIM.consumeClick()) {
            if (actif) essaim(mc);
        }
        if (porte != null) {
            nuage(mc, j, j.getEyePosition().add(j.getLookAngle().scale(2)), 6, 0.7, 0.7);
        }
        while (TELEPORT.consumeClick()) if (actif) Transfert.basculer(mc);
        while (BLOCS.consumeClick()) if (actif) Transfert.basculerBlocs(mc);
        Transfert.tick(mc);
        while (INDEX.consumeClick()) mc.setScreen(new Index.Menu());
        if (actif) Index.tick(mc);
        if (trajet > 0) {
            trajet--;
            nuage(mc, j, depart.lerp(arrivee, 1 - trajet / 12.0), 60, 0.8, 1.8);
            if (trajet == 0) {
                Vec3 but = arrivee;
                surServeur(mc, sp -> sp.teleportTo(but.x, but.y, but.z));
            }
        }
        while (SLIME.consumeClick()) {      // boule de miettes qui roule et grimpe
            boolean voulu = !slime;
            normal();
            slime = voulu;
            if (voulu) {
                actif = true;
                Miettes.type = Miettes.BOULE;
            }
        }
        // Hélice : seulement pendant une chute d'au moins 4 blocs
        if (j.onGround() || j.isInWater()) {
            sommet = j.getY();
            helice = false;
        } else {
            sommet = Math.max(sommet, j.getY());
        }
        while (HELICE.consumeClick()) {
            if (!actif || j.onGround() || j.isInWater()) continue;
            double reste = 4 - (sommet - j.getY());
            if (reste <= 0 || mc.level.noCollision(j, j.getBoundingBox().expandTowards(0, -reste, 0))) helice = true;
        }
        while (AILES.consumeClick()) {
            if (actif) ailes = !ailes;
        }
        if (!actif) return;

        // Bateau automatique au contact de l'eau
        if (j.isInWater() && forme == null && bloc == null && Miettes.type == 0) devenirBateau(mc);

        // sorti de l'eau : on redevient normal
        if (bateau && !j.isInWater() && j.onGround()) normal();
        Vec3 v = j.getDeltaMovement();
        if (helice && v.y < -0.1) {
            v = new Vec3(v.x, -0.1, v.z);
            j.setDeltaMovement(v);
        }
        if (bateau && j.isInWater()) {
            j.setDeltaMovement(v.x * 1.1, 0.1, v.z * 1.1);
        }
        EntityType<?> mob = forme == null ? null : forme.getType();
        // Chauve-souris, perroquet, abeille : voler (saut pour monter)
        if (mob != null && vole(mob) && !j.onGround()) {
            j.setDeltaMovement(v.x, mc.options.keyJump.isDown() ? 0.3 : Math.max(v.y, -0.08), v.z);
        }
        // Poule : chute lente
        if (mob == EntityType.CHICKEN && !j.onGround() && v.y < -0.1) {
            j.setDeltaMovement(v.x, -0.1, v.z);
        }
        boolean araignee = mob == EntityType.SPIDER || mob == EntityType.CAVE_SPIDER;
        if ((slime || araignee || Miettes.pattes) && j.horizontalCollision) {
            j.setDeltaMovement(v.x, j.isShiftKeyDown() ? 0 : 0.25, v.z);
        }
        if (ailes && !j.onGround() && !j.isInWater()) {
            if (mc.options.keyJump.isDown()) j.setDeltaMovement(v.x, 0.35, v.z);
            else if (v.y < -0.1) j.setDeltaMovement(v.x, -0.1, v.z);
        }

        if (elastique && j.onGround() && vitesseY < -0.3) {
            Vec3 w = j.getDeltaMovement();
            j.setDeltaMovement(w.x, -vitesseY * 0.8, w.z);
        }
        doubleSaut(mc, j);
        particules(mc, j);
        animer(j);
        Miettes.tick(mc, j);
    }

    private static void devenirBateau(Minecraft mc) {
        forme = new Boat(mc.level, mc.player.getX(), mc.player.getY(), mc.player.getZ());
        bateau = true;
    }

    private static void clicDroit(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!actif || !event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!mc.player.getMainHandItem().isEmpty()) return;
        // avec une faculté, le clic droit sert aux attaques
        if (Facultes.actives()) return;

        HitResult cible = mc.hitResult;
        if (cible instanceof EntityHitResult m && m.getEntity() instanceof EnderDragonPart part) {
            cible = new EntityHitResult(part.parentMob);
        }
        // Déjà en mob : clic droit = pouvoir (sauf si on vise un autre mob)
        if (forme instanceof LivingEntity && !slime && !(cible instanceof EntityHitResult)) {
            pouvoir(mc, forme.getType());
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        if (cible instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity animal
                && !(animal instanceof Player)) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    private static void animer(LocalPlayer j) {
        if (forme == null) return;
        forme.setPos(j.position());
        forme.tickCount++;
        float yaw = bateau ? j.getYRot() : j.yBodyRot;
        forme.setYRot(yaw);
        forme.yRotO = yaw;
        if (forme instanceof EnderDragon d) {
            d.setYRot(yaw + 180);
            d.yRotO = yaw + 180;
            for (double[] pos : d.positions) {
                pos[0] = yaw + 180;
                pos[1] = j.getY();
            }
            d.oFlapTime = d.flapTime;
            d.flapTime += 0.05F;
        }
        if (forme instanceof LivingEntity f) {
            f.yBodyRot = f.yBodyRotO = j.yBodyRot;
            f.yHeadRot = f.yHeadRotO = j.yHeadRot;
            f.setXRot(j.getXRot());
            f.xRotO = j.getXRot();
            double dx = j.getX() - j.xo, dz = j.getZ() - j.zo;
            f.walkAnimation.update(Math.min((float) Math.sqrt(dx * dx + dz * dz) * 4, 1), 0.4F);
        }
    }

    private static void dessiner(RenderPlayerEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getEntity() != mc.player) return;
        if (actif && mc.player.isInvisible()) {
            event.setCanceled(true);
            return;
        }
        if (forme == null && bloc == null) {
            if (actif && !elastique && !mc.player.isInvisible()) {
                if (!(mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen)) {
                    event.setCanceled(true);
                }
                return;
            }
            if (actif && elastique) {
                float h = (float) Math.min(Math.abs(mc.player.getDeltaMovement().y), 0.8);
                event.getPoseStack().pushPose();
                event.getPoseStack().scale(1 - h * 0.4F, 1 + h, 1 - h * 0.4F);
                etire = true;
            }
            return;
        }
        event.setCanceled(true);
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        float t = mc.player.getScale();
        pose.scale(t, t, t);
        if (bloc != null) {
            pose.translate(-0.5, 0, -0.5);
            mc.getBlockRenderer().renderSingleBlock(bloc, pose, event.getMultiBufferSource(),
                    event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        } else {
            mc.getEntityRenderDispatcher().render(forme, 0, 0, 0, forme.getYRot(),
                    event.getPartialTick(), pose, event.getMultiBufferSource(), event.getPackedLight());
        }
        pose.popPose();
    }

    private static void doubleSaut(Minecraft mc, LocalPlayer j) {
        boolean saute = mc.options.keyJump.isDown();
        boolean auSol = j.onGround();
        if (auSol) {
            doubleSautUtilise = false;
        } else if (saute && !sautEnfonce && !etaitAuSol && !doubleSautUtilise && !ailes
                && !j.getAbilities().mayfly && !j.isInWater() && !j.onClimbable()
                && !j.isFallFlying() && !j.isPassenger()) {
            Vec3 v = j.getDeltaMovement();
            j.setDeltaMovement(v.x, 0.5, v.z);
            doubleSautUtilise = true;
            nuage(mc, j, j.po
