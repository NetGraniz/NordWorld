package com.netgraniz.nordworld;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

public final class NordWorldPlugin extends JavaPlugin {
    private final AtomicBoolean reloadInFlight = new AtomicBoolean();
    private FireworkFeature fireworks;
    private PhantomFeature phantoms;
    private volatile WorldSettings settings;

    @Override
    public void onEnable() {
        try {
            SettingsLoader.prepareFiles(this);
            settings = SettingsLoader.load(getDataFolder().toPath());
        } catch (IOException | InvalidConfigurationException | IllegalArgumentException exception) {
            getLogger()
                    .severe("NordWorld configuration could not be loaded: " + describe(exception));
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        fireworks = new FireworkFeature(settings.fireworks());
        phantoms = new PhantomFeature(this, settings.phantoms());
        getServer().getPluginManager().registerEvents(fireworks, this);
        getServer().getPluginManager().registerEvents(phantoms, this);
        phantoms.enable();
        Objects.requireNonNull(getCommand("nordworld"), "nordworld command").setExecutor(this);
        Objects.requireNonNull(getCommand("nordworld"), "nordworld command").setTabCompleter(this);
        getLogger().info("NordWorld enabled with phantom behavior and firework cooldowns.");
    }

    @Override
    public void onDisable() {
        reloadInFlight.set(false);
        if (phantoms != null) {
            phantoms.disable();
        }
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args) {
        if (args.length != 1 || !args[0].equalsIgnoreCase("reload")) {
            sender.sendMessage("Usage: /nordworld reload");
            return true;
        }
        if (!sender.hasPermission("nordworld.admin")) {
            sender.sendMessage("You do not have permission to reload NordWorld.");
            return true;
        }
        if (!reloadInFlight.compareAndSet(false, true)) {
            sender.sendMessage("NordWorld reload is already pending.");
            return true;
        }

        sender.sendMessage("NordWorld reload queued.");
        getServer()
                .getAsyncScheduler()
                .runNow(
                        this,
                        ignored -> {
                            WorldSettings candidate = null;
                            Exception problem = null;
                            try {
                                candidate = SettingsLoader.load(getDataFolder().toPath());
                            } catch (IOException
                                    | InvalidConfigurationException
                                    | IllegalArgumentException exception) {
                                problem = exception;
                            }
                            WorldSettings next = candidate;
                            Exception error = problem;
                            getServer()
                                    .getGlobalRegionScheduler()
                                    .execute(this, () -> finishReload(sender, next, error));
                        });
        return true;
    }

    private void finishReload(CommandSender sender, WorldSettings next, Exception error) {
        reloadInFlight.set(false);
        if (error != null) {
            getLogger()
                    .warning(
                            "NordWorld reload rejected; previous settings retained: "
                                    + describe(error));
            reply(sender, "NordWorld configuration is invalid. Previous settings remain active.");
            return;
        }

        WorldSettings previous = settings;
        try {
            fireworks.updateSettings(next.fireworks());
            phantoms.updateSettings(next.phantoms());
            settings = next;
            reply(sender, "NordWorld configuration reloaded.");
        } catch (RuntimeException exception) {
            getLogger()
                    .warning(
                            "NordWorld reload could not be applied; restoring previous settings: "
                                    + describe(exception));
            try {
                fireworks.updateSettings(previous.fireworks());
                phantoms.updateSettings(previous.phantoms());
            } catch (RuntimeException restoreError) {
                getLogger()
                        .severe(
                                "NordWorld could not restore its previous schedule: "
                                        + describe(restoreError));
            }
            reply(sender, "NordWorld configuration could not be applied. Check the console.");
        }
    }

    private void reply(CommandSender sender, String message) {
        if (sender instanceof Player player) {
            player.getScheduler().execute(this, () -> player.sendMessage(message), null, 1L);
        } else {
            sender.sendMessage(message);
        }
    }

    private String describe(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank()
                ? exception.getClass().getSimpleName()
                : message;
    }

    @Override
    public List<String> onTabComplete(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String alias,
            @NotNull String[] args) {
        if (!sender.hasPermission("nordworld.admin") || args.length != 1) {
            return List.of();
        }
        String input = args[0].toLowerCase(Locale.ROOT);
        return "reload".startsWith(input) ? List.of("reload") : List.of();
    }
}
