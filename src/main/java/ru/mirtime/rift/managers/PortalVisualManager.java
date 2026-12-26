package ru.mirtime.rift.managers;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import ru.mirtime.rift.MirTimeRift;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PortalVisualManager {

    private final MirTimeRift plugin;
    private final List<RingSegment> segments = new ArrayList<>();
    private UUID coreEntityId;
    private UUID hologramEntityId;
    private BukkitTask animationTask;
    private double tickAngle = 0.0;

    private static class RingSegment {
        final UUID entityId;
        final int ringIndex;
        final double baseAngle;
        final double radius;

        RingSegment(UUID entityId, int ringIndex, double baseAngle, double radius) {
            this.entityId = entityId;
            this.ringIndex = ringIndex;
            this.baseAngle = baseAngle;
            this.radius = radius;
        }
    }

    public PortalVisualManager(MirTimeRift plugin) {
        this.plugin = plugin;
    }

    public void spawnPortalVisuals(Location center, double portalRadius, boolean isOpen) {
        despawnPortalEntities();
        if (center == null || center.getWorld() == null) return;

        World world = center.getWorld();

        // Очистка старых дисплеев после перезагрузки сервера, если остались
        for (Entity nearby : world.getNearbyEntities(center, portalRadius + 4, portalRadius + 4, portalRadius + 4)) {
            if (nearby.getScoreboardTags().contains("mirtime_rift_visual")) {
                nearby.remove();
            }
        }

        // 1. Голограмма над порталом
        Location holoLoc = center.clone().add(0, portalRadius + 1.35, 0);
        TextDisplay holo = world.spawn(holoLoc, TextDisplay.class, td -> {
            td.setBillboard(Display.Billboard.CENTER);
            td.setBackgroundColor(Color.fromARGB(140, 10, 15, 25));
            td.setShadowed(true);
            td.setSeeThrough(false);
            td.addScoreboardTag("mirtime_rift_visual");
            td.setPersistent(false);
        });
        this.hologramEntityId = holo.getUniqueId();

        // 2. Центральное энергетическое ядро
        BlockDisplay core = world.spawn(center, BlockDisplay.class, bd -> {
            bd.setBlock(isOpen ? Material.SEA_LANTERN.createBlockData() : Material.CRYING_OBSIDIAN.createBlockData());
            bd.setBrightness(new Display.Brightness(15, 15));
            bd.setGlowing(isOpen);
            bd.setGlowColorOverride(isOpen ? Color.AQUA : Color.PURPLE);
            bd.setTeleportDuration(2);
            bd.addScoreboardTag("mirtime_rift_visual");
            bd.setPersistent(false);
            float scale = isOpen ? 0.55f : 0.30f;
            bd.setTransformation(new Transformation(
                    new Vector3f(-scale / 2f, -scale / 2f, -scale / 2f),
                    new AxisAngle4f(),
                    new Vector3f(scale, scale, scale),
                    new AxisAngle4f()
            ));
        });
        this.coreEntityId = core.getUniqueId();

        // 3. Три концентрических вращающихся кольца из BlockDisplay
        double[] radii = {portalRadius * 0.88, portalRadius * 0.62, portalRadius * 0.38};
        int[] counts = {16, 12, 8};
        Material[] openMats = {Material.AMETHYST_BLOCK, Material.PRISMARINE_BRICKS, Material.LIGHT_BLUE_STAINED_GLASS};
        Material[] closedMats = {Material.OBSIDIAN, Material.SCULK, Material.PURPLE_STAINED_GLASS};

        for (int rIdx = 0; rIdx < 3; rIdx++) {
            double r = Math.max(0.6, radii[rIdx]);
            int count = counts[rIdx];
            Material mat = isOpen ? openMats[rIdx] : closedMats[rIdx];

            for (int i = 0; i < count; i++) {
                double angle = (2.0 * Math.PI * i) / count;
                BlockDisplay seg = world.spawn(center, BlockDisplay.class, bd -> {
                    bd.setBlock(mat.createBlockData());
                    bd.setBrightness(new Display.Brightness(isOpen ? 15 : 6, isOpen ? 15 : 6));
                    bd.setTeleportDuration(2);
                    bd.addScoreboardTag("mirtime_rift_visual");
                    bd.setPersistent(false);
                });
                segments.add(new RingSegment(seg.getUniqueId(), rIdx, angle, r));
            }
        }

        startAnimationLoop(center, isOpen);
    }

    private void startAnimationLoop(Location center, boolean isOpen) {
        if (animationTask != null) {
            animationTask.cancel();
        }

        animationTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (center == null || center.getWorld() == null) return;
            if (!center.getChunk().isLoaded()) return;

            double speed = isOpen ? 0.065 : 0.015;
            tickAngle += speed;

            // Вращение ядра
            if (coreEntityId != null) {
                Entity coreEnt = Bukkit.getEntity(coreEntityId);
                if (coreEnt instanceof BlockDisplay core) {
                    float pulse = isOpen ? (0.55f + 0.12f * (float) Math.sin(tickAngle * 2.5)) : 0.30f;
                    core.setTransformation(new Transformation(
                            new Vector3f(-pulse / 2f, -pulse / 2f, -pulse / 2f),
                            new AxisAngle4f((float) tickAngle, 0.5f, 1.0f, 0.3f),
                            new Vector3f(pulse, pulse, pulse),
                            new AxisAngle4f()
                    ));
                }
            }

            // Вращение 3 колец в разных плоскостях
            for (RingSegment seg : segments) {
                Entity ent = Bukkit.getEntity(seg.entityId);
                if (!(ent instanceof BlockDisplay bd)) continue;

                double dir = (seg.ringIndex % 2 == 0) ? 1.0 : -1.35;
                double curAngle = seg.baseAngle + tickAngle * dir;

                double lx = Math.cos(curAngle) * seg.radius;
                double ly = Math.sin(curAngle) * seg.radius;
                double lz = 0.0;

                // Наклон плоскостей для объёмного 3D-эффекта гироскопа
                double tilt = (seg.ringIndex == 0) ? 0.15 : (seg.ringIndex == 1 ? -0.45 : 0.55);
                double rotY = tickAngle * (seg.ringIndex == 1 ? 0.6 : -0.4);

                double yTilted = ly * Math.cos(tilt) - lz * Math.sin(tilt);
                double zTilted = ly * Math.sin(tilt) + lz * Math.cos(tilt);

                double finalX = lx * Math.cos(rotY) + zTilted * Math.sin(rotY);
                double finalZ = -lx * Math.sin(rotY) + zTilted * Math.cos(rotY);

                Location targetLoc = center.clone().add(finalX, yTilted, finalZ);
                bd.teleport(targetLoc);

                float s = isOpen ? 0.28f : 0.20f;
                bd.setTransformation(new Transformation(
                        new Vector3f(-s / 2f, -s / 2f, -s / 2f),
                        new AxisAngle4f((float) curAngle, 0f, 0f, 1f),
                        new Vector3f(s, s * 1.4f, s),
                        new AxisAngle4f()
                ));
            }

            // Частицы вокруг центра
            if (isOpen) {
                center.getWorld().spawnParticle(Particle.END_ROD, center, 2, 0.6, 0.6, 0.6, 0.02);
                center.getWorld().spawnParticle(Particle.PORTAL, center, 6, 0.9, 0.9, 0.9, 0.15);
            } else {
                center.getWorld().spawnParticle(Particle.SMOKE, center, 1, 0.3, 0.3, 0.3, 0.01);
            }
        }, 1L, 2L);
    }

    public void updateHologramText(String miniMessageText) {
        if (hologramEntityId == null) return;
        Entity ent = Bukkit.getEntity(hologramEntityId);
        if (ent instanceof TextDisplay td) {
            td.text(plugin.mm().deserialize(miniMessageText));
        }
    }

    public void despawnPortalEntities() {
        if (animationTask != null) {
            animationTask.cancel();
            animationTask = null;
        }
        for (RingSegment seg : segments) {
            Entity ent = Bukkit.getEntity(seg.entityId);
            if (ent != null) ent.remove();
        }
        segments.clear();

        if (coreEntityId != null) {
            Entity core = Bukkit.getEntity(coreEntityId);
            if (core != null) core.remove();
            coreEntityId = null;
        }
        if (hologramEntityId != null) {
            Entity holo = Bukkit.getEntity(hologramEntityId);
            if (holo != null) holo.remove();
            hologramEntityId = null;
        }
    }
}
