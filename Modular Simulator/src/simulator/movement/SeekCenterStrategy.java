package simulator.movement;

import simulator.avatars.Avatar;
import simulator.memory.LocationMemory;
import simulator.memory.MemoryManager;
import simulator.memory.SpatialMemory;
import simulator.sensors.SensorReading;

import java.awt.Point;
import java.util.List;
import java.util.Random;

public class SeekCenterStrategy implements MovementStrategy {
    private static final double MAX_STEP = 4.0;
    private static final int SEARCH_RADIUS_CELLS = 25;

    private static final double MIN_EXPLORED_WIDTH = 700.0;
    private static final double MIN_EXPLORED_HEIGHT = 500.0;

    // per-avatar path state — strategy instance must be per-avatar, not shared
    private List<int[]> currentPath = null;
    private int pathIndex = 0;

    @Override
    public Point computeDelta(Avatar self, SensorReading reading, MemoryManager memory, Random rng) {
        LocationMemory location = memory.get(LocationMemory.class);
        SpatialMemory spatial = memory.get(SpatialMemory.class);
        if (location == null || spatial == null) return new Point(0, 0);

        boolean exploring = location.getExploredWidth() < MIN_EXPLORED_WIDTH
            || location.getExploredHeight() < MIN_EXPLORED_HEIGHT;

        if (!exploring) {
            return homeToward(location, rng);
        }

        // no path, finished path
        if (currentPath == null || pathIndex >= currentPath.size()) {
            replan(spatial);
        }

        // invalidate path
        if (currentPath != null && isPathInvalidated(spatial)) {
            currentPath = null; // force replan next tick
        }

        // no reachable frontier found — fallback to gentle random nudge
        if (currentPath == null || currentPath.isEmpty()) {
            return new Point(rng.nextInt(5) - 2, rng.nextInt(5) - 2);
        }

        int[] nextCell = currentPath.get(pathIndex);
        int targetWorldX = nextCell[0] * spatial.getCellSize() + spatial.getCellSize() / 2;
        int targetWorldY = nextCell[1] * spatial.getCellSize() + spatial.getCellSize() / 2;

        double curX = spatial.getEstimated_x() + spatial.getAvatarRadius();
        double curY = spatial.getEstimated_y() + spatial.getAvatarRadius();

        double vx = targetWorldX - curX;
        double vy = targetWorldY - curY;
        double dist = Math.hypot(vx, vy);

        if (dist < spatial.getCellSize() * 0.5) {
            pathIndex++; // reached this waypoint, advance
        }

        double len = Math.max(1e-6, dist);
        int dx = (int) Math.round((vx / len) * MAX_STEP);
        int dy = (int) Math.round((vy / len) * MAX_STEP);
        return new Point(dx, dy);
    }

    private boolean isPathInvalidated(SpatialMemory spatial) {
        // check only remaining waypoints
        for (int i = pathIndex; i < currentPath.size(); i++) {
            int[] cell = currentPath.get(i);
            if (spatial.getState(cell[0], cell[1]) == SpatialMemory.CellState.BLOCKED) return true;
        }
        return false;
    }

    private void replan(SpatialMemory spatial) {
        List<int[]> frontiers = spatial.findFrontiers(SEARCH_RADIUS_CELLS);
        if (frontiers.isEmpty()) {
            currentPath = null;
            return;
        }

        int startGx = spatial.getCurrentGx();
        int startGy = spatial.getCurrentGy();

        // try nearest frontiers in order until one yields a valid path
        for (int[] frontier : frontiers) {
            List<int[]> path = AStarPathfinder.findPath(spatial, startGx, startGy, frontier[0], frontier[1]);
            if (!path.isEmpty()) {
                currentPath = path;
                pathIndex = 0;
                return;
            }
        }

        currentPath = null;
    }

    private Point homeToward(LocationMemory location, Random rng) {
        double vx = location.getEstimatedCenterX() - location.getEstX();
        double vy = location.getEstimatedCenterY() - location.getEstY();
        double len = Math.max(1e-6, Math.hypot(vx, vy));

        int dx = (int) Math.round((vx / len) * MAX_STEP) + rng.nextInt(3) - 1;
        int dy = (int) Math.round((vy / len) * MAX_STEP) + rng.nextInt(3) - 1;
        return new Point(dx, dy);
    }
}
