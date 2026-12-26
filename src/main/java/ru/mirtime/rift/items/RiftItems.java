package ru.mirtime.rift.items;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import ru.mirtime.rift.MirTimeRift;

import java.util.List;

public class RiftItems {

    public static final NamespacedKey ITEM_TYPE_KEY = new NamespacedKey(MirTimeRift.getInstance(), "rift_item_type");

    public static ItemStack createShotgun() {
        ItemStack item = new ItemStack(Material.CROSSBOW);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(MirTimeRift.getInstance().mm().deserialize("<gradient:#ff512f:#dd2476><bold>Дробовик «Каратель-12»</bold></gradient>"));
            meta.lore(List.of(
                    MirTimeRift.getInstance().mm().deserialize("<gray>Уникальное оружие из Пространственного Разлома."),
                    MirTimeRift.getInstance().mm().deserialize("<yellow>ПКМ <dark_gray>- <white>Выстрел дробью (8 пуль)"),
                    MirTimeRift.getInstance().mm().deserialize("<dark_gray>Требует: <white>Патроны 12-го калибра")
            ));
            meta.setCustomModelData(5001);
            meta.getPersistentDataContainer().set(ITEM_TYPE_KEY, PersistentDataType.STRING, "shotgun");
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack createShotgunAmmo(int amount) {
        ItemStack item = new ItemStack(Material.IRON_NUGGET, amount);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(MirTimeRift.getInstance().mm().deserialize("<gold>Патроны 12-го калибра</gold>"));
            meta.lore(List.of(
                    MirTimeRift.getInstance().mm().deserialize("<gray>Боеприпасы для дробовика из Разлома.")
            ));
            meta.setCustomModelData(5003);
            meta.getPersistentDataContainer().set(ITEM_TYPE_KEY, PersistentDataType.STRING, "ammo_12");
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack createFpvDrone() {
        ItemStack item = new ItemStack(Material.RECOVERY_COMPASS);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(MirTimeRift.getInstance().mm().deserialize("<gradient:#00f2fe:#4facfe><bold>Пульт FPV-Дрона «Шершень»</bold></gradient>"));
            meta.lore(List.of(
                    MirTimeRift.getInstance().mm().deserialize("<gray>Управляемый дрон-камикадзе из Разлома."),
                    MirTimeRift.getInstance().mm().deserialize("<yellow>ПКМ <dark_gray>- <white>Запустить дрон (управление взглядом)"),
                    MirTimeRift.getInstance().mm().deserialize("<yellow>Повторный ПКМ <dark_gray>- <red>Детонация заряда")
            ));
            meta.setCustomModelData(5002);
            meta.getPersistentDataContainer().set(ITEM_TYPE_KEY, PersistentDataType.STRING, "fpv_drone");
            item.setItemMeta(meta);
        }
        return item;
    }

    public static String getItemType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(ITEM_TYPE_KEY, PersistentDataType.STRING);
    }
}
