package com.netgraniz.nordworld;

record PhantomSettings(
        boolean debug,
        long spawnIntervalTicks,
        double spawnChance,
        int maximumNearbyPhantoms,
        double phantomCountRadius,
        double minimumSpawnDistance,
        double maximumSpawnDistance,
        int spawnAttempts,
        int spawnHeight,
        int baseCheckRadius,
        long movementIntervalTicks,
        int chorusAvoidanceRadius,
        double stuckDistance,
        int stuckChecks) {

    PhantomSettings {
        requireRange(spawnIntervalTicks, 20, 72_000, "spawn.interval-ticks");
        requireRange(spawnChance, 0.0, 1.0, "spawn.chance");
        requireRange(maximumNearbyPhantoms, 1, 128, "spawn.maximum-near-player");
        requireRange(phantomCountRadius, 16.0, 512.0, "spawn.count-radius");
        requireRange(minimumSpawnDistance, 8.0, 512.0, "spawn.minimum-distance");
        requireRange(
                maximumSpawnDistance,
                minimumSpawnDistance + 1.0,
                1_024.0,
                "spawn.maximum-distance");
        requireRange(spawnAttempts, 1, 64, "spawn.attempts");
        requireRange(spawnHeight, 8, 64, "spawn.height-above-surface");
        requireRange(baseCheckRadius, 1, 24, "spawn.base-check-radius");
        requireRange(movementIntervalTicks, 20, 1_200, "movement.interval-ticks");
        requireRange(chorusAvoidanceRadius, 1, 8, "movement.chorus-radius");
        requireRange(stuckDistance, 0.1, 16.0, "movement.stuck-distance");
        requireRange(stuckChecks, 1, 20, "movement.stuck-checks");
    }

    private static void requireRange(long value, long minimum, long maximum, String key) {
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException(key + " must be from " + minimum + " to " + maximum);
        }
    }

    private static void requireRange(double value, double minimum, double maximum, String key) {
        if (!Double.isFinite(value) || value < minimum || value > maximum) {
            throw new IllegalArgumentException(key + " must be from " + minimum + " to " + maximum);
        }
    }
}
