package com.example.essaimcubes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Le corps en miettes : formes, physique, dessin avec le skin, menu. */
final class Miettes {
    static final int HUMAIN = 0, VOITURE = 1, DRAGON = 2, BOULE = 3, MAISON = 4, IMMEUBLE = 5,
            CHATEAU = 6, AVION = 7, ROBOT = 8, ARBRE = 9, ALIEN = 10, PERSO = 11;
    static volatile boolean ailes, queue, cornes, tentacules;
    private static int mains = 1;
    private static List<String> plan = List.of();
    static net.minecraft.resources.ResourceLocation autre; // skin d'un autre joueur
    static volatile int type = HUMAIN;
    static volatile boolean main, pattes;

    private static final class M {
        double x, y, z, px, py, pz;      // place dans la forme, en pixels
        float u, v, t;                   // pixel du skin, taille
        int partie;                      // 1 roue, 2 aile, 3 main, 4 patte
        Vec3 p, o, vit = Vec3.ZERO;
        int libre, retour, attente, vol;
    }

    private static final List<M> liste = new ArrayList<>();
    private static String cle = "", base = "";
    private static double chute, roue, elan;

    static void tick(Minecraft mc, LocalPlayer j) {
        if (EssaimCubes.forme != null || EssaimCubes.bloc != null) {
            liste.clear();
            cle = "";
            return;
        }
        conduire(mc, j);
        String nouvelle = type + " " + main + mains + pattes + (ailes || EssaimCubes.ailes) + queue + cornes + tentacules + plan.hashCode() + autre;
        if (!nouvelle.equals(cle)) construire(j, nouvelle);

        double vy = j.getDeltaMovement().y;
        boolean impact = j.onGround() && chute < -0.6;
        chute = vy;
        double dx = j.getX() - j.xo, dz = j.getZ() - j.zo;
        double marche = Math.min(Math.sqrt(dx * dx + dz * dz) * 4, 1);
        roue += Math.sqrt(dx * dx + dz * dz) * 3;
        double yaw = Math.toRadians(type == HUMAIN ? j.yBodyRot : j.getYRot());
        double cos = Math.cos(yaw), sin = Math.sin(yaw), age = j.tickCount;
        var h = j.getRandom();

        for (M m : liste) {
            m.o = m.p;
            if (impact) {
                m.libre = 15 + h.nextInt(20);
                m.vit = new Vec3((h.nextDouble() - 0.5) * 0.4, h.nextDouble() * 0.2 - 0.15, (h.nextDouble() - 0.5) * 0.4);
                m.retour = 15;
            }
            if (m.libre > 0) {           // miette détachée : gravité et rebond
                m.libre--;
                m.vit = m.vit.add(0, -0.05, 0).scale(0.97);
                Vec3 suite = m.p.add(m.vit);
                BlockPos pos = BlockPos.containing(suite);
                if (mc.level.getBlockState(pos).getCollisionShape(mc.level, pos).isEmpty()) m.p = suite;
                else m.vit = new Vec3(m.vit.x * 0.5, Math.abs(m.vit.y) * 0.3, m.vit.z * 0.5);
                continue;
            }
            double x = m.x, y = m.y, z = m.z;
            if (m.partie == 1) {
                double c = Math.cos(roue), s = Math.sin(roue), ry = y - m.py, rz = z - m.pz;
                y = m.py + ry * c - rz * s;
                z = m.pz + ry * s + rz * c;
            } else if (m.partie == 2) {
                double a = Math.sin(age * 0.3) * 0.6, d = x - m.px;
                x = m.px + d * Math.cos(a);
                y += Math.abs(d) * Math.sin(a);
            } else if (m.partie == 3) {
                x += Math.sin(age * 0.12) * (y - m.py) * 0.35;
                z += Math.sin(age * 0.2) * (y - m.py) * 0.12;
            } else if (m.partie == 5) {
                x += Math.sin(age * 0.15 + z * 0.15 + y * 0.1) * Math.abs(z) * 0.15;
            } else if (m.partie == 4) {
                double d = Math.abs(x - m.px) / 16, phase = age * 0.7 + m.pz;
                y += Math.max(0, Math.sin(phase)) * marche * d * 5;
                z += Math.cos(phase) * marche * d * 4;
            }
            Vec3 cible = j.position().add(new Vec3((cos * x - sin * z) / 16,
                    y / 16, (sin * x + cos * z) / 16).scale(j.getScale()));
            if (m.vol > 0) {              // transfert : les morceaux filent l'un après l'autre
                if (m.attente > 0) m.attente--;
                else {
                    m.vol--;
                    m.p = m.p.lerp(cible(j, m, cos, sin), 0.18).add(0, Math.sin(m.vol * 0.12) * 0.08, 0);
                }
                continue;
            }
            if (m.attente > 0) {          // la miette coule vers le tas, aux pieds
                m.attente--;
                double angle = h.nextDouble() * Math.PI * 2, rayon = h.nextDouble() * 0.9;
                Vec3 tas = j.position().add(Math.cos(angle) * rayon, 0.03 + h.nextDouble() * 0.2 * (1 - rayon),
                        Math.sin(angle) * rayon);
                m.p = m.p.lerp(tas, 0.22);
                continue;
            }
            // collées au corps, sauf pendant qu'elles se reforment
            if (m.retour > 0 && m.p.distanceToSqr(cible) < 100) {
                m.retour--;
                double tourne = m.retour * 0.14;
                Vec3 ecart = cible.subtract(j.position());
                Vec3 spirale = j.position().add(new Vec3(ecart.x, ecart.y, ecart.z).yRot((float) tourne)
                        .multiply(1 + m.retour * 0.03, 1, 1 + m.retour * 0.03));
                m.p = m.p.lerp(spirale, 0.3);
            } else {
                m.retour = 0;
                m.p = cible;
            }
        }
    }

