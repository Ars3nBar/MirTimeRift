package ru.mirtime.rift.managers;

import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import ru.mirtime.rift.MirTimeRift;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class RiftManager {

    private final MirTimeRift plugin;
    private final PortalVisualManager visualManager;
    private final LootLimitManager lootLimitManager;
    private final Random random = new Random();

    private File dataFile;
    private FileConfiguration dataConfig;

    private Location pos1;
    private Location pos2;
    private Location portalCenter;
    private double portalRadius = 2.0;

    private final List<Location> riftSpawns = new ArrayList<>();
    private final List<Location> exitZones = new ArrayList<>();

    private boolean isOpen = false;
    private int secondsRemaining = 21600;
    private BukkitTask mainTask;

    public RiftManager(MirTimeRift plugin, PortalVisualManager visualManager, LootLimitManager lootLimitManager) {
        this.plugin = plugin;
        this.visualManager = visualManager;
        this.lootLimitManager = lootLimitManager;
    }

    public void loadData() {
        dataFile = new File(plugin.getDataFolder(), "data.yml");
        if (!dataFile.exists()) {
            try {
                dataFile.getParentFile().mkdirs();
                dataFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("Не удалось создать data.yml: " + e.getMessage());
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);

        this.pos1 = dataConfig.getLocation("portal.pos1");
        this.pos2 = dataConfig.getLocation("portal.pos2");
        recalculatePortalBounds();

        riftSpawns.clear();
        List<?> rawSpawns = dataConfig.getList("rift-spawns");
        if (rawSpawns != null) {
            for (Object obj : rawSpawns) {
                if (obj instanceof Location loc) {
                    riftSpawns.add(loc);
                }
            }
        }

        exitZones.clear();
        List<?> rawExits = dataConfig.getList("exit-zones");
        if (rawExits != null) {
            for (Object obj : rawExits) {
                if (obj instanceof Location loc) {
                    exitZones.add(loc);
                }
            }
        }

        this.secondsRemaining = plugin.getConfig().getInt("settings.cooldown-seconds", 21600);
        this.isOpen = false;

        if (portalCenter != null) {
            visualManager.spawnPortalVisuals(portalCenter, portalRadius, false);
        }
    }

    public void saveData() {
        if (dataConfig == null || dataFile == null) return;
        dataConfig.set("portal.pos1", pos1);
        dataConfig.set("portal.pos2", pos2);
        dataConfig.set("rift-spawns", riftSpawns);
        dataConfig.set("exit-zones", exitZones);
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Ошибка сохранения data.yml: " + e.getMessage());
        }
    }

    public void recalculatePortalBounds() {
        if (pos1 == null || pos2 == null || pos1.getWorld() == null || !pos1.getWorld().equals(pos2.getWorld())) {
            portalCenter = null;
            return;
        }
        double cx = (pos1.getX() + pos2.getX()) / 2.0 + 0.5;
        double cy = (pos1.getY() + pos2.getY()) / 2.0 + 0.5;
        double cz = (pos1.getZ() + pos2.getZ()) / 2.0 + 0.5;
        this.portalCenter = new Location(pos1.getWorld(), cx, cy, cz);

        double dx = Math.abs(pos1.getX() - pos2.getX()) + 1.0;
        double dy = Math.abs(pos1.getY() - pos2.getY()) + 1.0;
        double dz = Math.abs(pos1.getZ() - pos2.getZ()) + 1.0;
        this.portalRadius = Math.max(1.5, Math.max(dx, Math.max(dy, dz)) / 2.0);
    }

    public void startTask() {
        if (mainTask != null) mainTask.cancel();

        mainTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            secondsRemaining--;

            if (isOpen) {
                updateOpenState();
            } else {
                updateClosedState();
            }
        }, 20L, 20L);
    }

    private void updateClosedState() {
        if (secondsRemaining <= 0) {
            openRift();
            return;
        }
        String formatted = formatTime(secondsRemaining);
        visualManager.updateHologramText(
                "<gradient:#a18cd1:#fbc2eb><bold>ПРОСТРАНСТВЕННЫЙ РАЗЛОМ</bold></gradient>\n" +
                "<red>✖ СТАТУС: ЗАКРЫТ</red>\n" +
                "<gray>Открытие через: <white>" + formatted + "</white>"
        );
    }

    private void updateOpenState() {
        if (secondsRemaining <= 0) {
            closeRift();
            return;
        }

        int entryLockThreshold = plugin.getConfig().getInt("settings.entry-close-before-seconds", 600);
        boolean entryAllowed = secondsRemaining > entryLockThreshold;
        String formatted = formatTime(secondsRemaining);

        if (entryAllowed) {
            visualManager.updateHologramText(
                    "<gradient:#00f2fe:#4facfe><bold>ПРОСТРАНСТВЕННЫЙ РАЗЛОМ</bold></gradient>\n" +
                    "<green>✔ ВХОД ОТКРЫТ</green>\n" +
                    "<gray>До схлопывания: <white>" + formatted + "</white>"
            );
        } else {
            visualManager.updateHologramText(
                    "<gradient:#ff0844:#ffb199><bold>РАЗЛОМ НЕСТАБИЛЕН</bold></gradient>\n" +
                    "<red>✖ ВХОД ЗАПЕЧАТАН</red>\n" +
                    "<gray>Схлопывание через: <red>" + formatted + "</red>"
            );
        }

        if (secondsRemaining == 300) {
            String warn = plugin.getConfig().getString("messages.prefix", "")
                    + plugin.getConfig().getString("messages.portal-warning-5m", "");
            World riftWorld = getRiftWorld();
            if (riftWorld != null) {
                for (Player p : riftWorld.getPlayers()) {
                    p.sendMessage(plugin.mm().deserialize(warn));
                    p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.8f, 0.7f);
                }
            }
        }
    }
    public void openRift() {
        this.isOpen = true;
        this.secondsRemaining = plugin.getConfig().getInt("settings.duration-seconds", 1800);
        lootLimitManager.resetRaidCounters();
        plugin.getCrateAndBossManager().onRiftOpened(getRiftWorld());

        if (portalCenter != null) {
            visualManager.spawnPortalVisuals(portalCenter, portalRadius, true);
        }

        String titleText = plugin.getConfig().getString("messages.portal-opened-title", "<aqua>РАЗЛОМ ОТКРЫТ</aqua>");
        String subText = plugin.getConfig().getString("messages.portal-opened-subtitle", "");

        Title title = Title.title(
                plugin.mm().deserialize(titleText),
                plugin.mm().deserialize(subText),
                Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(4), Duration.ofSeconds(1))
        );

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showTitle(title);
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.9f, 0.8f);
        }
    }

    public void closeRift() {
        this.isOpen = false;
        this.secondsRemaining = plugin.getConfig().getInt("settings.cooldown-seconds", 21600);

        if (portalCenter != null) {
            visualManager.spawnPortalVisuals(portalCenter, portalRadius, false);
        }

        World riftWorld = getRiftWorld();
        String collapseMsg = plugin.getConfig().getString("messages.prefix", "")
                + plugin.getConfig().getString("messages.portal-collapsed", "");

        if (riftWorld != null) {
            for (Player p : new ArrayList<>(riftWorld.getPlayers())) {
                p.sendMessage(plugin.mm().deserialize(collapseMsg));
                p.playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 0.6f);
                p.setHealth(0.0);
            }
        }

        plugin.getCrateAndBossManager().cleanupEntities(riftWorld);

        String worldName = plugin.getConfig().getString("settings.rift-world", "rift_world");
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mv regen " + worldName + " -s");
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mvconfirm");
        }, 100L);
    }

    public boolean isInsidePortalBox(Location loc) {
        if (pos1 == null || pos2 == null || loc.getWorld() == null || !loc.getWorld().equals(pos1.getWorld())) {
            return false;
        }
        double minX = Math.min(pos1.getX(), pos2.getX()) - 0.3;
        double maxX = Math.max(pos1.getX(), pos2.getX()) + 1.3;
        double minY = Math.min(pos1.getY(), pos2.getY()) - 0.2;
        double maxY = Math.max(pos1.getY(), pos2.getY()) + 1.2;
        double minZ = Math.min(pos1.getZ(), pos2.getZ()) - 0.3;
        double maxZ = Math.max(pos1.getZ(), pos2.getZ()) + 1.3;

        return loc.getX() >= minX && loc.getX() <= maxX
                && loc.getY() >= minY && loc.getY() <= maxY
                && loc.getZ() >= minZ && loc.getZ() <= maxZ;
    }

    public boolean isInsideExitZone(Location loc) {
        if (exitZones.isEmpty() || loc.getWorld() == null) return false;
        for (Location exit : exitZones) {
            if (exit.getWorld() != null && exit.getWorld().equals(loc.getWorld())) {
                if (exit.distanceSquared(loc) <= 4.5) {
                    return true;
                }
            }
        }
        return false;
    }

    public void pushPlayerBack(Player player) {
        if (portalCenter == null) return;
        Vector dir = player.getLocation().toVector().subtract(portalCenter.toVector());
        dir.setY(0.25);
        if (dir.lengthSquared() < 0.01) {
            dir = player.getLocation().getDirection().multiply(-1).setY(0.25);
        }
        double power = plugin.getConfig().getDouble("settings.knockback-strength", 1.2);
        player.setVelocity(dir.normalize().multiply(power));
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 0.8f, 0.6f);
    }

    public void teleportIntoRift(Player player) {
        World riftWorld = getRiftWorld();
        if (riftWorld == null) {
            player.sendMessage(plugin.mm().deserialize("<red>Ошибка: мир измерения не загружен!</red>"));
            return;
        }

        Location target;
        if (!riftSpawns.isEmpty()) {
            target = riftSpawns.get(random.nextInt(riftSpawns.size())).clone();
            target.setWorld(riftWorld);
        } else {
            target = riftWorld.getSpawnLocation();
        }

        player.teleport(target);
        player.playSound(target, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 0.75f);
        player.sendMessage(plugin.mm().deserialize(
                plugin.getConfig().getString("messages.prefix", "") +
                "<gray>Вы вошли в нестабильный разлом! Найдите редкий лут и успейте выйти до закрытия.</gray>"
        ));
    }

    public void extractPlayerToSpawn(Player player) {
        World mainWorld = portalCenter != null ? portalCenter.getWorld() : Bukkit.getWorlds().get(0);
        Location spawnLoc = mainWorld.getSpawnLocation();
        player.teleport(spawnLoc);
        player.playSound(spawnLoc, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.1f);
        player.sendMessage(plugin.mm().deserialize(
                plugin.getConfig().getString("messages.prefix", "") +
                "<green>Эвакуация прошла успешно! Весь добытый лут сохранён.</green>"
        ));
    }

    public World getRiftWorld() {
        String name = plugin.getConfig().getString("settings.rift-world", "rift_world");
        return Bukkit.getWorld(name);
    }

    public String formatTime(int totalSeconds) {
        int h = totalSeconds / 3600;
        int m = (totalSeconds % 3600) / 60;
        int s = totalSeconds % 60;
        if (h > 0) {
            return String.format("%02d:%02d:%02d", h, m, s);
        }
        return String.format("%02d:%02d", m, s);
    }

    public void setPos1(Location pos1) {
        this.pos1 = pos1.getBlock().getLocation();
    }

    public void setPos2(Location pos2) {
        this.pos2 = pos2.getBlock().getLocation();
    }

    public Location getPos1() { return pos1; }
    public Location getPos2() { return pos2; }
    public Location getPortalCenter() { return portalCenter; }
    public double getPortalRadius() { return portalRadius; }
    public boolean isOpen() { return isOpen; }
    public int getSecondsRemaining() { return secondsRemaining; }

    public void addRiftSpawn(Location loc) {
        riftSpawns.add(loc.clone());
        saveData();
    }

    public void addExitZone(Location loc) {
        exitZones.add(loc.getBlock().getLocation().add(0.5, 0.5, 0.5));
        saveData();
    }
}
