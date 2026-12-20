package id.dinocraft;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class DinoCraft extends JavaPlugin {

    private DinoManager manager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        manager = new DinoManager(this);
        manager.load();

        getServer().getPluginManager().registerEvents(new DinoListener(manager), this);

        DinoCommand cmd = new DinoCommand(this, manager);
        PluginCommand pc = getCommand("dino");
        if (pc != null) {
            pc.setExecutor(cmd);
            pc.setTabCompleter(cmd);
        }

        manager.startSpawner();
        getLogger().info("Loaded " + manager.getTypes().size() + " dinosaur types.");
        if (Attrs.SCALE == null) {
            getLogger().info("Server has no SCALE attribute (needs 1.20.5+): dino 'scale' values are ignored.");
        }
    }

    @Override
    public void onDisable() {
        if (manager != null) {
            manager.stopSpawner();
        }
    }

    public void reload() {
        reloadConfig();
        manager.load();
        manager.startSpawner();
    }
}