    static void envoler(Minecraft mc) {
        for (M m : liste) {
            m.vol = 30;
            m.attente = mc.player.getRandom().nextInt(15);
        }
    }

    private static Vec3 cible(LocalPlayer j, M m, double cos, double sin) {
        return j.position().add(new Vec3((cos * m.x - sin * m.z) / 16, m.y / 16,
                (sin * m.x + cos * m.z) / 16).scale(j.getScale()));
    }

    private static void conduire(Minecraft mc, LocalPlayer j) {
        if (type != VOITURE && type != DRAGON && type != AVION) {
            elan = 0;
            return;
        }
        if (mc.options.keyUp.isDown()) elan = Math.min(elan + 0.025, type == VOITURE ? 0.9 : 0.7);
        else elan *= mc.options.keyDown.isDown() ? 0.7 : 0.92;
        if (j.horizontalCollision) elan *= 0.5;
        Vec3 dir = Vec3.directionFromRotation(0, j.getYRot()).scale(elan);
        double vy = j.getDeltaMovement().y;
        if (type != VOITURE) {
            if (mc.options.keyJump.isDown()) vy = 0.35;
            else if (!j.onGround()) vy = Math.max(vy, -0.12);
        } else if (j.horizontalCollision && j.onGround() && mc.options.keyUp.isDown()) {
            vy = 0.45;                   // la voiture monte les blocs
        }
        if (elan > 0.05 || type != VOITURE) j.setDeltaMovement(dir.x, vy, dir.z);
    }

