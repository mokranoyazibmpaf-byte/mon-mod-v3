package com.example.essaimcubes;

import com.mojang.blaze3d.platform.NativeImage;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3f;

/** Facultés d'anime : menu, barre d'attaques, tirs. */
final class Facultes {
    private enum Genre { RAYON, ATTIRE, REPOUSSE, ZONE, BOUCLIER, TELEPORT, NOTE, VOIR,
            FEU, GEL, FOUDRE, METEORE, TEMPS, SOIN, ELAN, GEANT, CLONE }

    private record Attaque(String nom, Genre genre, int couleur, float degats) {}

    private record Heros(String nom, Attaque... attaques) {}

    // Nom|Attaque:GENRE:couleur:dégâts|...  (même format dans config/essaimcubes/heros.txt)
    private static final String[] LISTE = {
        "Gojo|Bleu:ATTIRE:2266FF:8|Rouge:REPOUSSE:FF2222:14|Violet:RAYON:AA22FF:30|Infini:BOUCLIER:88DDFF:0|Vide infini:TEMPS:222266:0",
        "Sukuna|Démanteler:RAYON:CC0000:16|Flèche de feu:METEORE:FF6600:26|Sanctuaire:ZONE:880000:24|Régénération:SOIN:FF8888:0",
        "Goku|Kamehameha:RAYON:33BBFF:26|Genki-dama:METEORE:AAEEFF:40|Transmission:TELEPORT:FFFFFF:0|Super Saiyan:ELAN:FFDD00:0",
        "Vegeta|Galick Gun:RAYON:AA33FF:24|Final Flash:RAYON:FFFF66:34|Big Bang:METEORE:66CCFF:28",
        "Naruto|Rasengan:REPOUSSE:66CCFF:16|Rasen-shuriken:RAYON:DDEEFF:28|Multi-clonage:CLONE:FFAA00:0|Mode Kyubi:ELAN:FF8800:0",
        "Sasuke|Chidori:RAYON:88AAFF:20|Kirin:FOUDRE:CCDDFF:30|Amaterasu:FEU:111111:14|Susanoo:BOUCLIER:7722CC:0",
        "Luffy|Gum-Gum Pistol:RAYON:FF6666:14|Red Hawk:FEU:FF3300:20|Gear 5:GEANT:FFFFFF:0|Haki des rois:TEMPS:440000:0",
        "Zoro|Tatsumaki:ATTIRE:33AA55:14|Sanzen Sekai:ZONE:55DD88:26|Ashura:RAYON:225533:30",
        "Meliodas|Full Counter:REPOUSSE:553388:28|Hellblaze:FEU:220033:22|Mode démon:ELAN:220022:0|Revenge Counter:ZONE:660066:30",
        "Escanor|Cruel Sun:METEORE:FFAA00:36|The One:GEANT:FFCC33:0|Pride Flare:ZONE:FF7700:26",
        "Ban|Snatch:ATTIRE:CC2222:8|Fox Hunt:ZONE:EE4444:18|Immortalité:SOIN:FF5555:0",
        "Ichigo|Getsuga Tensho:RAYON:2244AA:26|Bankai:ELAN:111111:0|Shunpo:TELEPORT:333333:0",
        "Eren|Forme titan:GEANT:AA6644:0|Cri du Fondateur:TEMPS:FFDDAA:0|Durcissement:BOUCLIER:AACCDD:0",
        "Tanjiro|Roue d'eau:ZONE:3388FF:16|Danse du feu:FEU:FF4400:22",
        "Saitama|Coup normal:REPOUSSE:FFEE88:30|Coup sérieux:RAYON:FFFFFF:200",
        "Deku|Detroit Smash:REPOUSSE:33CC66:24|Full Cowling:ELAN:55FF99:0",
        "Todoroki|Mur de glace:GEL:AAEEFF:8|Flammes:FEU:FF5500:18",
        "Natsu|Rugissement du dragon:RAYON:FF5500:22|Poing de feu:FEU:FF8800:16",
        "Asta|Black Divider:RAYON:222222:28|Anti-magie:BOUCLIER:990000:0",
        "Jotaro|Ora Ora:ZONE:8855CC:18|Za Warudo:TEMPS:FFDD55:0",
        "Light (Death Note)|Écrire le nom:NOTE:111111:1000|Yeux de shinigami:VOIR:FF0000:0"
    };

