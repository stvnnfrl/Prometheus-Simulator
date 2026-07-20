package simulator.ui;

import simulator.avatars.Avatar;
import simulator.obstacles.Obstacle;

import java.awt.*;
import java.util.*;
import java.util.List;

public class SpatialGrid {
    record CellKey(int x, int y) {}

    private final int cellSize;

    private final Map<CellKey, List<Obstacle>> obstacleCollisionCells = new HashMap<>();
    private final Map<CellKey, List<Avatar>> avatarCells = new HashMap<>();

    private final Map<Obstacle, Set<CellKey>> obstacleCollisionLookup = new HashMap<>();
    private final Map<Avatar, Set<CellKey>> avatarLookup = new HashMap<>();

    public SpatialGrid(int cellSize) {
        this.cellSize = cellSize;
    }

    public void clearObstacles() {
        this.obstacleCollisionCells.clear();
        this.obstacleCollisionLookup.clear();
    }

    // <------------------ Insert ---------------------->
    public void insertObstacle(Obstacle o) {
        removeObstacle(o); // no-op if not present; guarantees no duplicate cell-list entries
        Set<CellKey> cells = getCoveredCells(o.getCollisionBounds());
        obstacleCollisionLookup.put(o, cells);
        for (CellKey key: cells) {
            obstacleCollisionCells.computeIfAbsent(key, k -> new ArrayList<>()).add(o);
        }
    }

    public void insertAvatar(Avatar a) {
        Set<CellKey> cells = getCoveredCells(a.getBounds());

        avatarLookup.put(a, cells);

        for (CellKey key : cells) {
            avatarCells
                    .computeIfAbsent(key, k -> new ArrayList<>())
                    .add(a);
        }
    }

    // <------------------ Remove ----------------------->
    public void removeObstacle(Obstacle o) {
        Set<CellKey> cells = obstacleCollisionLookup.remove(o);
        if (cells == null) return;

        for (CellKey key : cells) {
            List<Obstacle> list = obstacleCollisionCells.get(key);

            if (list != null) {
                list.remove(o);
                if (list.isEmpty()) obstacleCollisionCells.remove(key);
            }
        }
    }

    public void removeAvatar(Avatar a) {
        Set<CellKey> cells = avatarLookup.remove(a);
        if (cells == null) return;

        for (CellKey key : cells) {
            List<Avatar> list = avatarCells.get(key);
            if (list != null) {
                list.remove(a);
                if (list.isEmpty()) avatarCells.remove(key);
            }
        }
    }

    // <------------------- Update (moving) ------------------------->
    public void updateObstacle(Obstacle o) {
        removeObstacle(o);
        insertObstacle(o);
    }

    public void updateAvatar(Avatar a) {
        removeAvatar(a);
        insertAvatar(a);
    }

    // <------------------------ Query ------------------------->
    public List<Obstacle> getNearbyObstacles(Rectangle r) {
        Set<CellKey> cells = getCoveredCells(r);

        Set<Obstacle> result = new HashSet<>();
        for (CellKey key : cells) {
            List<Obstacle> nearbyObs = obstacleCollisionCells.get(key);
            if (nearbyObs != null) result.addAll(nearbyObs);
        }

        return new ArrayList<>(result);
    }

    public List<Avatar> getNearbyAvatars(Rectangle r) {
        Set<CellKey> cells = getCoveredCells(r);

        Set<Avatar> result = new HashSet<>();
        for (CellKey key : cells) {
            List<Avatar> nearbyAvatars = avatarCells.get(key);
            if (nearbyAvatars != null) result.addAll(nearbyAvatars);
        }

        return new ArrayList<>(result);
    }


    // <---------------------- Helpers -------------------------->
    private Set<CellKey> getCoveredCells(Rectangle r) {
        Set<CellKey> cells = new HashSet<>();

        int startX = r.x / cellSize;
        int endX = (r.x + r.width) / cellSize;
        int startY = r.y / cellSize;
        int endY = (r.y + r.height) / cellSize;

        for (int x = startX; x <= endX; x++) {
            for (int y = startY; y <= endY; y++) {
                cells.add(new CellKey(x, y));
            }
        }

        return cells;
    }
}