    private static void construire(LocalPlayer j, String nouvelle) {
        List<M> avant = new ArrayList<>(liste);
        liste.clear();
        if (type == HUMAIN) {
            boite(-4, 24, -4, 8, 8, 8, 1, 8, 8, 0, 0, 0, 0);       // tête
            boite(-4, 12, -2, 8, 12, 4, 1, 20, 20, 0, 0, 0, 0);    // torse
            boite(-8, 12, -2, 4, 12, 4, 1, 44, 20, 0, 0, 0, 0);    // bras
            boite(4, 12, -2, 4, 12, 4, 1, 36, 52, 0, 0, 0, 0);
            boite(-4, 0, -2, 4, 12, 4, 1, 4, 20, 0, 0, 0, 0);      // jambes
            boite(0, 0, -2, 4, 12, 4, 1, 20, 52, 0, 0, 0, 0);
        } else if (type == VOITURE) {
            boite(-9, 4, -16, 18, 6, 32, 3, 20, 20, 0, 0, 0, 0);   // carrosserie
            boite(-7, 10, -10, 14, 7, 16, 3, 8, 8, 0, 0, 0, 0);    // toit : le visage
            for (int x : new int[] {-12, 9})
                for (int z : new int[] {-14, 7})
                    boite(x, 0, z, 3, 8, 8, 2, 4, 20, 1, 0, 4, z + 4);
        } else if (type == DRAGON) {
            boite(-6, 10, -12, 12, 10, 24, 3, 20, 20, 0, 0, 0, 0); // corps
            boite(-3, 16, 12, 6, 6, 9, 3, 44, 20, 0, 0, 0, 0);     // cou
            boite(-5, 18, 21, 10, 9, 10, 2, 8, 8, 0, 0, 0, 0);     // tête
            boite(-3, 12, -34, 6, 5, 22, 3, 4, 20, 0, 0, 0, 0);    // queue
            boite(-32, 18, -8, 26, 2, 16, 3, 20, 20, 2, -6, 18, 0);
            boite(6, 18, -8, 26, 2, 16, 3, 20, 20, 2, 6, 18, 0);
            for (int x : new int[] {-6, 3}) boite(x, 0, -6, 3, 10, 4, 2, 4, 20, 0, 0, 0, 0);
        } else if (type == MAISON) {
            boite(-20, 0, -20, 40, 24, 40, 4, 20, 20, 0, 0, 0, 0);    // murs
            for (int n = 0; n < 5; n++)                               // toit en pente
                boite(-24 + n * 5, 24 + n * 4, -22, 48 - n * 10, 4, 44, 4, 4, 20, 0, 0, 0, 0);
            boite(-6, 0, 20, 12, 16, 2, 3, 8, 8, 0, 0, 0, 0);         // porte : ton visage
        } else if (type == IMMEUBLE) {
            for (int n = 0; n < 6; n++) {
                boite(-14, n * 14, -14, 28, 10, 28, 4, 20, 20, 0, 0, 0, 0);
                boite(-13, n * 14 + 10, -13, 26, 4, 26, 4, 8, 8, 0, 0, 0, 0);
            }
        } else if (type == CHATEAU) {
            boite(-20, 0, -20, 40, 20, 40, 4, 20, 20, 0, 0, 0, 0);
            for (int x : new int[] {-28, 16})
                for (int z : new int[] {-28, 16}) {
                    boite(x, 0, z, 12, 40, 12, 4, 4, 20, 0, 0, 0, 0);
                    boite(x + 2, 40, z + 2, 8, 8, 8, 4, 8, 8, 0, 0, 0, 0);
                }
        } else if (type == AVION) {
            boite(-5, 10, -24, 10, 9, 48, 3, 20, 20, 0, 0, 0, 0);     // fuselage
            boite(-36, 13, -4, 72, 2, 12, 3, 44, 20, 0, 0, 0, 0);     // ailes
            boite(-15, 14, -24, 30, 2, 7, 3, 4, 20, 0, 0, 0, 0);
            boite(-1, 19, -24, 3, 12, 8, 3, 8, 8, 0, 0, 0, 0);        // dérive
        } else if (type == ROBOT) {
            boite(-8, 52, -6, 16, 14, 12, 4, 8, 8, 0, 0, 0, 0);
            boite(-14, 26, -7, 28, 26, 14, 4, 20, 20, 0, 0, 0, 0);
            for (int x : new int[] {-22, 14}) boite(x, 22, -4, 8, 30, 8, 4, 44, 20, 0, 0, 0, 0);
            for (int x : new int[] {-12, 4}) boite(x, 0, -4, 8, 26, 8, 4, 4, 20, 0, 0, 0, 0);
        } else if (type == ARBRE) {
            boite(-4, 0, -4, 8, 36, 8, 3, 4, 20, 0, 0, 0, 0);
            boite(-20, 36, -20, 40, 24, 40, 5, 20, 20, 0, 0, 0, 0);
        } else if (type == ALIEN) {
            boite(-8, 34, -7, 16, 14, 14, 2, 8, 8, 0, 0, 0, 0);       // grosse tête
            boite(-3, 18, -2, 6, 16, 4, 2, 20, 20, 0, 0, 0, 0);
            for (int x : new int[] {-9, 7}) boite(x, 8, -1, 2, 26, 2, 2, 44, 20, 0, 0, 0, 0);
            for (int x : new int[] {-4, 2}) boite(x, 0, -1, 2, 18, 2, 2, 4, 20, 0, 0, 0, 0);
        } else if (type == PERSO) {
            for (String ligne : plan) {       // x y z largeur hauteur profondeur
                String[] n = ligne.trim().split("\\s+");
                if (n.length != 6 || liste.size() > 1500) continue;
                try {
                    int[] a = new int[6];
                    for (int i = 0; i < 6; i++) a[i] = Math.max(-64, Math.min(64, Integer.parseInt(n[i])));
                    boite(a[0], a[1], a[2], a[3], a[4], a[5], 3, 20, 20, 0, 0, 0, 0);
                } catch (NumberFormatException e) {
                    // ligne de commentaire ou mal écrite : ignorée
                }
            }
        } else {
            for (int x = -9; x <= 9; x += 3)
                for (int y = -9; y <= 9; y += 3)
                    for (int z = -9; z <= 9; z += 3) {
                        double r = Math.sqrt(x * x + y * y + z * z);
                        if (r <= 10 && r > 7) ajouter(x, y + 10, z, 3, 8 + (x + 9) % 8, 15 - (y + 9) % 8, 1, 0, 10, 0);
                    }
        }
        if (main) {                      // un bras qui sort du dos, avec 5 doigts
            for (int k = 0; k < mains; k++) {
                int o = k * 14 - (mains - 1) * 7;
                for (int i = 0; i < 9; i++)
                    ajouter(o * i / 8.0, 20 + i * 2, -4 - i, 3, 45 + i % 3, 30 - i, 3, 0, 20, 0);
                for (int x = -4; x <= 4; x += 2)
                    for (int y = 37; y <= (Math.abs(x) == 4 ? 39 : 43); y += 2)
                        ajouter(o + x, y, -13, 2, 45, 21 + (y % 3), 3, 0, 20, 0);
            }
        }
        if (ailes || EssaimCubes.ailes) {   // grandes ailes en plumes
            for (int c = -1; c <= 1; c += 2)
                for (int n = 0; n < 9; n++)
                    for (int i = 0; i <= 8 + n - (n > 6 ? (n - 6) * 4 : 0); i++)
                        ajouter(c * (4 + n * 3.6), 24 + Math.sin(n * 0.35) * 12 - i * 1.5, -5 - n * 0.3,
                                2.4, 44 + i % 4, 20 + n % 8, 2, c * 4, 22, 0);
        }
        if (queue)
            for (int i = 1; i <= 16; i++) ajouter(0, 12 - i * 0.5, -2 - i * 2, 3, 20 + i % 8, 24, 5, 0, 0, 0);
        if (cornes)
            for (int c = -1; c <= 1; c += 2)
                for (int i = 0; i < 5; i++) ajouter(c * (3 + i * 0.8), 32 + i * 1.6, 0, 2, 9 + i, 9, 0, 0, 0, 0);
        if (tentacules)
            for (int c = -2; c <= 2; c++)
                for (int i = 1; i <= 12; i++) ajouter(c * (1 + i), 18 - i * 0.7, -2 - i * 1.5, 2.2, 21 + c, 21 + i % 8, 5, 0, 0, 0);
        if (pattes) {                    // 8 pattes : montent puis redescendent au sol
            for (int c = -1; c <= 1; c += 2)
                for (int n = 0; n < 4; n++)
                    for (int i = 1; i <= 18; i++) {   // longues pattes
                        double haut = i <= 8 ? 20 + i * 2.6 : 40.8 - (i - 8) * 4.08;
                        ajouter(c * (3 + i * 2.2), haut, (n - 1.5) * (2 + i), 2.2, 21 + i % 6, 21 + n, 4,
                                c * 3, 18, n * 1.8 + (c > 0 ? Math.PI : 0));
                    }
        }
        for (int i = 0; i < liste.size(); i++) {   // les miettes glissent vers la nouvelle forme
            M m = liste.get(i);
            m.p = avant.isEmpty() ? j.position() : avant.get(i % avant.size()).p;
            m.attente = 8 + Math.min(20, Math.max(0, (int) m.y / 3)) + j.getRandom().nextInt(5);   // les pieds remontent en premier
            if (m.partie >= 3 || m.partie == 2 && type == HUMAIN) {                  // ça pousse depuis le dos
                m.p = j.position().add(0, 1.2, 0);
                m.attente = (int) Math.min(25, (Math.abs(m.x) + Math.abs(m.y - 20) + Math.abs(m.z)) / 2);
            }
            m.o = m.p;
            m.retour = 22;
            // seuls des membres changent : le corps reste en place
            if ((type + "" + autre + plan).equals(base) && m.partie < 3 && !(m.partie == 2 && type == HUMAIN)) {
                m.attente = 0;
                m.retour = 0;
            }
        }
        base = type + "" + autre + plan;
        cle = nouvelle;
    }