    private static List<Heros> tous() {
        List<String> lignes = new ArrayList<>(List.of(LISTE));
        try {
            var fichier = FMLPaths.CONFIGDIR.get().resolve("essaimcubes").resolve("heros.txt");
            if (Files.isRegularFile(fichier)) lignes.addAll(Files.readAllLines(fichier));
        } catch (java.io.IOException e) {
            // fichier illisible : on garde la liste de base
        }
        List<Heros> resultat = new ArrayList<>();
        for (String ligne : lignes) {
            try {
                String[] parties = ligne.split("\\|");
                if (parties.length < 2) continue;
                Attaque[] attaques = new Attaque[parties.length - 1];
                for (int i = 1; i < parties.length; i++) {
                    String[] c = parties[i].split(":");
                    attaques[i - 1] = new Attaque(c[0], Genre.valueOf(c[1].trim()),
                            Integer.parseInt(c[2].trim(), 16), Float.parseFloat(c[3].trim()));
                }
                resultat.add(new Heros(parties[0].trim(), attaques));
            } catch (RuntimeException e) {
                // ligne mal écrite : ignorée
            }
        }
        return resultat;
    }

    /** Transformation : attaques, et skin si config/essaimcubes/skins/nom.png existe. */
    private static void choisir(Minecraft mc, Heros h, boolean fusion) {
        if (fusion && heros != null) {
            List<Attaque> mix = new ArrayList<>(List.of(heros.attaques()));
            mix.addAll(List.of(h.attaques()));
            heros = new Heros(heros.nom() + " + " + h.nom(), mix.toArray(Attaque[]::new));
        } else {
            retirer();
            heros = h;
            EssaimCubes.normal();
            EssaimCubes.actif = true;
            chargerSkin(mc, h.nom());
        }
        choix = 0;
        mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
    }

    private static void chargerSkin(Minecraft mc, String nom) {
        String simple = nom.toLowerCase(Locale.ROOT).split(" ")[0].replaceAll("[^a-z0-9]", "");
        var fichier = FMLPaths.CONFIGDIR.get().resolve("essaimcubes").resolve("skins").resolve(simple + ".png");
        if (!Files.isRegularFile(fichier)) return;
        try (var flux = Files.newInputStream(fichier)) {
            var image = NativeImage.read(flux);
            if (image.getWidth() != 64 || image.getHeight() != 64) {
                image.close();
                return;
            }
            var id = ResourceLocation.fromNamespaceAndPath("essaimcubes", "skins/" + simple);
            mc.getTextureManager().register(id, new DynamicTexture(image));
            Miettes.autre = id;
        } catch (java.io.IOException e) {
            // skin illisible : on garde le tien
        }
    }

    private static Heros heros;
    private static boolean barre, chargeait;
    private static int choix, charge;
    private static long dernierClic;
    private static LivingEntity condamne;
    private static int delai;

    static boolean actives() {
        return heros != null;
    }

    static void retirer() {
        heros = null;
        barre = chargeait = false;
        charge = 0;
        condamne = null;
        Miettes.autre = null;
    }

    static void enregistrer() {
        // double clic droit en l'air, main vide : ouvre ou ferme la barre
        NeoForge.EVENT_BUS.addListener((InputEvent.MouseButton.Pre e) -> {
            Minecraft mc = Minecraft.getInstance();
            if (e.getButton() != 1 || e.getAction() != 1 || heros == null || mc.screen != null || mc.player == null
                    || !mc.player.getMainHandItem().isEmpty() || mc.hitResult == null
                    || mc.hitResult.getType() != net.minecraft.world.phys.HitResult.Type.MISS) return;
            long maintenant = System.currentTimeMillis();
            if (maintenant - dernierClic < 400) {
                barre = !barre;
                charge = 0;
                dernierClic = 0;
            } else {
                dernierClic = maintenant;
            }
        });
        NeoForge.EVENT_BUS.addListener((InputEvent.InteractionKeyMappingTriggered e) -> {
            if (barre && e.isAttack()) {
                e.setCanceled(true);
                e.setSwingHand(false);
            }
        });
        NeoForge.EVENT_BUS.addListener((InputEvent.MouseScrollingEvent e) -> {
            if (!barre || e.getScrollDeltaY() == 0) return;
            int n = heros.attaques().length;
            choix = (choix + (e.getScrollDeltaY() > 0 ? n - 1 : 1)) % n;
            e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(Facultes::afficher);
        // E ouvre les attaques à la place de l'inventaire quand la barre est là
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Opening e) -> {
            if (barre && heros != null && e.getNewScreen() instanceof InventoryScreen) e.setNewScreen(new Inventaire());
        });
    }

