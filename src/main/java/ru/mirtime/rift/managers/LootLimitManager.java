package ru.mirtime.rift.managers;

import org.bukkit.configuration.ConfigurationSection;
import ru.mirtime.rift.MirTimeRift;

import java.util.HashMap;
import java.util.Map;

public class LootLimitManager {

    private final MirTimeRift plugin;
    private final Map<String, Integer> maxLimits = new HashMap<>();
    private final Map<String, Integer> spawnedCount = new HashMap<>();

    public LootLimitManager(MirTimeRift plugin) {
        this.plugin = plugin;
        reloadLimits();
    }

    public void reloadLimits() {
        maxLimits.clear();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("loot-limits");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                maxLimits.put(key.toLowerCase(), section.getInt(key, 1));
            }
        }
    }

    /**
     * Сбрасывает счётчики перед каждым новым открытием разлома.
     */
    public void resetRaidCounters() {
        spawnedCount.clear();
        reloadLimits();
    }

    /**
     * Пытается зарезервировать 1 единицу редкого лута (например, "shotgun" или "fpv_drone").
     * Вернёт true, если лимит на текущий рейд ещё не исчерпан (например, заспавнено < 5 дробовиков).
     */
    public boolean tryClaimRareLoot(String itemId) {
        String key = itemId.toLowerCase();
        int max = maxLimits.getOrDefault(key, 0);
        if (max <= 0) return false;

        int current = spawnedCount.getOrDefault(key, 0);
        if (current >= max) {
            return false;
        }

        spawnedCount.put(key, current + 1);
        return true;
    }

    public int getRemaining(String itemId) {
        String key = itemId.toLowerCase();
        int max = maxLimits.getOrDefault(key, 0);
        int current = spawnedCount.getOrDefault(key, 0);
        return Math.max(0, max - current);
    }

    public Map<String, Integer> getSpawnedSummary() {
        return new HashMap<>(spawnedCount);
    }
}
