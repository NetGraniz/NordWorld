package com.netgraniz.nordworld;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Immutable regional snapshots used without querying entities in foreign regions. */
final class PhantomPositions {
    record Position(UUID world, double x, double y, double z) {
    }

    private record Cell(UUID world, int x, int z) {
    }

    private final Map<UUID, Position> byId = new ConcurrentHashMap<>();
    private final Map<Cell, Map<UUID, Position>> cells = new ConcurrentHashMap<>();

    synchronized void update(UUID id, Position next) {
        Position previous = byId.put(id, next);
        if (previous != null && !cell(previous).equals(cell(next))) {
            removeCell(id, previous);
        }
        cells.computeIfAbsent(cell(next), ignored -> new ConcurrentHashMap<>()).put(id, next);
    }

    synchronized void remove(UUID id) {
        Position previous = byId.remove(id);
        if (previous != null) {
            removeCell(id, previous);
        }
    }

    int count(UUID world, double x, double y, double z, double radius) {
        int count = 0;
        for (int cellX = coordinate(x - radius); cellX <= coordinate(x + radius); cellX++) {
            for (int cellZ = coordinate(z - radius); cellZ <= coordinate(z + radius); cellZ++) {
                Map<UUID, Position> entries = cells.get(new Cell(world, cellX, cellZ));
                if (entries == null) {
                    continue;
                }
                for (Position position : entries.values()) {
                    if (Math.abs(position.x() - x) <= radius
                            && Math.abs(position.y() - y) <= radius
                            && Math.abs(position.z() - z) <= radius) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    synchronized void clear() {
        byId.clear();
        cells.clear();
    }

    private static int coordinate(double value) {
        return (int) Math.floor(value / 128.0);
    }

    private static Cell cell(Position position) {
        return new Cell(position.world(), coordinate(position.x()), coordinate(position.z()));
    }

    private void removeCell(UUID id, Position previous) {
        Cell key = cell(previous);
        Map<UUID, Position> entries = cells.get(key);
        if (entries != null) {
            entries.remove(id);
            if (entries.isEmpty()) {
                cells.remove(key, entries);
            }
        }
    }
}