    /** Coque d'une boîte, texturée avec la zone du skin qui commence en (u, v). */
    private static void boite(int x0, int y0, int z0, int l, int h, int p, int s,
                              int u, int v, int partie, int px, int py, int pz) {
        int nx = Math.max(1, l / s), ny = Math.max(1, h / s), nz = Math.max(1, p / s);
        for (int i = 0; i < nx; i++)
            for (int k = 0; k < ny; k++)
                for (int n = 0; n < nz; n++) {
                    if (i > 0 && i < nx - 1 && k > 0 && k < ny - 1 && n > 0 && n < nz - 1) continue;
                    ajouter(x0 + (i + 0.5) * s, y0 + k * s, z0 + (n + 0.5) * s, s,
                            u + i * (type == HUMAIN ? l : 8) / nx, v + (ny - 1 - k) * (type == HUMAIN ? h : 8) / ny, partie, px, py, pz);
                }
    }

    private static void ajouter(double x, double y, double z, double t, int u, int v,
                                int partie, double px, double py, double pz) {
        M m = new M();
        m.x = x; m.y = y; m.z = z;
        m.t = (float) (t * (0.85 + Math.random() * 0.3)) / 16;
        m.u = (u + 0.5F) / 64;
        m.v = (v + 0.5F) / 64;
        m.partie = partie;
        m.px = px; m.py = py; m.pz = pz;
        liste.add(m);
    }

