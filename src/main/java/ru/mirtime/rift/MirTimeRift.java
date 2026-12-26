package ru.mirtime.rift;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.plugin.java.JavaPlugin;
import ru.mirtime.rift.commands.RiftCommand;
import ru.mirtime.rift.listeners.CrateAndBossListener;
import ru.mirtime.rift.listeners.PortalListener;
import ru.mirtime.rift.listeners.WeaponAndDroneListener;
import ru.mirtime.rift.managers.CrateAndBossManager;
import ru.mirtime.rift.managers.LootLimitManager;
import ru.mirtime.rift.managers.PortalVisualManager;
import ru.mirtime.rift.managers.RiftManager;

public final class MirTimeRift extends JavaPlugin {

    private static MirTimeRift instance;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    private PortalVisualManager visualManager;
    private LootLimitManager lootLimitManager;
    private CrateAndBossManager crateAndBossManager;
    private RiftManager riftManager;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        this.visualManager = new PortalVisualManager(this);
        this.lootLimitManager = new LootLimitManager(this);
        this.crateAndBossManager = new CrateAndBossManager(this, lootLimitManager);
        this.riftManager = new RiftManager(this, visualManager, lootLimitManager);

        RiftCommand commandExecutor = new RiftCommand(this, riftManager);
        if (getCommand("rift") != null) {
            getCommand("rift").setExecutor(commandExecutor);
            getCommand("rift").setTabCompleter(commandExecutor);
        }

        getServer().getPluginManager().registerEvents(new PortalListener(this, riftManager), this);
        getServer().getPluginManager().registerEvents(new WeaponAndDroneListener(this), this);
        getServer().getPluginManager().registerEvents(new CrateAndBossListener(this, crateAndBossManager), this);

        riftManager.loadData();
        riftManager.startTask();

        getLogger().info("MirTimeRift v1.1 успешно запущен!");
    }

    @Override
    public void onDisable() {
        if (riftManager != null) riftManager.saveData();
        if (crateAndBossManager != null) {
            crateAndBossManager.saveStorage();
            crateAndBossManager.cleanupEntities(riftManager.getRiftWorld());
        }
        if (visualManager != null) visualManager.despawnPortalEntities();
    }

    public static MirTimeRift getInstance() { return instance; }
    public MiniMessage mm() { return miniMessage; }
    public PortalVisualManager getVisualManager() { return visualManager; }
    public LootLimitManager getLootLimitManager() { return lootLimitManager; }
    public CrateAndBossManager getCrateAndBossManager() { return crateAndBossManager; }
    public RiftManager getRiftManager() { return riftManager; }
}
