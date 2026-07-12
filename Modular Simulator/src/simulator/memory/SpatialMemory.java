package simulator.memory;

import simulator.avatars.Avatar;
import simulator.sensors.HitSource;
import simulator.sensors.SensorReading;

import java.util.*;

public class SpatialMemory implements Memory {
    private double estimatedX, estimatedY; // (0,0) is the center of the robot
    private final int avatarRadius;

    public enum CellState { UNKNOWN, FREE, BLOCKED }
    private final int cellSize;

    // Inflation layer: used in addition to the static layer.
    private final int inflationRadiusCells;
    private final Set<Long> inflatedGrid = new HashSet<>();

    // Static layer: walls + static obstacles.
    // Once a cell is committed BLOCKED, nothing can downgrade it.
    // This is what AStarPathfinder, findFrontiers(), and findTouchTargets() read.
    private final Map<Long, CellState> staticGrid = new HashMap<>();

    // Dynamic layer: cells another avatar is believed to occupy THIS TICK only.
    // Cleared and rebuilt from scratch every update() call, so a cell
    // "unblocks" the instant an avatar isn't sensed there anymore.
    private final Set<Long> dynamicGrid = new HashSet<>();


    public SpatialMemory(int cellSize, int avatarRadius, double spawnCenterX, double spawnCenterY) {
        this.cellSize = cellSize;
        this.avatarRadius = avatarRadius;
        this.estimatedX = spawnCenterX;
        this.estimatedY = spawnCenterY;
        this.inflationRadiusCells = (int) Math.ceil(avatarRadius / (double) cellSize);
    }

    @Override
    public String getName() {
        return "Spatial";
    }

    @Override
    public void update(Avatar self, SensorReading reading, double actualDx, double actualDy) {
        estimatedX += actualDx;
        estimatedY += actualDy;

        double cx = estimatedX;
        double cy = estimatedY;

        // Rebuilt every tick
        dynamicGrid.clear();

        markFootprint(cx, cy, avatarRadius);

        float[][] directions = reading.getLidarDirections();
        float[] raysOutput = reading.getLidarData();
        HitSource[] sources = reading.getLidarSources();
        if (directions == null || raysOutput == null) return;

        int lidarRange = reading.getLidarMaxRange();

        for (int i = 0; i < directions.length; i++) {
            float distance = raysOutput[i];
            // If a reading somehow arrives without source tags, treat any hit as static
            // rather than letting it slide into the dynamic layer.
            HitSource source = (sources != null && i < sources.length && sources[i] != null)
                ? sources[i]
                : (distance < lidarRange ? HitSource.OBSTACLE : HitSource.NONE);


            double endX = cx + directions[i][0] * distance;
            double endY = cy + directions[i][1] * distance;

            markRaycast(cx, cy, endX, endY, source);
        }
    }

    private void markFootprint(double cx, double cy, double radius) {
        int left = toGridX(cx - radius);
        int right = toGridX(cx + radius);
        int top = toGridY(cy - radius);
        int bottom = toGridY(cy + radius);

        for (int gx = left; gx <= right; gx++) {
            for (int gy = top; gy <= bottom; gy++) {
                markStaticFree(gx, gy);
            }
        }
    }


    // <--------------------- Bresenham raycasting ------------------------->
    /**
     *  Walks every grid cell the ray actually passes through, in order.
     *  The endpoint is BLOCKED only if the ray actually hit something there.
     */
    private void markRaycast(double x0, double y0, double x1, double y1, HitSource source) {
        int gx0 = toGridX(x0), gy0 = toGridY(y0);
        int gx1 = toGridX(x1), gy1 = toGridY(y1);

        int dx = Math.abs(gx1 - gx0), signX = gx0 < gx1 ? 1 : -1;
        int dy = -Math.abs(gy1 - gy0), signY = gy0 < gy1 ? 1 : -1;
        int err = dx + dy;

        while (true) {
            if (gx0 == gx1 && gy0 == gy1) {
                markEndpoint(gx0, gy0, source);
                break;
            }

            markStaticFree(gx0, gy0);

            int doubleErr = 2 * err;
            if (doubleErr >= dy) { err += dy; gx0 += signX; }
            if (doubleErr <= dx) { err += dx; gy0 += signY; }
        }
    }


