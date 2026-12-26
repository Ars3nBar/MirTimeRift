package ru.mirtime.rift.managers;

import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.WitherSkeleton;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import ru.mirtime.rift.MirTimeRift;
import ru.mirtime.rift.items.RiftItems;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class CrateAndBossManager {

    private final MirTimeRift plugin;
    private final LootLimitManager lootLimits;
    private final Random random = new Random();

    private File storageFile;
    private FileConfiguration storageConfig;

    private final List<Location> crateLocations = new ArrayList<>();
    private final Map<UUID, Inventory> activeCrateInventories = new HashMap<>();
    private Location bossSpawnLocation;
    private UUID activeBossId;
    private BossBar bossBar;
    private BukkitTask bossTask;

    public CrateAndBossManager(MirTimeRift plugin, LootLimitManager lootLimits) {
        this.plugin = plugin;
        this.lootLimits = lootLimits;
        loadStorage();
    }

    public void loadStorage() {
        storageFile = new File(plugin.getDataFolder(), "world_objects.yml");
        if (!storageFile.exists()) {
            try {
                storageFile.getParentFile().mkdirs();
                storageFile.createNewFile();
            } catch (IOException ignored) {}
        }
        storageConfig = YamlConfiguration.loadConfiguration(storageFile);

        crateLocations.clear();
        List<?> rawCrates = storageConfig.getList("crates");
        if (rawCrates != null) {
            for (Object o : rawCrates) {
                if (o instanceof Location loc) crateLocations.add(loc);
            }
        }
        this.bossSpawnLocation = storageConfig.getLocation("boss-spawn");
    }

    public void saveStorage() {
        if (storageConfig == null || storageFile == null) return;
        storageConfig.set("crates", crateLocations);
        storageConfig.set("boss-spawn", bossSpawnLocation);
        try {
            storageConfig.save(storageFile);
        } catch (IOException ignored) {}
    }

    public void addCrate(Location loc) {
        Location centered = loc.getBlock().getLocation().add(0.5, 0.0, 0.5);
        crateLocations.add(centered);
        saveStorage();
        spawnSingleCrateEntity(centered);
    }

    public void setBossSpawn(Location loc) {
        this.bossSpawnLocation = loc.clone();
        saveStorage();
    }

    public void onRiftOpened(World riftWorld) {
        cleanupEntities(riftWorld);
        activeCrateInventories.clear();

        if (riftWorld == null) return;

        for (Location loc : crateLocations) {
            Location wLoc = loc.clone();
            wLoc.setWorld(riftWorld);
            spawnSingleCrateEntity(wLoc);
        }

        if (bossSpawnLocation != null) {
            Location bLoc = bossSpawnLocation.clone();
            bLoc.setWorld(riftWorld);
            spawnRiftBoss(bLoc);
        }
    }

    private void spawnSingleCrateEntity(Location loc) {
        if (loc.getWorld() == null) return;
        World w = loc.getWorld();

        w.spawn(loc.clone().add(0, 0.4, 0), BlockDisplay.class, bd -> {
            bd.setBlock(Material.RESPAWN_ANCHOR.createBlockData());
            bd.setGlowing(true);
            bd.setGlowColorOverride(Color.ORANGE);
            bd.addScoreboardTag("mirtime_rift_obj");
            bd.setTransformation(new Transformation(
                    new Vector3f(-0.4f, -0.4f, -0.4f),
                    new AxisAngle4f(),
                    new Vector3f(0.8f, 0.8f, 0.8f),
                    new AxisAngle4f()
            ));
        });

        w.spawn(loc.clone().add(0, 1.15, 0), TextDisplay.class, td -> {
            td.text(plugin.mm().deserialize("<gold><bold>КОНТЕЙНЕР РАЗЛОМА</bold></gold>\n<gray>[ПКМ] Обыскать припасы</gray>"));
            td.setBillboard(Display.Billboard.CENTER);
            td.addScoreboardTag("mirtime_rift_obj");
        });

        w.spawn(loc, Interaction.class, inter -> {
            inter.setInteractionWidth(1.1f);
            inter.setInteractionHeight(1.0f);
            inter.addScoreboardTag("mirtime_rift_obj");
            inter.setMetadata("rift_crate", new FixedMetadataValue(plugin, true));
        });
    }
    public void openCrateForPlayer(Player player, Interaction crateHitbox) {
        UUID id = crateHitbox.getUniqueId();
        Inventory inv = activeCrateInventories.computeIfAbsent(id, k -> generateCrateLoot());
        player.playSound(crateHitbox.getLocation(), Sound.BLOCK_IRON_TRAPDOOR_OPEN, 1.0f, 0.8f);
        player.openInventory(inv);
    }

    private Inventory generateCrateLoot() {
        Inventory inv = Bukkit.createInventory(null, 27, plugin.mm().deserialize("<dark_gray>Контейнер Разлома</dark_gray>"));

        inv.setItem(random.nextInt(27), new ItemStack(Material.GOLDEN_APPLE, 2 + random.nextInt(4)));
        inv.setItem(random.nextInt(27), new ItemStack(Material.DIAMOND, 4 + random.nextInt(8)));
        inv.setItem(random.nextInt(27), new ItemStack(Material.EXPERIENCE_BOTTLE, 16 + random.nextInt(24)));
        inv.setItem(random.nextInt(27), RiftItems.createShotgunAmmo(4 + random.nextInt(6)));

        if (random.nextDouble() < 0.35) {
            inv.setItem(random.nextInt(27), new ItemStack(Material.NETHERITE_SCRAP, 1 + random.nextInt(2)));
        }

        if (random.nextDouble() < 0.30 && lootLimits.tryClaimRareLoot("shotgun")) {
            inv.setItem(13, RiftItems.createShotgun());
            inv.setItem(14, RiftItems.createShotgunAmmo(8));
        } else if (random.nextDouble() < 0.25 && lootLimits.tryClaimRareLoot("fpv_drone")) {
            inv.setItem(13, RiftItems.createFpvDrone());
        }

        return inv;
    }

    public void spawnRiftBoss(Location loc) {
        if (loc.getWorld() == null) return;
        World w = loc.getWorld();

        WitherSkeleton boss = (WitherSkeleton) w.spawnEntity(loc, EntityType.WITHER_SKELETON);
        boss.customName(plugin.mm().deserialize("<gradient:#ff0844:#ffb199><bold>ХРАНИТЕЛЬ РАЗЛОМА</bold></gradient>"));
        boss.setCustomNameVisible(true);
        boss.addScoreboardTag("mirtime_rift_obj");
        boss.setMetadata("rift_boss", new FixedMetadataValue(plugin, true));

        if (boss.getAttribute(Attribute.MAX_HEALTH) != null) {
            boss.getAttribute(Attribute.MAX_HEALTH).setBaseValue(400.0);
            boss.setHealth(400.0);
        }
        if (boss.getAttribute(Attribute.ATTACK_DAMAGE) != null) {
            boss.getAttribute(Attribute.ATTACK_DAMAGE).setBaseValue(16.0);
        }

        ItemStack sword = new ItemStack(Material.NETHERITE_SWORD);
        sword.addUnsafeEnchantment(Enchantment.SHARPNESS, 5);
        boss.getEquipment().setItemInMainHand(sword);
        boss.getEquipment().setHelmet(new ItemStack(Material.NETHERITE_HELMET));
        boss.getEquipment().setChestplate(new ItemStack(Material.NETHERITE_CHESTPLATE));
        boss.getEquipment().setItemInMainHandDropChance(0f);

        this.activeBossId = boss.getUniqueId();

        for (int i = 0; i < 3; i++) {
            Zombie guard = (Zombie) w.spawnEntity(loc.clone().add(random.nextInt(5) - 2, 0, random.nextInt(5) - 2), EntityType.ZOMBIE);
            guard.customName(plugin.mm().deserialize("<red>Охранник Сектора</red>"));
            guard.setCustomNameVisible(true);
            guard.addScoreboardTag("mirtime_rift_obj");
            guard.getEquipment().setChestplate(new ItemStack(Material.DIAMOND_CHESTPLATE));
            guard.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_AXE));
        }

        if (bossBar != null) {
            for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(bossBar);
        }
        bossBar = BossBar.bossBar(
                plugin.mm().deserialize("<red><bold>ХРАНИТЕЛЬ РАЗЛОМА</bold></red>"),
                1.0f,
                BossBar.Color.RED,
                BossBar.Overlay.NOTCHED_10
        );

        if (bossTask != null) bossTask.cancel();
        bossTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            Entity ent = activeBossId != null ? Bukkit.getEntity(activeBossId) : null;
            if (!(ent instanceof WitherSkeleton b) || b.isDead()) {
                for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(bossBar);
                bossTask.cancel();
                return;
            }

            double max = b.getAttribute(Attribute.MAX_HEALTH) != null ? b.getAttribute(Attribute.MAX_HEALTH).getValue() : 400.0;
            bossBar.progress((float) Math.max(0.0, Math.min(1.0, b.getHealth() / max)));

            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getWorld().equals(b.getWorld()) && p.getLocation().distanceSquared(b.getLocation()) <= 2500) {
                    p.showBossBar(bossBar);
                } else {
                    p.hideBossBar(bossBar);
                }
            }

            b.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, b.getLocation().add(0, 1.2, 0), 4, 0.4, 0.6, 0.4, 0.02);
        }, 10L, 10L);
    }

    public void cleanupEntities(World riftWorld) {
        if (bossTask != null) {
            bossTask.cancel();
            bossTask = null;
        }
        if (bossBar != null) {
            for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(bossBar);
        }
        if (riftWorld != null) {
            for (Entity ent : riftWorld.getEntities()) {
                if (ent.getScoreboardTags().contains("mirtime_rift_obj")) {
                    ent.remove();
                }
            }
        }
    }
}
