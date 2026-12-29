package com.netgraniz.nordworld;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

final class SettingsLoader {
    private static final String FIREWORKS_FILE = "fireworks.yml";
    private static final String PHANTOMS_FILE = "phantoms.yml";

    private SettingsLoader() {}

    static void prepareFiles(JavaPlugin plugin) throws IOException {
        Path directory = plugin.getDataFolder().toPath();
        Files.createDirectories(directory);
        saveIfMissing(plugin, directory, FIREWORKS_FILE);
        saveIfMissing(plugin, directory, PHANTOMS_FILE);
    }

    static WorldSettings load(Path directory) throws IOException, InvalidConfigurationException {
        YamlConfiguration fireworks = loadYaml(directory.resolve(FIREWORKS_FILE).toFile());
        YamlConfiguration phantoms = loadYaml(directory.resolve(PHANTOMS_FILE).toFile());
        return new WorldSettings(
                new FireworkSettings(requiredInt(fireworks, "cooldown-ticks")),
                new PhantomSettings(
                        requiredBoolean(phantoms, "debug"),
                        requiredLong(phantoms, "spawn.interval-ticks"),
                        requiredDouble(phantoms, "spawn.chance"),
                        requiredInt(phantoms, "spawn.maximum-near-player"),
                        requiredDouble(phantoms, "spawn.count-radius"),
                        requiredDouble(phantoms, "spawn.minimum-distance"),
                        requiredDouble(phantoms, "spawn.maximum-distance"),
                        requiredInt(phantoms, "spawn.attempts"),
                        requiredInt(phantoms, "spawn.height-above-surface"),
                        requiredInt(phantoms, "spawn.base-check-radius"),
                        requiredLong(phantoms, "movement.interval-ticks"),
                        requiredInt(phantoms, "movement.chorus-radius"),
                        requiredDouble(phantoms, "movement.stuck-distance"),
                        requiredInt(phantoms, "movement.stuck-checks")));
    }

    private static void saveIfMissing(JavaPlugin plugin, Path directory, String name) {
        if (Files.notExists(directory.resolve(name))) {
            plugin.saveResource(name, false);
        }
    }

    private static YamlConfiguration loadYaml(File file)
            throws IOException, InvalidConfigurationException {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.load(file);
        return configuration;
    }

    private static Object required(YamlConfiguration configuration, String path) {
        Object value = configuration.get(path);
        if (value == null) {
            throw new IllegalArgumentException(path + " is required");
        }
        return value;
    }

    private static boolean requiredBoolean(YamlConfiguration configuration, String path) {
        Object value = required(configuration, path);
        if (!(value instanceof Boolean result)) {
            throw new IllegalArgumentException(path + " must be true or false");
        }
        return result;
    }

    private static int requiredInt(YamlConfiguration configuration, String path) {
        long value = requiredLong(configuration, path);
        if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(path + " is outside the supported integer range");
        }
        return (int) value;
    }

    private static long requiredLong(YamlConfiguration configuration, String path) {
        Object value = required(configuration, path);
        if (!(value instanceof Byte
                || value instanceof Short
                || value instanceof Integer
                || value instanceof Long)) {
            throw new IllegalArgumentException(path + " must be an integer");
        }
        return ((Number) value).longValue();
    }

    private static double requiredDouble(YamlConfiguration configuration, String path) {
        Object value = required(configuration, path);
        if (!(value instanceof Number number)) {
            throw new IllegalArgumentException(path + " must be a number");
        }
        return number.doubleValue();
    }
}