    private void markEndpoint(int gx, int gy, HitSource source) {
        switch (source) {
            case AVATAR -> dynamicGrid.add(cellKey(gx, gy));
            case WALL, OBSTACLE -> markStaticBlocked(gx, gy);
            case NONE -> markStaticFree(gx, gy);
        }
    }

    /**
     * A cell can only be FREE if it was UNKNONW. Nothing can downgrade a BLOCKED cell to a FREE.
     * This guard is what makes the static layer consistent.
     */
    private void markStaticFree(int gx, int gy) {
        long k = cellKey(gx, gy);
        if (staticGrid.get(k) == CellState.BLOCKED) return;
        staticGrid.put(k, CellState.FREE);
    }

    private void markStaticBlocked(int gx, int gy) {
        long k = cellKey(gx, gy);
        if (staticGrid.get(k) == CellState.BLOCKED) return;
        staticGrid.put(k, CellState.BLOCKED);

        // Inflate around
        for (int dx = -inflationRadiusCells; dx <= inflationRadiusCells; dx++) {
            for (int dy = -inflationRadiusCells; dy <= inflationRadiusCells; dy++) {
                if (Math.hypot(dx, dy) > inflationRadiusCells) continue;
                inflatedGrid.add(cellKey(gx + dx, gy + dy));
            }
        }

    }

    public CellState getStaticState(int gx, int gy) {
        return staticGrid.getOrDefault(cellKey(gx, gy), CellState.UNKNOWN);
    }

    public boolean isHardBlocked(int gx, int gy) {
        return getStaticState(gx, gy) == CellState.BLOCKED;
    }

    /**
     * Static layer + inflation margin, ignoring other avatars,
     * to know if a path can be planned through here or no.
     * Used by A* and findFrontiers
     */
    public boolean isSafeForPlanning(int gx, int gy) {
        long k = cellKey(gx, gy);
        return getStaticState(gx, gy) == CellState.FREE && !inflatedGrid.contains(k);
    }

    /**
     * Planning-safe + dynamic layer (avatars)
     * Used by the mode selection footprint scan
     */
    public boolean isSafeToOccupy(int gx, int gy) {
        return isSafeForPlanning(gx, gy) && !dynamicGrid.contains(cellKey(gx, gy));
    }


    /**
     * Square footprint safety check, same shape as markFootprint().
     * True only if every cell the avatar's body would occupy at (cx, cy) is safe.
     */
    public boolean isSafeToOccupyFootprint(double cx, double cy, double radius) {
        int left = toGridX(cx - radius);
        int right = toGridX(cx + radius);
        int top = toGridY(cy - radius);
        int bottom = toGridY(cy + radius);

        for (int gx = left; gx <= right; gx++) {
            for (int gy = top; gy <= bottom; gy++) {
                if (!isSafeToOccupy(gx, gy)) return false;
            }
        }
        return true;
    }

    /**
     * Static layer + dynamic layer, no inflation cells
     * since recovery's job is to cross that margin to reach a cell that clears isSafeToOccupy.
     */
    public boolean isTraversableForRecovery(int gx, int gy) {
        return !isHardBlocked(gx, gy) && !dynamicGrid.contains(cellKey(gx, gy));
    }

    // <---------------------- Frontier methods ---------------------------->
    /**
     * A frontier cell is any FREE cell adjacent to at least one UNKNOWN cell.
     * Returns frontier cells as grid coordinates, nearest-first.
     */
    public List<int[]> findFrontiers(int searchRadiusCells) {
        int originGx = toGridX(estimatedX);
        int originGy = toGridY(estimatedY);

        List<int[]> frontiers = new ArrayList<>();

        for (int dx = -searchRadiusCells; dx <= searchRadiusCells; dx++) {
            for (int dy = -searchRadiusCells; dy <= searchRadiusCells; dy++) {
                int gx = originGx + dx;
                int gy = originGy + dy;

                if (getStaticState(gx, gy) != CellState.FREE) continue;
                if (hasUnknownNeighbor(gx, gy)) {
                    frontiers.add(new int[]{gx, gy});
                }
            }
        }

        frontiers.sort(Comparator.comparingInt(c ->
            (c[0] - originGx) * (c[0] - originGx) + (c[1] - originGy) * (c[1] - originGy)
        ));

        return frontiers;
    }

