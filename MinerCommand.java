package com.silverite.miner.commands;

import com.silverite.miner.SilveriteMiner;
import com.silverite.miner.entity.MinerObject;
import com.silverite.miner.entity.ObjectType;
import com.silverite.miner.pickaxe.PickaxeGUI;
import com.silverite.miner.washing.WashingZoneManager;
import org.bukkit.FluidCollisionMode;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class MinerCommand implements TabExecutor {
    private static final List<String> SUBCOMMANDS = List.of("spawn", "pickaxe", "wand", "remove", "reload");

    private final SilveriteMiner plugin;

    public MinerCommand(SilveriteMiner plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (!SUBCOMMANDS.contains(sub)) {
            help(sender);
            return true;
        }
        if (!allowed(sender, sub)) {
            plugin.configs().send(sender, "command.no-permission");
            return true;
        }
        if (sub.equals("reload")) {
            plugin.reloadAll();
            plugin.configs().send(sender, "command.reloaded");
            return true;
        }
        if (!(sender instanceof Player player)) {
            plugin.configs().send(sender, "command.players-only");
            return true;
        }
        switch (sub) {
            case "spawn" -> {
                ObjectType type = args.length > 1 ? ObjectType.fromArgument(args[1]) : null;
                if (type == null) plugin.configs().send(player, "command.spawn-usage");
                else plugin.entities().spawn(type, player);
            }
            case "pickaxe" -> new PickaxeGUI(plugin).open(player);
            case "wand" -> {
                plugin.rewards().give(player, List.of(plugin.wand().createItem()));
                plugin.configs().send(player, "wand.given");
            }
            case "remove" -> remove(player);
            default -> help(player);
        }
        return true;
    }

    private void remove(Player player) {
        MinerObject object = plugin.entities().target(player);
        if (object != null) {
            plugin.minigames().cancelObject(object.id);
            plugin.entities().remove(object);
            plugin.configs().send(player, "command.removed", "type", object.type.argument());
            return;
        }
        Block water = player.getTargetBlockExact(6, FluidCollisionMode.ALWAYS);
        WashingZoneManager.Zone zone = water == null ? null : plugin.zones().at(water);
        if (zone != null) plugin.zones().remove(player, zone);
        else plugin.configs().send(player, "command.nothing");
    }

    private void help(CommandSender sender) {
        plugin.configs().send(sender, "help.header");
        for (String sub : SUBCOMMANDS) {
            if (allowed(sender, sub)) plugin.configs().send(sender, "help." + sub);
        }
    }

    private boolean allowed(CommandSender sender, String sub) {
        return sender.hasPermission("silveriteminer.admin") || sender.hasPermission("silveriteminer." + sub);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String typed = args[0].toLowerCase(Locale.ROOT);
            return SUBCOMMANDS.stream().filter(s -> s.startsWith(typed) && allowed(sender, s)).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("spawn") && allowed(sender, "spawn")) {
            String typed = args[1].toLowerCase(Locale.ROOT);
            return Arrays.stream(ObjectType.values()).map(ObjectType::argument)
                    .filter(s -> s.startsWith(typed)).toList();
        }
        return List.of();
    }
}
