package id.dinocraft;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class DinoCommand implements CommandExecutor, TabCompleter {

    private static final String PERM = "dinocraft.admin";
    private static final List<String> SUBS = Arrays.asList("list", "spawn", "egg", "clear", "reload");

    private final DinoCraft plugin;
    private final DinoManager mgr;

    public DinoCommand(DinoCraft plugin, DinoManager mgr) {
        this.plugin = plugin;
        this.mgr = mgr;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission(PERM)) {
            sender.sendMessage("\u00a7cKamu tidak punya izin.");
            return true;
        }
        if (args.length == 0) {
            help(sender, label);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list":
                sender.sendMessage("\u00a76Dino tersedia:");
                for (DinoType t : mgr.getTypes()) {
                    sender.sendMessage("\u00a78- \u00a7f" + t.id + " \u00a77(" + DinoManager.color(t.name)
                            + "\u00a77, " + t.behavior + ", base " + t.base + ")");
                }
                return true;

            case "reload":
                plugin.reload();
                sender.sendMessage("\u00a7aConfig di-reload. " + mgr.getTypes().size() + " dino dimuat.");
                return true;

            case "spawn": {
                if (!(sender instanceof Player)) {
                    sender.sendMessage("\u00a7cCommand ini hanya untuk player.");
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage("\u00a7eUsage: /" + label + " spawn <tipe> [jumlah]");
                    return true;
                }
                DinoType t = mgr.get(args[1]);
                if (t == null) {
                    sender.sendMessage("\u00a7cTipe dino tidak ada. Pakai /" + label + " list");
                    return true;
                }
                int amount = parseAmount(args, 2);
                Player p = (Player) sender;
                Location base = p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(4));
                ThreadLocalRandom r = ThreadLocalRandom.current();
                int ok = 0;
                for (int i = 0; i < amount; i++) {
                    Location loc = base.clone().add(r.nextDouble(-2, 2), 0, r.nextDouble(-2, 2));
                    if (mgr.spawn(loc, t, false) != null) {
                        ok++;
                    }
                }
                sender.sendMessage("\u00a7aMemunculkan " + ok + "x " + DinoManager.color(t.name));
                return true;
            }

            case "egg": {
                if (args.length < 2) {
                    sender.sendMessage("\u00a7eUsage: /" + label + " egg <tipe> [jumlah] [player]");
                    return true;
                }
                DinoType t = mgr.get(args[1]);
                if (t == null) {
                    sender.sendMessage("\u00a7cTipe dino tidak ada. Pakai /" + label + " list");
                    return true;
                }
                int amount = parseAmount(args, 2);
                Player target = null;
                if (args.length > 3) {
                    target = Bukkit.getPlayerExact(args[3]);
                } else if (sender instanceof Player) {
                    target = (Player) sender;
                }
                if (target == null) {
                    sender.sendMessage("\u00a7cPlayer tidak ditemukan.");
                    return true;
                }
                Map<Integer, ItemStack> left = target.getInventory().addItem(mgr.createEgg(t, amount));
                for (ItemStack is : left.values()) {
                    target.getWorld().dropItemNaturally(target.getLocation(), is);
                }
                sender.sendMessage("\u00a7aMemberi " + amount + "x telur " + DinoManager.color(t.name)
                        + " \u00a7akepada " + target.getName());
                return true;
            }

            case "clear": {
                List<World> worlds = new ArrayList<>();
                if (sender instanceof Player) {
                    worlds.add(((Player) sender).getWorld());
                } else {
                    worlds.addAll(Bukkit.getWorlds());
                }
                int count = 0;
                for (World w : worlds) {
                    for (LivingEntity le : w.getLivingEntities()) {
                        if (mgr.getType(le) != null) {
                            mgr.forget(le.getUniqueId());
                            le.remove();
                            count++;
                        }
                    }
                }
                sender.sendMessage("\u00a7aMenghapus " + count + " dino.");
                return true;
            }

            default:
                help(sender, label);
                return true;
        }
    }

    private static int parseAmount(String[] args, int idx) {
        if (args.length <= idx) {
            return 1;
        }
        try {
            return Math.max(1, Math.min(20, Integer.parseInt(args[idx])));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    private static void help(CommandSender s, String label) {
        s.sendMessage("\u00a76DinoCraft \u00a77- command:");
        s.sendMessage("\u00a7e/" + label + " list \u00a77- daftar dino");
        s.sendMessage("\u00a7e/" + label + " spawn <tipe> [jumlah] \u00a77- spawn dino");
        s.sendMessage("\u00a7e/" + label + " egg <tipe> [jumlah] [player] \u00a77- beri telur dino");
        s.sendMessage("\u00a7e/" + label + " clear \u00a77- hapus semua dino di world ini");
        s.sendMessage("\u00a7e/" + label + " reload \u00a77- reload config");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (!sender.hasPermission(PERM)) {
            return out;
        }
        if (args.length == 1) {
            add(out, SUBS, args[0]);
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("spawn") || args[0].equalsIgnoreCase("egg"))) {
            List<String> ids = new ArrayList<>();
            for (DinoType t : mgr.getTypes()) {
                ids.add(t.id);
            }
            add(out, ids, args[1]);
        } else if (args.length == 4 && args[0].equalsIgnoreCase("egg")) {
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                names.add(p.getName());
            }
            add(out, names, args[3]);
        }
        return out;
    }

    private static void add(List<String> out, List<String> options, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        for (String o : options) {
            if (o.toLowerCase(Locale.ROOT).startsWith(p)) {
                out.add(o);
            }
        }
    }
}