    static void tick(Minecraft mc) {
        if (condamne != null && --delai <= 0) {
            LivingEntity cible = condamne;
            condamne = null;
            EssaimCubes.surServeur(mc, p -> {
                var e = p.serverLevel().getEntity(cible.getUUID());
                if (e instanceof LivingEntity v && !(v instanceof Player)) v.hurt(p.damageSources().magic(), 1000);
            });
        }
        if (!barre) return;
        boolean appuie = mc.screen == null && mc.options.keyAttack.isDown();
        if (appuie) charge = Math.min(charge + 1, 30);
        else if (chargeait && mc.screen == null) {
            lancer(mc, heros.attaques()[choix], 0.5F + charge / 30F);   // plus on charge, plus c'est fort
            charge = 0;
        }
        chargeait = appuie;
    }

    private static void lancer(Minecraft mc, Attaque a, float force) {
        if (a.genre() == Genre.GEANT) {
            EssaimCubes.taille = EssaimCubes.taille == 3 ? 1 : 3;
            EssaimCubes.appliquer(mc);
            return;
        }
        if (a.genre() == Genre.CLONE) {
            for (int i = 0; i < 3; i++) EssaimCubes.creerClone(mc);
            return;
        }
        if (a.genre() == Genre.BOUCLIER) {
            EssaimCubes.bouclier = !EssaimCubes.bouclier;
            return;
        }
        EssaimCubes.surServeur(mc, p -> {
            ServerLevel monde = p.serverLevel();
            Vector3f couleur = new Vector3f((a.couleur() >> 16 & 255) / 255F,
                    (a.couleur() >> 8 & 255) / 255F, (a.couleur() & 255) / 255F);
            var poussiere = new DustParticleOptions(couleur, 2);
            Vec3 oeil = p.getEyePosition(), regard = p.getLookAngle();
            float degats = a.degats() * force;
            Vec3 vise = p.pick(32, 1, false).getLocation();
            switch (a.genre()) {
                case RAYON -> {
                    for (int d = 2; d <= 32; d++) {
                        Vec3 q = oeil.add(regard.scale(d));
                        monde.sendParticles(poussiere, q.x, q.y, q.z, 15, 0.4 * force, 0.4 * force, 0.4 * force, 0);
                        frapper(p, q, 1.5 * force, degats, Vec3.ZERO);
                    }
                }
                case ATTIRE, REPOUSSE -> {
                    Vec3 q = a.genre() == Genre.ATTIRE ? vise : oeil.add(regard.scale(5));
                    monde.sendParticles(poussiere, q.x, q.y, q.z, 200, 1, 1, 1, 0);
                    for (LivingEntity x : autour(p, q, 8)) {
                        Vec3 vers = q.subtract(x.position()).normalize().scale(a.genre() == Genre.ATTIRE ? 1.2 : -2);
                        x.hurt(p.damageSources().playerAttack(p), degats);
                        x.setDeltaMovement(vers.x, vers.y + 0.3, vers.z);
                        x.hurtMarked = true;
                    }
                    if (a.genre() == Genre.REPOUSSE)
                        monde.explode(p, q.x, q.y, q.z, 2 * force, Level.ExplosionInteraction.NONE);
                }
                case ZONE -> {
                    monde.sendParticles(poussiere, p.getX(), p.getY() + 1, p.getZ(), 800, 6, 2, 6, 0);
                    frapper(p, p.position(), 10, degats, Vec3.ZERO);
                }
                case TELEPORT -> {
                    Vec3 but = vise.subtract(regard);
                    monde.sendParticles(ParticleTypes.POOF, p.getX(), p.getY() + 1, p.getZ(), 30, 0.3, 0.8, 0.3, 0);
                    p.teleportTo(but.x, but.y, but.z);
                }
                case NOTE -> {
                    // la première créature dans le viseur : elle tombe 2 secondes plus tard (40 ticks)
                    for (int d = 1; d <= 32; d++) {
                        var cibles = autour(p, oeil.add(regard.scale(d)), 0.8);
                        if (cibles.isEmpty()) continue;
                        LivingEntity x = cibles.get(0);
                        mc.execute(() -> { condamne = x; delai = 40; });
                        p.displayClientMessage(Component.literal("Nom écrit : " + x.getName().getString()), true);
                        break;
                    }
                }
                case VOIR -> {
                    for (LivingEntity x : autour(p, p.position(), 40))
                        x.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200));
                }
                case FEU, GEL, TEMPS -> {
                    Vec3 centre = a.genre() == Genre.TEMPS ? p.position() : vise;
                    monde.sendParticles(poussiere, centre.x, centre.y + 1, centre.z, 300, 3, 1.5, 3, 0);
                    for (LivingEntity x : autour(p, centre, a.genre() == Genre.TEMPS ? 16 : 5)) {
                        if (a.genre() == Genre.FEU) x.igniteForSeconds(6);
                        else x.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 255));
                        if (degats > 0) x.hurt(p.damageSources().playerAttack(p), degats);
                    }
                }
                case FOUDRE, METEORE -> {
                    if (a.genre() == Genre.FOUDRE) {
                        var eclair = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(monde);
                        eclair.moveTo(vise);
                        eclair.setVisualOnly(true);
                        monde.addFreshEntity(eclair);
                    } else {
                        for (int h = 0; h < 14; h++)
                            monde.sendParticles(poussiere, vise.x, vise.y + h, vise.z, 40, 1.5, 0.5, 1.5, 0);
                        monde.explode(p, vise.x, vise.y, vise.z, 3 * force, Level.ExplosionInteraction.NONE);
                    }
                    frapper(p, vise, 4, degats, Vec3.ZERO);
                }
                case SOIN -> p.heal(20);
                case ELAN -> {
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600, 3));
                    p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 3));
                    monde.sendParticles(poussiere, p.getX(), p.getY() + 1, p.getZ(), 200, 0.6, 1, 0.6, 0);
                }
                default -> {}
            }
        });
    }

    private static java.util.List<LivingEntity> autour(ServerPlayer p, Vec3 point, double rayon) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(point, point).inflate(rayon),
                x -> x != p && !(x instanceof Player));
    }

    private static void frapper(ServerPlayer p, Vec3 point, double rayon, float degats, Vec3 elan) {
        for (LivingEntity x : autour(p, point, rayon)) x.hurt(p.damageSources().playerAttack(p), degats);
    }

    private static void afficher(RenderGuiEvent.Post e) {
        if (!barre) return;
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = e.getGuiGraphics();
        Attaque[] liste = heros.attaques();
        int visibles = Math.min(5, liste.length), debut = Math.max(0, Math.min(choix - 2, liste.length - visibles));
        int large = 84, x0 = g.guiWidth() / 2 - visibles * large / 2, y = g.guiHeight() - 72;
        for (int i = debut; i < debut + visibles; i++) {
            int x = x0 + (i - debut) * large;
            g.fill(x + 1, y, x + large - 1, y + 18, i == choix ? 0xFF000000 | liste[i].couleur() : 0x90000000);
            g.drawCenteredString(mc.font, liste[i].nom(), x + large / 2, y + 5, 0xFFFFFF);
        }
        g.fill(g.guiWidth() / 2 - 60, y - 8, g.guiWidth() / 2 + 60, y - 4, 0x90000000);
        g.fill(g.guiWidth() / 2 - 60, y - 8, g.guiWidth() / 2 - 60 + charge * 4, y - 4, 0xFFFFDD33);
    }

    static final class Menu extends Screen {
        private boolean fusion;

        Menu() {
            super(Component.literal("Personnages"));
        }

        @Override
        protected void init() {
            List<Heros> liste = tous();
            int lignes = (liste.size() + 2) / 3, pas = Math.min(21, (height - 56) / lignes);
            for (int i = 0; i < liste.size(); i++) {
                Heros h = liste.get(i);
                addRenderableWidget(Button.builder(Component.literal(h.nom()), b -> {
                    boolean suite = fusion && heros == null;   // fusion : il en faut deux
                    choisir(minecraft, h, fusion);
                    if (!suite) onClose();
                }).bounds(width / 2 - 156 + i % 3 * 105, 28 + i / 3 * pas, 102, pas - 1).build());
            }
            addRenderableWidget(Button.builder(Component.literal("Fusion : non"), b -> {
                fusion = !fusion;
                b.setMessage(Component.literal(fusion ? "Fusion : oui (choisis)" : "Fusion : non"));
            }).bounds(width / 2 - 77, height - 24, 154, 20).build());
            // barre du haut
            addRenderableWidget(Button.builder(Component.literal("Fermer le menu"), b -> onClose())
                    .bounds(width / 2 - 156, 4, 154, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Réinitialiser le personnage"), b -> {
                EssaimCubes.oublier();          // apparence, pouvoirs et attaques
                EssaimCubes.appliquer(minecraft); // taille et effets
                onClose();
            }).bounds(width / 2 + 2, 4, 154, 20).build());
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    /** Toutes les attaques : s'ouvre avec E quand la barre est affichée. */
    static final class Inventaire extends Screen {
        Inventaire() {
            super(Component.literal("Attaques"));
        }

        @Override
        protected void init() {
            Attaque[] liste = heros.attaques();
            int pas = Math.min(22, (height - 30) / ((liste.length + 1) / 2));
            for (int i = 0; i < liste.length; i++) {
                int n = i;
                addRenderableWidget(Button.builder(Component.literal(liste[i].nom()), b -> {
                    choix = n;
                    onClose();
                }).bounds(width / 2 - 156 + i % 2 * 158, 24 + i / 2 * pas, 154, pas - 2).build());
            }
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
