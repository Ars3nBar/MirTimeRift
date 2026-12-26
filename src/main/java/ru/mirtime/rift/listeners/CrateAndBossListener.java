package ru.mirtime.rift.listeners;

import org.bukkit.Sound;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import ru.mirtime.rift.MirTimeRift;
import ru.mirtime.rift.items.RiftItems;
import ru.mirtime.rift.managers.CrateAndBossManager;

public class CrateAndBossListener implements Listener {

    private final MirTimeRift plugin;
    private final CrateAndBossManager manager;

    public CrateAndBossListener(MirTimeRift plugin, CrateAndBossManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @EventHandler
    public void onCrateClick(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getRightClicked() instanceof Interaction inter && inter.hasMetadata("rift_crate")) {
            event.setCancelled(true);
            manager.openCrateForPlayer(event.getPlayer(), inter);
        }
    }

    @EventHandler
    public void onBossDeath(EntityDeathEvent event) {
        if (!event.getEntity().hasMetadata("rift_boss")) return;

        event.getDrops().clear();
        if (plugin.getLootLimitManager().tryClaimRareLoot("shotgun")) {
            event.getDrops().add(RiftItems.createShotgun());
            event.getDrops().add(RiftItems.createShotgunAmmo(12));
        } else if (plugin.getLootLimitManager().tryClaimRareLoot("fpv_drone")) {
            event.getDrops().add(RiftItems.createFpvDrone());
        } else {
            event.getDrops().add(RiftItems.createShotgunAmmo(16));
        }

        Player killer = event.getEntity().getKiller();
        if (killer != null) {
            killer.playSound(killer.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 0.9f);
            killer.sendMessage(plugin.mm().deserialize(
                    plugin.getConfig().getString("messages.prefix", "") +
                    "<gold>Вы уничтожили Хранителя Разлома и забрали его трофеи!</gold>"
            ));
        }
    }
}
