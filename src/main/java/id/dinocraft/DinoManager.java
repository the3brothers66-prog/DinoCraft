package id.dinocraft;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class DinoManager {

    private static final long PROVOKE_MS = 30_000L;
    private static final long ROAR_COOLDOWN_MS = 6_000L;

    private final DinoCraft plugin;
    private final NamespacedKey keyType;
    private final NamespacedKey keyEgg;
    private final Map<String, DinoType> types = new LinkedHashMap<>();
    private final Map<UUID, UUID> provokedBy = new HashMap<>();
    private final Map<UUID, Long> provokedUntil = new HashMap<>();
    private final Map<UUID, Long> lastRoar = new HashMap<>();
    private BukkitTask spawnTask;

    public DinoManager(DinoCraft plugin) {
        this.plugin = plugin;
        this.keyType = new NamespacedKey(plugin, "dino_type");
        this.keyEgg = new NamespacedKey(plugin, "dino_egg");
    }

    // ------------------------------------------------------------ config

    public void load() {
        types.clear();
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("dinos");
        if (sec == null) {
            return;
        }
        for (String id : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            DinoType t = DinoType.fromConfig(id.toLowerCase(Locale.ROOT), s, plugin.getLogger());
            if (t != null) {
                types.put(t.id, t);
            }
        }
    }

    public Collection<DinoType> getTypes() {
        return Collections.unmodifiableCollection(types.values());
    }

    public DinoType get(String id) {
        return id == null ? null : types.get(id.toLowerCase(Locale.ROOT));
    }

    // ------------------------------------------------------------ identify

    public DinoType getType(Entity e) {
        if (e == null) {
            return null;
        }
        try {
            String id = e.getPersistentDataContainer().get(keyType, PersistentDataType.STRING);
            return id == null ? null : types.get(id);
        } catch (Throwable t) {
            return null;
        }
    }

    public DinoType getEggType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return null;
        }
        String id = meta.getPersistentDataContainer().get(keyEgg, PersistentDataType.STRING);
        return id == null ? null : types.get(id);
    }

    // ------------------------------------------------------------ spawning

    public LivingEntity spawn(Location loc, DinoType t, boolean natural) {
        World w = loc.getWorld();
        if (w == null) {
            return null;
        }
        Entity ent = w.spawnEntity(loc, t.base);
        if (!(ent instanceof LivingEntity)) {
            ent.remove();
            return null;
        }
        LivingEntity le = (LivingEntity) ent;
        ent.getPersistentDataContainer().set(keyType, PersistentDataType.STRING, t.id);

        if (le instanceof Ageable) {
            ((Ageable) le).setAdult();
        }
        if (le.getEquipment() != null) {
            le.getEquipment().clear();
        }

        Attrs.set(le, Attrs.MAX_HEALTH, t.health);
        double max = Attrs.value(le, Attrs.MAX_HEALTH, t.health);
        le.setHealth(Math.min(t.health, max));
        if (t.damage > 0) {
            Attrs.set(le, Attrs.ATTACK_DAMAGE, t.damage);
        }
        Attrs.set(le, Attrs.MOVEMENT_SPEED, t.speed);
        Attrs.set(le, Attrs.KNOCKBACK_RESISTANCE, t.knockbackResistance);
        Attrs.set(le, Attrs.FOLLOW_RANGE, t.followRange);
        if (t.scale != 1.0) {
            Attrs.set(le, Attrs.SCALE, t.scale);
        }

        le.setCustomNameVisible(true);
        le.setRemoveWhenFarAway(natural);
        updateName(le);

        for (String raw : t.spawnCommands) {
            String cmd = raw.replace("{uuid}", le.getUniqueId().toString())
                    .replace("{id}", t.id)
                    .replace("{world}", w.getName())
                    .replace("{x}", String.valueOf(loc.getBlockX()))
                    .replace("{y}", String.valueOf(loc.getBlockY()))
                    .replace("{z}", String.valueOf(loc.getBlockZ()));
            if (cmd.startsWith("/")) {
                cmd = cmd.substring(1);
            }
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
        }
        return le;
    }

    // ------------------------------------------------------------ name / health bar

    public static String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }

    public void updateName(LivingEntity le) {
        DinoType t = getType(le);
        if (t == null) {
            return;
        }
        double max = Attrs.value(le, Attrs.MAX_HEALTH, t.health);
        int hp = (int) Math.ceil(Math.max(0, le.getHealth()));
        le.setCustomName(color(t.name) + ChatColor.RED + " \u2764 " + hp + "/" + (int) max);
    }

    public void scheduleNameUpdate(final LivingEntity le) {
        Bukkit.getScheduler().runTask(plugin, new Runnable() {
            @Override
            public void run() {
                if (le.isValid()) {
                    updateName(le);
                }
            }
        });
    }

    // ------------------------------------------------------------ eggs

    public ItemStack createEgg(DinoType t, int amount) {
        Material m = Material.matchMaterial("TURTLE_EGG");
        if (m == null) {
            m = Material.EGG;
        }
        ItemStack is = new ItemStack(m, Math.max(1, amount));
        ItemMeta meta = is.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(color(t.name) + ChatColor.WHITE + " Egg");
            meta.setLore(Arrays.asList(ChatColor.GRAY + "Klik kanan di tanah untuk menetaskan"));
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(keyEgg, PersistentDataType.STRING, t.id);
            is.setItemMeta(meta);
        }
        return is;
    }

    // ------------------------------------------------------------ neutral aggro

    public void provoke(LivingEntity dino, Player attacker) {
        provokedBy.put(dino.getUniqueId(), attacker.getUniqueId());
        provokedUntil.put(dino.getUniqueId(), System.currentTimeMillis() + PROVOKE_MS);
        if (dino instanceof Mob) {
            ((Mob) dino).setTarget(attacker);
        }
    }

    public boolean isProvokedBy(Entity dino, Entity target) {
        UUID id = dino.getUniqueId();
        Long until = provokedUntil.get(id);
        if (until == null || until < System.currentTimeMillis()) {
            return false;
        }
        UUID who = provokedBy.get(id);
        return who != null && who.equals(target.getUniqueId());
    }

    public void forget(UUID id) {
        provokedBy.remove(id);
        provokedUntil.remove(id);
        lastRoar.remove(id);
    }

    public void tryRoar(Entity e, DinoType t) {
        if (!t.roar) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = lastRoar.get(e.getUniqueId());
        if (last != null && now - last < ROAR_COOLDOWN_MS) {
            return;
        }
        lastRoar.put(e.getUniqueId(), now);
        // string sound name = works on every version
        e.getWorld().playSound(e.getLocation(), "entity.ravager.roar", 2.0f, 0.5f);
    }

    // ------------------------------------------------------------ natural spawning

    public void startSpawner() {
        stopSpawner();
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("natural-spawning");
        if (c == null || !c.getBoolean("enabled", true)) {
            return;
        }
        long period = Math.max(5L, c.getLong("interval-seconds", 60L)) * 20L;
        spawnTask = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            @Override
            public void run() {
                naturalSpawnTick();
            }
        }, period, period);
    }

    public void stopSpawner() {
        if (spawnTask != null) {
            spawnTask.cancel();
            spawnTask = null;
        }
    }

    private void naturalSpawnTick() {
        ConfigurationSection c = plugin.getConfig().getConfigurationSection("natural-spawning");
        if (c == null || types.isEmpty()) {
            return;
        }
        if (lastRoar.size() > 500) {
            lastRoar.clear();
        }
        List<String> worlds = c.getStringList("worlds");
        double chance = c.getDouble("chance-per-player", 0.3);
        int maxNearby = c.getInt("max-nearby", 3);
        int rmin = Math.max(8, c.getInt("radius-min", 24));
        int rmax = Math.max(rmin + 1, c.getInt("radius-max", 56));
        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        for (Player p : Bukkit.getOnlinePlayers()) {
            World w = p.getWorld();
            if (!worlds.contains(w.getName())) {
                continue;
            }
            if (w.getEnvironment() != World.Environment.NORMAL) {
                continue;
            }
            if (p.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            if (rnd.nextDouble() > chance) {
                continue;
            }
            int nearby = 0;
            for (Entity e : p.getNearbyEntities(rmax, rmax, rmax)) {
                if (getType(e) != null) {
                    nearby++;
                }
            }
            if (nearby >= maxNearby) {
                continue;
            }
            Location loc = findSpawnLocation(p, rmin, rmax);
            if (loc == null) {
                continue;
            }
            DinoType t = pickFor(loc);
            if (t != null) {
                spawn(loc, t, true);
            }
        }
    }

    private Location findSpawnLocation(Player p, int rmin, int rmax) {
        World w = p.getWorld();
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        Location origin = p.getLocation();
        for (int i = 0; i < 8; i++) {
            double angle = rnd.nextDouble() * Math.PI * 2;
            double dist = rmin + rnd.nextDouble() * (rmax - rmin);
            int x = origin.getBlockX() + (int) Math.round(Math.cos(angle) * dist);
            int z = origin.getBlockZ() + (int) Math.round(Math.sin(angle) * dist);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }
            int y = w.getHighestBlockYAt(x, z);
            Block ground = w.getBlockAt(x, y, z);
            Material gm = ground.getType();
            if (!gm.isSolid() || ground.isLiquid() || gm.name().endsWith("_LEAVES")) {
                continue;
            }
            if (!w.getBlockAt(x, y + 1, z).isPassable() || !w.getBlockAt(x, y + 2, z).isPassable()
                    || !w.getBlockAt(x, y + 3, z).isPassable()) {
                continue;
            }
            return new Location(w, x + 0.5, y + 1, z + 0.5, rnd.nextFloat() * 360f, 0f);
        }
        return null;
    }

    private DinoType pickFor(Location loc) {
        String biome = biomeName(loc.getBlock());
        List<DinoType> candidates = new ArrayList<>();
        int total = 0;
        for (DinoType t : types.values()) {
            if (t.weight <= 0) {
                continue;
            }
            if (!t.biomes.isEmpty()) {
                boolean ok = false;
                for (String token : t.biomes) {
                    if (biome.contains(token)) {
                        ok = true;
                        break;
                    }
                }
                if (!ok) {
                    continue;
                }
            }
            candidates.add(t);
            total += t.weight;
        }
        if (candidates.isEmpty() || total <= 0) {
            return null;
        }
        int roll = ThreadLocalRandom.current().nextInt(total);
        for (DinoType t : candidates) {
            roll -= t.weight;
            if (roll < 0) {
                return t;
            }
        }
        return candidates.get(0);
    }

    /** Biome as lowercase text; works whether Biome is an enum (old) or registry object (new). */
    private static String biomeName(Block b) {
        Object biome = b.getBiome();
        if (biome instanceof Keyed) {
            try {
                return ((Keyed) biome).getKey().toString().toLowerCase(Locale.ROOT);
            } catch (Throwable ignored) {
                // fall through
            }
        }
        return String.valueOf(biome).toLowerCase(Locale.ROOT);
    }
}
