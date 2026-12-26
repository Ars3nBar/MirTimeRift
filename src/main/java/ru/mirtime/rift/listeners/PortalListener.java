package ru.mirtime.rift.listeners;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import ru.mirtime.rift.MirTimeRift;
import ru.mirtime.rift.managers.RiftManager;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class PortalListener implements Listener {

    private final MirTimeRift plugin;
    private final RiftManager riftManager;
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    public PortalListener(MirTimeRift plugin, RiftManager riftManager) {
        this.plugin = plugin;
        this.riftManager = riftManager;
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockY() == event.getTo().getBlockY()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) {
            return;
        }

        Player player = event.getPlayer();
        long now = System.currentTimeMillis();
        if (cooldowns.getOrDefault(player.getUniqueId(), 0L) > now) {
            return;
        }

        if (riftManager.isInsidePortalBox(event.getTo())) {
            cooldowns.put(player.getUniqueId(), now + 1000L);

            if (!riftManager.isOpen()) {
                riftManager.pushPlayerBack(player);
                String msg = plugin.getConfig().getString("messages.portal-closed-actionbar", "")
                        .replace("%time%", riftManager.formatTime(riftManager.getSecondsRemaining()));
                player.sendActionBar(plugin.mm().deserialize(msg));
                return;
            }

            int lockThreshold = plugin.getConfig().getInt("settings.entry-close-before-seconds", 600);
            if (riftManager.getSecondsRemaining() <= lockThreshold) {
                riftManager.pushPlayerBack(player);
                String msg = plugin.getConfig().getString("messages.portal-entry-locked-actionbar", "");
                player.sendActionBar(plugin.mm().deserialize(msg));
                return;
            }

            riftManager.teleportIntoRift(player);
            return;
        }

        if (riftManager.getRiftWorld() != null && player.getWorld().equals(riftManager.getRiftWorld())) {
            if (riftManager.isInsideExitZone(event.getTo())) {
                cooldowns.put(player.getUniqueId(), now + 1500L);
                riftManager.extractPlayerToSpawn(player);
            }
        }
    }
}
