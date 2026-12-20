package id.dinocraft;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;

/**
 * Version-proof attribute lookup. Attribute constants were renamed in 1.21.3
 * (GENERIC_MAX_HEALTH -> MAX_HEALTH), so we resolve them by name via reflection.
 */
public final class Attrs {

    public static final Attribute MAX_HEALTH = find("GENERIC_MAX_HEALTH", "MAX_HEALTH");
    public static final Attribute ATTACK_DAMAGE = find("GENERIC_ATTACK_DAMAGE", "ATTACK_DAMAGE");
    public static final Attribute MOVEMENT_SPEED = find("GENERIC_MOVEMENT_SPEED", "MOVEMENT_SPEED");
    public static final Attribute KNOCKBACK_RESISTANCE = find("GENERIC_KNOCKBACK_RESISTANCE", "KNOCKBACK_RESISTANCE");
    public static final Attribute FOLLOW_RANGE = find("GENERIC_FOLLOW_RANGE", "FOLLOW_RANGE");
    /** Only exists on 1.20.5+, null on older servers. */
    public static final Attribute SCALE = find("GENERIC_SCALE", "SCALE");

    private Attrs() {
    }

    private static Attribute find(String... names) {
        for (String n : names) {
            try {
                Object o = Attribute.class.getField(n).get(null);
                if (o instanceof Attribute) {
                    return (Attribute) o;
                }
            } catch (Throwable ignored) {
                // try next name
            }
        }
        return null;
    }

    /** Sets base value if the entity has this attribute. Returns true on success. */
    public static boolean set(LivingEntity e, Attribute a, double value) {
        if (a == null) {
            return false;
        }
        try {
            AttributeInstance inst = e.getAttribute(a);
            if (inst == null) {
                return false;
            }
            inst.setBaseValue(value);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static double value(LivingEntity e, Attribute a, double fallback) {
        if (a == null) {
            return fallback;
        }
        try {
            AttributeInstance inst = e.getAttribute(a);
            return inst == null ? fallback : inst.getValue();
        } catch (Throwable t) {
            return fallback;
        }
    }
}
