package id.dinocraft;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;

/** One dinosaur definition loaded from config.yml. */
public final class DinoType {

    public enum Behavior { HOSTILE, NEUTRAL, PASSIVE }

    public static final class Drop {
        public final Material material;
        public final int min;
        public final int max;

        Drop(Material material, int min, int max) {
            this.material = material;
            this.min = min;
            this.max = max;
        }
    }

    public final String id;
    public final String name;
    public final EntityType base;
    public final Behavior behavior;
    public final double health;
    public final double damage;
    public final double speed;
    public final double knockbackResistance;
    public final double followRange;
    public final double scale;
    public final int weight;
    public final int xp;
    public final boolean roar;
    public final double eggChance;
    public final List<String> biomes;
    public final List<Drop> drops;
    public final List<String> spawnCommands;

    private DinoType(String id, ConfigurationSection s, EntityType base, Behavior behavior, List<Drop> drops) {
        this.id = id;
        this.name = s.getString("name", id);
        this.base = base;
        this.behavior = behavior;
        this.health = Math.max(1.0, s.getDouble("health", 20));
        this.damage = s.getDouble("damage", 2);
        this.speed = s.getDouble("speed", 0.25);
        this.knockbackResistance = s.getDouble("knockback-resistance", 0);
        this.followRange = s.getDouble("follow-range", 32);
        this.scale = s.getDouble("scale", 1.0);
        this.weight = Math.max(0, s.getInt("spawn-weight", 10));
        this.xp = Math.max(0, s.getInt("xp", 20));
        this.roar = s.getBoolean("roar", false);
        this.eggChance = s.getDouble("egg-chance", 0);
        List<String> b = new ArrayList<>();
        for (String x : s.getStringList("biomes")) {
            b.add(x.toLowerCase(Locale.ROOT));
        }
        this.biomes = Collections.unmodifiableList(b);
        this.drops = Collections.unmodifiableList(drops);
        this.spawnCommands = Collections.unmodifiableList(s.getStringList("on-spawn-commands"));
    }

    public static DinoType fromConfig(String id, ConfigurationSection s, Logger log) {
        // base entity: first valid one in the list wins
        List<String> bases;
        if (s.isList("base")) {
            bases = s.getStringList("base");
        } else {
            bases = Collections.singletonList(s.getString("base", "ZOMBIE"));
        }
        EntityType base = null;
        for (String raw : bases) {
            try {
                EntityType t = EntityType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
                if (t.isAlive() && t.isSpawnable()) {
                    base = t;
                    break;
                }
            } catch (IllegalArgumentException ignored) {
                // not on this server version, try next
            }
        }
        if (base == null) {
            log.warning("Dino '" + id + "' skipped: none of the base mobs " + bases + " exist on this server version.");
            return null;
        }

        Behavior behavior = Behavior.HOSTILE;
        try {
            behavior = Behavior.valueOf(s.getString("behavior", "HOSTILE").trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            log.warning("Dino '" + id + "': unknown behavior, using HOSTILE.");
        }

        List<Drop> drops = new ArrayList<>();
        for (String line : s.getStringList("drops")) {
            Drop d = parseDrop(line);
            if (d == null) {
                log.warning("Dino '" + id + "': bad drop entry '" + line + "' (use MATERIAL:min-max).");
            } else {
                drops.add(d);
            }
        }
        return new DinoType(id, s, base, behavior, drops);
    }

    private static Drop parseDrop(String line) {
        try {
            String[] parts = line.trim().split(":");
            Material m = Material.matchMaterial(parts[0].trim());
            if (m == null) {
                return null;
            }
            int min = 1;
            int max = 1;
            if (parts.length > 1) {
                String amt = parts[1].trim();
                if (amt.contains("-")) {
                    String[] r = amt.split("-");
                    min = Integer.parseInt(r[0].trim());
                    max = Integer.parseInt(r[1].trim());
                } else {
                    min = Integer.parseInt(amt);
                    max = min;
                }
            }
            if (max < min) {
                max = min;
            }
            return new Drop(m, Math.max(0, min), Math.max(0, max));
        } catch (Exception e) {
            return null;
        }
    }
}
