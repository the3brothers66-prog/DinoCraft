package id.dinocraft;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.concurrent.ThreadLocalRandom;

public final class DinoListener implements Listener {

    private final DinoManager mgr;

    public DinoListener(DinoManager mgr) {
        this.mgr = mgr;
    }

    // ---------------------------------------------------------- health bar in name

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAnyDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof LivingEntity && mgr.getType(e.getEntity()) != null) {
            mgr.scheduleNameUpdate((LivingEntity) e.getEntity());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRegain(EntityRegainHealthEvent e) {
        if (e.getEntity() instanceof LivingEntity && mgr.getType(e.getEntity()) != null) {
            mgr.scheduleNameUpdate((LivingEntity) e.getEntity());
        }
    }

    // ---------------------------------------------------------- combat

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        Entity victim = e.getEntity();
        Entity attacker = e.getDamager();
        if (attacker instanceof Projectile) {
            Object shooter = ((Projectile) attacker).getShooter();
            if (shooter instanceof Entity) {
                attacker = (Entity) shooter;
            }
        }

        DinoType vt = mgr.getType(victim);
        if (vt != null && vt.behavior == DinoType.Behavior.NEUTRAL
                && attacker instanceof Player && victim instanceof LivingEntity) {
            mgr.provoke((LivingEntity) victim, (Player) attacker);
        }

        DinoType at = mgr.getType(attacker);
        if (at != null && ThreadLocalRandom.current().nextDouble() < 0.3) {
            mgr.tryRoar(attacker, at);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTarget(EntityTargetEvent e) {
        DinoType t = mgr.getType(e.getEntity());
        Entity target = e.getTarget();
        if (t == null || target == null) {
            return;
        }
        // dinos never fight each other
        if (mgr.getType(target) != null) {
            e.setCancelled(true);
            return;
        }
        if (target instanceof Player) {
            if (t.behavior == DinoType.Behavior.PASSIVE
                    || (t.behavior == DinoType.Behavior.NEUTRAL && !mgr.isProvokedBy(e.getEntity(), target))) {
                e.setCancelled(true);
                return;
            }
            mgr.tryRoar(e.getEntity(), t);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent e) {
        // e.g. Husk -> Zombie underwater would strip the dino
        if (mgr.getType(e.getEntity()) != null) {
            e.setCancelled(true);
        }
    }

    // ---------------------------------------------------------- loot

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        DinoType t = mgr.getType(e.getEntity());
        if (t == null) {
            return;
        }
        mgr.forget(e.getEntity().getUniqueId());
        e.getDrops().clear();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (DinoType.Drop d : t.drops) {
            int n = d.min + (d.max > d.min ? r.nextInt(d.max - d.min + 1) : 0);
            if (n > 0) {
                e.getDrops().add(new ItemStack(d.material, n));
            }
        }
        if (t.eggChance > 0 && r.nextDouble() < t.eggChance) {
            e.getDrops().add(mgr.createEgg(t, 1));
        }
        e.setDroppedExp(t.xp);
    }

    // ---------------------------------------------------------- eggs

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        ItemStack item = e.getItem();
        DinoType t = mgr.getEggType(item);
        if (t == null) {
            return;
        }
        e.setCancelled(true); // never place the turtle egg block / throw a chicken egg
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) {
            return;
        }
        Player p = e.getPlayer();
        if (!p.hasPermission("dinocraft.egg.use")) {
            p.sendMessage("\u00a7cKamu tidak punya izin menetaskan telur dino.");
            return;
        }
        Block target = e.getClickedBlock().getRelative(e.getBlockFace());
        Location loc = target.getLocation().add(0.5, 0, 0.5);
        loc.setYaw(p.getLocation().getYaw() + 180f);
        if (mgr.spawn(loc, t, false) != null && p.getGameMode() != GameMode.CREATIVE) {
            item.setAmount(item.getAmount() - 1);
        }
    }
}