    private boolean hasUnknownNeighbor(int gx, int gy) {
        int[][] n = {{1,0},{-1,0},{0,1},{0,-1}};
        for (int[] d : n) {
            if (getStaticState(gx + d[0], gy + d[1]) == CellState.UNKNOWN) return true;
        }
        return false;
    }


    // <------------------------- Grid methods ------------------------------->
    public static long cellKey(int gx, int gy) {
        return (((long) gx) << 32) ^ (gy & 0xffffffffL);
    }

    public int toGridX(double x) { return (int) Math.floor(x / cellSize); }
    public int toGridY(double y) { return (int) Math.floor(y / cellSize); }


    // <------------------------- Touch sensor methods ------------------------->
    // * They may or may not be useful, in the future. If not remove them.
    /**
     * Find places where the avatar can stand right next to an obstacle.
     * Returns a list of cells.
     */
    public List<int[]> findTouchTargets(int searchRadiusCells) {
        int originGx = toGridX(estimatedX);
        int originGy = toGridY(estimatedY);

        List<int[]> targets = new ArrayList<>();

        for (int dx = -searchRadiusCells; dx <= searchRadiusCells; dx++) {
            for (int dy = -searchRadiusCells; dy <= searchRadiusCells; dy++) {
                int gx = originGx + dx;
                int gy = originGy + dy;

                if (getStaticState(gx, gy) != CellState.FREE) continue;
                if (isAdjacentToObstacle(gx, gy)) targets.add(new int[]{gx, gy});
            }
        }

        return targets;
    }

    private boolean isAdjacentToObstacle(int gx, int gy) {
        int[][] n = {{1,0},{-1,0},{0,1},{0,-1}};
        for (int[] d : n) {
            if (getStaticState(gx + d[0], gy + d[1]) == CellState.BLOCKED) return true;
        }
        return false;
    }


    // <------------------------- Getters ---------------------------->
    public int getCellSize() { return cellSize; }
    public int getInflationRadiusCells() { return inflationRadiusCells; }

    public int getAvatarRadius() { return avatarRadius; }

    public double getEstimatedX() { return estimatedX; }
    public double getEstimatedY() { return estimatedY; }

    public int getCurrentGx() { return toGridX(estimatedX); }
    public int getCurrentGy() { return toGridY(estimatedY); }


    // <----------------------- Testing -------------------------->
    /**
     * Read-only snapshot of every cell this avatar currently has a belief about
     * (every non-UNKNOWN entry actually stored in the grid).
     */
    public record CellEntry(int gx, int gy, CellState state) {}

    public List<CellEntry> getKnownCells() {
        List<CellEntry> out = new ArrayList<>(staticGrid.size());
        for (Map.Entry<Long, CellState> e : staticGrid.entrySet()) {
            long k = e.getKey();
            int gx = (int) (k >> 32);
            int gy = (int) k;
            out.add(new CellEntry(gx, gy, e.getValue()));
        }

        return out;
    }

    /**
     * Grid cells another avatar is believed to occupy THIS TICK. Not wired
     * into SpatialMemoryViewer yet, but exposed for whenever a dynamic overlay is needed.
     */
    public List<int[]> getDynamicCells() {
        List<int[]> out = new ArrayList<>(dynamicGrid.size());
        for (long k : dynamicGrid) {
            int gx = (int) (k >> 32);
            int gy = (int) k;
            out.add(new int[]{gx, gy});
        }
        return out;
    }

    public List<int[]> getInflatedCells() {
        List<int[]> out = new ArrayList<>(inflatedGrid.size());
        for (long k : inflatedGrid) {
            int gx = (int) (k >> 32);
            int gy = (int) k;
            out.add(new int[]{gx, gy});
        }

        return out;
    }
}