package ru.mirtime.rift.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.mirtime.rift.MirTimeRift;
import ru.mirtime.rift.items.RiftItems;
import ru.mirtime.rift.managers.RiftManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class RiftCommand implements CommandExecutor, TabCompleter {

    private final MirTimeRift plugin;
    private final RiftManager riftManager;

    public RiftCommand(MirTimeRift plugin, RiftManager riftManager) {
        this.plugin = plugin;
        this.riftManager = riftManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        String prefix = plugin.getConfig().getString("messages.prefix", "");

        if (!sender.hasPermission("mirtime.rift.admin")) {
            sender.sendMessage(plugin.mm().deserialize(prefix + "<red>Недостаточно прав!</red>"));
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender, prefix);
            return true;
        }

        String sub = args[0].toLowerCase();

        switch (sub) {
            case "pos1" -> {
                if (!(sender instanceof Player p)) return true;
                riftManager.setPos1(p.getLocation());
                sender.sendMessage(plugin.mm().deserialize(prefix + "<green>Первая точка рамки портала установлена!</green>"));
            }
            case "pos2" -> {
                if (!(sender instanceof Player p)) return true;
                riftManager.setPos2(p.getLocation());
                sender.sendMessage(plugin.mm().deserialize(prefix + "<green>Вторая точка рамки портала установлена!</green>"));
            }
            case "setportal" -> {
                if (riftManager.getPos1() == null || riftManager.getPos2() == null) {
                    sender.sendMessage(plugin.mm().deserialize(prefix + "<red>Сначала выдели два угла рамки: /rift pos1 и /rift pos2</red>"));
                    return true;
                }
                riftManager.recalculatePortalBounds();
                riftManager.saveData();
                if (riftManager.getPortalCenter() != null) {
                    plugin.getVisualManager().spawnPortalVisuals(
                            riftManager.getPortalCenter(),
                            riftManager.getPortalRadius(),
                            riftManager.isOpen()
                    );
                }
                sender.sendMessage(plugin.mm().deserialize(prefix + "<green>✔ Кастомный 3D-портал создан и сохранён!</green>"));
            }
            case "addspawn" -> {
                if (!(sender instanceof Player p)) return true;
                riftManager.addRiftSpawn(p.getLocation());
                sender.sendMessage(plugin.mm().deserialize(prefix + "<green>✔ Точка случайного спавна внутри разлома добавлена!</green>"));
            }
            case "addexit" -> {
                if (!(sender instanceof Player p)) return true;
                riftManager.addExitZone(p.getLocation());
                sender.sendMessage(plugin.mm().deserialize(prefix + "<green>✔ Точка эвакуации из разлома добавлена!</green>"));
            }
            case "addcrate" -> {
                if (!(sender instanceof Player p)) return true;
                plugin.getCrateAndBossManager().addCrate(p.getLocation());
                sender.sendMessage(plugin.mm().deserialize(prefix + "<gold>✔ 3D-Контейнер Разлома установлен!</gold>"));
            }
            case "setboss" -> {
                if (!(sender instanceof Player p)) return true;
                plugin.getCrateAndBossManager().setBossSpawn(p.getLocation());
                sender.sendMessage(plugin.mm().deserialize(prefix + "<red>✔ Точка спавна Хранителя Разлома установлена!</red>"));
            }
            case "give" -> {
                if (!(sender instanceof Player p)) return true;
                if (args.length < 2) {
                    sender.sendMessage(plugin.mm().deserialize(prefix + "<yellow>Использование: /rift give <shotgun|ammo|drone></yellow>"));
                    return true;
                }
                switch (args[1].toLowerCase()) {
                    case "shotgun" -> p.getInventory().addItem(RiftItems.createShotgun());
                    case "ammo" -> p.getInventory().addItem(RiftItems.createShotgunAmmo(16));
                    case "drone" -> p.getInventory().addItem(RiftItems.createFpvDrone());
                }
                sender.sendMessage(plugin.mm().deserialize(prefix + "<green>✔ Предмет выдан!</green>"));
            }
            case "open" -> {
                riftManager.openRift();
                sender.sendMessage(plugin.mm().deserialize(prefix + "<green>✔ Разлом принудительно открыт!</green>"));
            }
            case "close" -> {
                riftManager.closeRift();
                sender.sendMessage(plugin.mm().deserialize(prefix + "<yellow>✔ Разлом принудительно закрыт!</yellow>"));
            }
            case "reload" -> {
                plugin.reloadConfig();
                plugin.getLootLimitManager().reloadLimits();
                sender.sendMessage(plugin.mm().deserialize(prefix + "<green>✔ Конфигурация перезагружена!</green>"));
            }
            default -> sendHelp(sender, prefix);
        }

        return true;
    }

    private void sendHelp(CommandSender sender, String prefix) {
        sender.sendMessage(plugin.mm().deserialize(prefix + "<white>Команды управления разломом:</white>"));
        sender.sendMessage(plugin.mm().deserialize("<gray>/rift pos1 | pos2 | setportal <dark_gray>- <white>Настройка 3D-портала на спавне"));
        sender.sendMessage(plugin.mm().deserialize("<gray>/rift addspawn | addexit <dark_gray>- <white>Точки входа и выхода в измерении"));
        sender.sendMessage(plugin.mm().deserialize("<gray>/rift addcrate | setboss <dark_gray>- <white>Поставить 3D-ящик с лутом и точку Босса"));
        sender.sendMessage(plugin.mm().deserialize("<gray>/rift give <shotgun|ammo|drone> <dark_gray>- <white>Выдать модовые предметы для теста"));
        sender.sendMessage(plugin.mm().deserialize("<gray>/rift open | close <dark_gray>- <white>Запустить или закрыть рейд вручную"));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> subs = Arrays.asList("pos1", "pos2", "setportal", "addspawn", "addexit", "addcrate", "setboss", "give", "open", "close", "reload");
            List<String> result = new ArrayList<>();
            for (String s : subs) {
                if (s.startsWith(args[0].toLowerCase())) result.add(s);
            }
            return result;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            return Arrays.asList("shotgun", "ammo", "drone");
        }
        return List.of();
    }
}