    static void dessiner(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer j = mc.player;
        if (j == null || !EssaimCubes.actif || j.isInvisible() || liste.isEmpty() && !EssaimCubes.helice) return;
        // la silhouette reste visible même en vue subjective
        boolean premiere = mc.options.getCameraType().isFirstPerson();
        float partiel = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource tampon = mc.renderBuffers().bufferSource();
        RenderType rendu = RenderType.entityCutoutNoCull(autre != null ? autre : j.getSkin().texture());
        VertexConsumer vc = tampon.getBuffer(rendu);
        PoseStack pose = event.getPoseStack();
        int lumiere = LevelRenderer.getLightColor(mc.level, BlockPos.containing(j.getEyePosition()));
        float yaw = type == HUMAIN ? j.yBodyRot : j.getYRot();
        for (M m : liste) {
            // en vue subjective, on ne voit que les miettes écrasées
            if (premiere && m.libre == 0) continue;
            Vec3 p = m.o.lerp(m.p, partiel).subtract(camera);
            pose.pushPose();
            pose.translate(p.x, p.y + m.t / 2, p.z);
            pose.mulPose(Axis.YP.rotationDegrees(-yaw + m.libre * 25));
            if (m.libre > 0) pose.mulPose(Axis.XP.rotationDegrees(m.libre * 30));
            cube(vc, pose.last(), m.t * 0.47F * j.getScale(), m.u, m.v, lumiere);
            pose.popPose();
        }
        if (EssaimCubes.helice) {       // l'hélice tourne au-dessus de la tête
            Vec3 tete = j.getPosition(partiel).add(0, j.getBbHeight() + 0.25, 0).subtract(camera);
            float tour = (j.tickCount + partiel) * 50;
            for (int i = -7; i <= 7; i++) {
                pose.pushPose();
                pose.translate(tete.x, tete.y, tete.z);
                pose.mulPose(Axis.YP.rotationDegrees(tour));
                pose.translate(i * 0.09, i == 0 ? -0.08 : 0, 0);
                cube(vc, pose.last(), 0.045F, 8.5F / 64, 8.5F / 64, lumiere);
                pose.popPose();
            }
        }
        if (Transfert.cible != null) {   // la silhouette 3D à l'endroit visé
            double a = Math.toRadians(j.getYRot()), cos = Math.cos(a), sin = Math.sin(a);
            for (M m : liste) {
                Vec3 p = cible(j, m, cos, sin).add(Transfert.cible.subtract(j.position())).subtract(camera);
                pose.pushPose();
                pose.translate(p.x, p.y + m.t / 2, p.z);
                cube(vc, pose.last(), m.t * 0.3F, m.u, m.v, 0xF000F0);
                pose.popPose();
            }
        }
        tampon.endBatch(rendu);
    }

    private static void cube(VertexConsumer vc, PoseStack.Pose pose, float r, float u, float v, int lumiere) {
        int[][] coins = {{1, 0}, {1, 1}, {0, 1}, {0, 0}};
        for (int axe = 0; axe < 3; axe++)
            for (int sens = -1; sens <= 1; sens 
