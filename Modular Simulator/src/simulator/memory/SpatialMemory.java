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

    private static final double HIT_LOGODDS = 2.0;
    private static final double MISS_LOGODDS = -1.0;
    private static final double MAX_LOGODDS = 6.0;
    private static final double MIN_LOGODDS = -6.0;

    private static final double BLOCKED_ENTER_THRESHOLD = 4.0;
    private static final double BLOCKED_EXIT_THRESHOLD = 1.0;
    private static final double FREE_ENTER_THRESHOLD = -1.0;
    private static final double FREE_EXIT_THRESHOLD = 2.0;

    // Static layer: walls + static obstacles, represented as log-odds confidence per cell:
    // - Absent key (UNKNOWN) == 0.
    // - Each ray hit adds HIT_LOGODDS (toward BLOCKED);
    // - each ray pass-through adds MISS_LOGODDS (toward FREE).
    // Clamped to [MIN_LOGODDS, MAX_LOGODDS] so a cell doesn't stay in a state permanently.
    // This is what AStarPathfinder, findFrontiers(), and findTouchTargets() read.
    private final Map<Long, Double> confidenceGrid = new HashMap<>();

    // Hysteretic discrete state per cell, memoized. Absent key means UNKNOWN.
    // Needed because hysteresis requires remembering the current state.
    private final Map<Long, CellState> discreteState = new HashMap<>();

    // Inflation layer: used in addition to the static layer.
    private final int inflationRadiusCells;
    private final Map<Long, Integer> inflatedRefCount = new HashMap<>();

    // Dynamic layer: cells another avatar is believed to occupy THIS TICK only.
    // Cleared and rebuilt from scratch every update() call
    private static final double DYNAMIC_PENALTY_MAX = 15.0;
    private static final double DYNAMIC_PENALTY_DECAY = 1.5;
    private final Set<Long> dynamicGrid = new HashSet<>();

    // A set of all frontier cells. Updated in O(1) at each actual state transition (see
    // refreshFrontierStatusAround), so findFrontiers() no longer rescans a
    // searchRadius^2 window from scratch every call, which is, obviously, O(searchRadius^2).
    private final Set<Long> frontierCells = new HashSet<>();

    // Cache of "a full pathfinding search already failed to reach this goal, and the map hasn't changed since."
    // Event-driven: the moment beliefMapVersion increments (done by any state changes anywhere),
    // every existing entry implicitly goes stale, since its stored version no longer matches current.
    // See isKnownUnreachable / markGoalUnreachable.
    private long beliefMapVersion = 0;
    private final Map<Long, Long> unreachableGoalVersions = new HashMap<>();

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
                markConfidenceFree(gx, gy);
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

            markConfidenceFree(gx0, gy0);

            int doubleErr = 2 * err;
            if (doubleErr >= dy) { err += dy; gx0 += signX; }
            if (doubleErr <= dx) { err += dx; gy0 += signY; }
        }
    }


    private void markEndpoint(int gx, int gy, HitSource source) {
        switch (source) {
            case AVATAR -> dynamicGrid.add(cellKey(gx, gy));
            case WALL, OBSTACLE -> markConfidenceBlocked(gx, gy);
            case NONE -> markConfidenceFree(gx, gy);
        }
    }


    // <------------------------------- Grid state methods ---------------------------------->
        private void markConfidenceFree(int gx, int gy) {
        applyEvidence(gx, gy, MISS_LOGODDS);
    }

    private void markConfidenceBlocked(int gx, int gy) {
        applyEvidence(gx, gy, HIT_LOGODDS);
    }

    /**
     * Applies one piece of evidence to a cell's log-odds confidence, clamps it,
     * and propagates the side effects that used to live directly in markConfidenceFree/markConfidenceBlocked:
     * bumping beliefMapVersion, adjusting the inflation halo, and refreshing frontier status. Evidence
     * that doesn't cross a threshold still accumulates, but is otherwise a no-op.
     * No wasted inflation/frontier work for a non-event.
     */
    private void applyEvidence(int gx, int gy, double delta) {
        long k = cellKey(gx, gy);
        CellState before = getStaticState(gx, gy);

        double updated = confidenceGrid.getOrDefault(k, 0.0) + delta;
        updated = Math.max(MIN_LOGODDS, Math.min(MAX_LOGODDS, updated));
        confidenceGrid.put(k, updated);

        CellState after = computeHystereticState(before, updated);
        if (after == before) return;

        discreteState.put(k, after);

        beliefMapVersion++;
        if (before == CellState.BLOCKED) {
            adjustInflation(gx, gy, -1);
        } else if (after == CellState.BLOCKED) {
            adjustInflation(gx, gy, 1);
        }

        refreshFrontierStatusAround(gx, gy);
    }

    private void adjustInflation(int sourceGx, int sourceGy, int delta) {
        for (int dx = -inflationRadiusCells; dx <= inflationRadiusCells; dx++) {
            for (int dy = -inflationRadiusCells; dy <= inflationRadiusCells; dy++) {
                long k = cellKey(sourceGx + dx, sourceGy + dy);
                int count = inflatedRefCount.getOrDefault(k, 0) + delta;
                if (count <= 0) {
                    inflatedRefCount.remove(k);
                } else {
                    inflatedRefCount.put(k, count);
                }
            }
        }
    }

    public CellState getStaticState(int gx, int gy) {
        return discreteState.getOrDefault(cellKey(gx, gy), CellState.UNKNOWN);
    }

    private CellState computeHystereticState(CellState current, double logOdds) {
        switch (current) {
            case BLOCKED:
                if (logOdds > BLOCKED_EXIT_THRESHOLD) return CellState.BLOCKED;
                return (logOdds <= FREE_ENTER_THRESHOLD) ? CellState.FREE : CellState.UNKNOWN;
            case FREE:
                if (logOdds < FREE_EXIT_THRESHOLD) return CellState.FREE;
                return (logOdds >= FREE_ENTER_THRESHOLD) ? CellState.BLOCKED : CellState.UNKNOWN;
            case UNKNOWN:
            default:
                if (logOdds >= BLOCKED_ENTER_THRESHOLD) return CellState.BLOCKED;
                if (logOdds <= FREE_ENTER_THRESHOLD) return CellState.FREE;
                return CellState.UNKNOWN;
        }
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
        return getStaticState(gx, gy) == CellState.FREE && !isInflated(gx, gy);
    }

    private boolean isInflated(int gx, int gy) {
        return inflatedRefCount.containsKey(cellKey(gx, gy));
    }

    /**
     * Square footprint safety check, same shape as markFootprint().
     * True only if every cell the avatar's body would occupy at (cx, cy) is safe.
     */
    public boolean isSafeToOccupyFootprint(double cx, double cy) {
        int left = toGridX(cx - avatarRadius);
        int right = toGridX(cx + avatarRadius);
        int top = toGridY(cy - avatarRadius);
        int bottom = toGridY(cy + avatarRadius);

        for (int gx = left; gx <= right; gx++) {
            for (int gy = top; gy <= bottom; gy++) {
                if (isHardBlocked(gx, gy) || dynamicGrid.contains(cellKey(gx, gy))) {
                    return false;
                }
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

    /**
     * Other avatars create a soft cost around their current positions. The cost is highest
     * at the avatar's cell and decays with distance. A* uses this penalty to prefer paths
     * away from other avatars while still allowing navigation through the area if necessary.
     */
    public double dynamicPenalty(int gx, int gy) {
        if (dynamicGrid.isEmpty()) return 0.0;

        int minDist = Integer.MAX_VALUE;

        for (long k : dynamicGrid) {
            int dgx = (int) (k >> 32);
            int dgy = (int) k;
            int dist = Math.max(Math.abs(gx - dgx), Math.abs(gy - dgy));
            if (dist < minDist) minDist = dist;
            if (minDist == 0) break;
        }

        if (minDist > inflationRadiusCells) return 0.0;
        return DYNAMIC_PENALTY_DECAY * Math.exp(-minDist / DYNAMIC_PENALTY_DECAY);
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

        for (long k : frontierCells) {
            int gx = (int) (k >> 32);
            int gy = (int) k;

            if (Math.abs(gx - originGx) > searchRadiusCells) continue;
            if (Math.abs(gy - originGy) > searchRadiusCells) continue;

            frontiers.add(new int[]{gx, gy});
        }

        frontiers.sort(Comparator.comparingInt(c ->
            (c[0] - originGx) * (c[0] - originGx) + (c[1] - originGy) * (c[1] - originGy)
        ));

        return frontiers;
    }

    /**
     * True if this goal should not even be attempted right now:
     * 1. It is locally unsafe right now
     * 2. A previous A* search already proved it unreachable and the perceived map hasn't changed since then.
     *
     * Event-driven: the cached unreachable entries become stale when beliefMapVersion gets incremented.
     */
    public boolean isKnownUnreachable(int gx, int gy) {
        if (!isSafeForPlanning(gx, gy)) return true;

        Long attemptedAtVersion = unreachableGoalVersions.get(cellKey(gx, gy));
        return attemptedAtVersion != null && attemptedAtVersion == beliefMapVersion;
    }

    /**
     * Record that a full A* failed to reach this goal given everything currently known.
     */
    public void markGoalUnreachable(int gx, int gy) {
        unreachableGoalVersions.put(cellKey(gx, gy), beliefMapVersion);
    }

    private boolean hasUnknownNeighbor(int gx, int gy) {
        int[][] n = {{1,0},{-1,0},{0,1},{0,-1}};
        for (int[] d : n) {
            if (getStaticState(gx + d[0], gy + d[1]) == CellState.UNKNOWN) return true;
        }
        return false;
    }

    private void refreshFrontierStatus(int gx, int gy) {
        long k = cellKey(gx, gy);
        boolean isFrontier = getStaticState(gx, gy) == CellState.FREE && hasUnknownNeighbor(gx, gy);

        if (isFrontier) {
            frontierCells.add(k);
        } else {
            frontierCells.remove(k);
        }
    }


    private static final int[][] NEIGHBOR_OFFSETS = {{1,0},{-1,0},{0,1},{0,-1}};

    /**
     * Call on any cell whose state just actually changed. Checking neighbors too is because when one cell
     * changes from UNKNOWN -> KNOWN, it can make its adjacent free cells lose their frontier status.
     */
    private void refreshFrontierStatusAround(int gx, int gy) {
        refreshFrontierStatus(gx, gy);
        for (int[] d : NEIGHBOR_OFFSETS) {
            refreshFrontierStatus(gx + d[0], gy + d[1]);
        }
    }


    // <------------------------- Conversion methods ------------------------------->
    public static long cellKey(int gx, int gy) { return (((long) gx) << 32) ^ (gy & 0xffffffffL); }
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
        List<CellEntry> out = new ArrayList<>();
        for (long k : confidenceGrid.keySet()) {
            int gx = (int) (k >> 32);
            int gy = (int) k;

            CellState state = getStaticState(gx, gy);
            if (state == CellState.UNKNOWN) continue;

            out.add(new CellEntry(gx, gy, state));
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
        List<int[]> out = new ArrayList<>(inflatedRefCount.size());
        for (long k : inflatedRefCount.keySet()) {
            int gx = (int) (k >> 32);
            int gy = (int) k;
            out.add(new int[]{gx, gy});
        }

        return out;
    }
}