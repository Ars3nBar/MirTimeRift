package ru.mirtime.rift.listeners;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import ru.mirtime.rift.MirTimeRift;
import ru.mirtime.rift.items.RiftItems;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class WeaponAndDroneListener implements Listener {

    private final MirTimeRift plugin;
    private final Random random = new Random();
    private final Map<UUID, Long> shotgunCooldown = new HashMap<>();
    private final Map<UUID, ActiveDrone> activeDrones = new HashMap<>();

    private static class ActiveDrone {
        final BlockDisplay display;
        int ticksLeft = 240;

        ActiveDrone(BlockDisplay display) {
            this.display = display;
        }
    }

    public WeaponAndDroneListener(MirTimeRift plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();
        String type = RiftItems.getItemType(item);
        if (type == null) return;

        event.setCancelled(true);

        if (type.equals("shotgun")) {
            handleShotgun(player);
        } else if (type.equals("fpv_drone")) {
            handleDrone(player, item);
        }
    }

    private void handleShotgun(Player player) {
        long now = System.currentTimeMillis();
        if (shotgunCooldown.getOrDefault(player.getUniqueId(), 0L) > now) return;

        if (!consumeAmmo(player)) {
            player.playSound(player.getLocation(), Sound.BLOCK_DISPENSER_FAIL, 1.0f, 1.5f);
            player.sendActionBar(plugin.mm().deserialize("<red>✖ Нет патронов 12-го калибра!</red>"));
            return;
        }

        shotgunCooldown.put(player.getUniqueId(), now + 1300L);

        Location eye = player.getEyeLocation();
        Vector baseDir = eye.getDirection().normalize();

        for (int i = 0; i < 8; i++) {
            Vector spread = baseDir.clone().add(new Vector(
                    (random.nextDouble() - 0.5) * 0.24,
                    (random.nextDouble() - 0.5) * 0.24,
                    (random.nextDouble() - 0.5) * 0.24
            )).normalize().multiply(2.8);

            Snowball pellet = player.launchProjectile(Snowball.class, spread);
            pellet.setMetadata("rift_pellet", new FixedMetadataValue(plugin, true));
        }

        player.setVelocity(player.getVelocity().add(baseDir.clone().multiply(-0.28).setY(0.08)));
        player.getWorld().playSound(eye, Sound.ENTITY_GENERIC_EXPLODE, 0.7f, 1.6f);
        player.getWorld().spawnParticle(Particle.CLOUD, eye.clone().add(baseDir), 6, 0.15, 0.15, 0.15, 0.05);
    }

    private boolean consumeAmmo(Player player) {
        for (ItemStack slot : player.getInventory().getContents()) {
            if ("ammo_12".equals(RiftItems.getItemType(slot))) {
                slot.setAmount(slot.getAmount() - 1);
                return true;
            }
        }
        return false;
    }

    @EventHandler
    public void onPelletHit(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Snowball pellet && pellet.hasMetadata("rift_pellet")) {
            event.setDamage(4.5);
            if (event.getEntity() instanceof LivingEntity living) {
                living.setNoDamageTicks(0);
            }
        }
    }

    private void handleDrone(Player player, ItemStack item) {
        if (activeDrones.containsKey(player.getUniqueId())) {
            ActiveDrone existing = activeDrones.remove(player.getUniqueId());
            detonateDrone(player, existing.display);
            return;
        }

        item.setAmount(item.getAmount() - 1);

        Location spawnLoc = player.getEyeLocation().add(player.getLocation().getDirection().multiply(1.5));
        BlockDisplay droneDisplay = player.getWorld().spawn(spawnLoc, BlockDisplay.class, bd -> {
            bd.setBlock(Material.OBSERVER.createBlockData());
            bd.setGlowing(true);
            bd.setGlowColorOverride(Color.RED);
            bd.setTeleportDuration(1);
            bd.setTransformation(new Transformation(
                    new Vector3f(-0.22f, -0.12f, -0.22f),
                    new AxisAngle4f(),
                    new Vector3f(0.44f, 0.24f, 0.44f),
                    new AxisAngle4f()
            ));
        });

        ActiveDrone drone = new ActiveDrone(droneDisplay);
        activeDrones.put(player.getUniqueId(), drone);
        player.playSound(spawnLoc, Sound.ENTITY_BEE_LOOP_AGGRESSIVE, 1.0f, 1.4f);

        new BukkitRunnable() {
            @Override
            public void run() {
                if (!activeDrones.containsKey(player.getUniqueId()) || !player.isOnline() || droneDisplay.isDead()) {
                    activeDrones.remove(player.getUniqueId());
                    if (!droneDisplay.isDead()) droneDisplay.remove();
                    cancel();
                    return;
                }

                drone.ticksLeft--;
                Vector dir = player.getEyeLocation().getDirection().normalize();
                Location nextLoc = droneDisplay.getLocation().add(dir.clone().multiply(0.95));
                nextLoc.setYaw(player.getLocation().getYaw());
                nextLoc.setPitch(player.getLocation().getPitch());

                droneDisplay.teleport(nextLoc);
                nextLoc.getWorld().spawnParticle(Particle.SMOKE, nextLoc, 2, 0.05, 0.05, 0.05, 0.01);

                if (drone.ticksLeft % 10 == 0) {
                    player.sendActionBar(plugin.mm().deserialize(
                            "<aqua>FPV-ДРОН АКТИВЕН</aqua> <dark_gray>|</dark_gray> <gray>Заряд: <white>" + (drone.ticksLeft / 20) + "с</white> <dark_gray>|</dark_gray> <red>[ПКМ] Подрыв</red>"
                    ));
                }

                boolean hitBlock = !nextLoc.getBlock().isPassable();
                boolean hitEntity = false;
                for (Entity near : nextLoc.getWorld().getNearbyEntities(nextLoc, 1.1, 1.1, 1.1)) {
                    if (near instanceof LivingEntity && !near.equals(player)) {
                        hitEntity = true;
                        break;
                    }
                }

                if (hitBlock || hitEntity || drone.ticksLeft <= 0) {
                    activeDrones.remove(player.getUniqueId());
                    detonateDrone(player, droneDisplay);
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private void detonateDrone(Player owner, BlockDisplay droneDisplay) {
        if (droneDisplay == null || droneDisplay.isDead()) return;
        Location loc = droneDisplay.getLocation();
        droneDisplay.remove();
        loc.getWorld().createExplosion(loc, 3.2f, false, false, owner);
    }
}
