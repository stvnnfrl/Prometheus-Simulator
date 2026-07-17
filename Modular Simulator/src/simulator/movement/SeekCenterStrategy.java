package simulator.movement;

import simulator.avatars.Avatar;
import simulator.memory.*;
import simulator.sensors.SensorReading;

import java.awt.Point;
import java.util.*;


public class SeekCenterStrategy implements MovementStrategy {
    private static final double MIN_EXPLORED_WIDTH = 700.0;
    private static final double MIN_EXPLORED_HEIGHT = 500.0;

    private static final double MAX_STEP = 5.0;
    private static final int SEARCH_RADIUS_CELLS = 25;
    private static final int RECOVERY_SEARCH_RADIUS_CELLS = 15;

    boolean inRecoveryMode = false;

    // Default mode state (frontier exploration via A*)
    private List<AStarPathfinder.Node> currentPath = null;
    private int currentPathIndex = 0;
    private int[] currentGoal = null;

    // Recovery mode state (BFS escape to nearest FREE cell)
    private List<BfsPathfinder.Node> recoveryPath = null;
    private int recoveryIndex = 0;

    // Solve oscillations:
    // - No same goal twice
    // - No goals that are provably unreachable
    private Long lastFailedGoal = null;


    @Override
    public Point computeDelta(Avatar self, SensorReading reading, MemoryManager memory, Random rng) {
        LocationMemory location = memory.get(LocationMemory.class);
        SpatialMemory spatial = memory.get(SpatialMemory.class);
        if (location == null || spatial == null) return new Point(0, 0);

        boolean exploring = location.getExploredWidth() < MIN_EXPLORED_WIDTH
            || location.getExploredHeight() < MIN_EXPLORED_HEIGHT;

        if (!exploring) {
            return homeTowardCenter(location, rng);
        }

        //  Mode selection runs before anything else, once per tick
        int curGx = spatial.getCurrentGx();
        int curGy = spatial.getCurrentGy();

        double cx = spatial.getEstimatedX();
        double cy = spatial.getEstimatedY();

        boolean currentlyUnsafe = !spatial.isSafeToOccupyFootprint(cx, cy);

        System.out.printf("TICK id=%d curGx=%d curGy=%d cx=%.1f cy=%.1f unsafe=%b goal=%s%n",
            System.identityHashCode(self), curGx, curGy, cx, cy, currentlyUnsafe,
            currentGoal == null ? "null" : ("(" + currentGoal[0] + "," + currentGoal[1] + ")")); // <---------------------- TEMP

        boolean wasInRecovery = inRecoveryMode;
        inRecoveryMode = currentlyUnsafe;

        System.out.printf("MODE_SWITCH wasRecovery=%b nowRecovery=%b at (%d,%d)%n",
            wasInRecovery, inRecoveryMode, curGx, curGy); // <----------------------------------------------------------------- TEMP

        // Recovery cycle just ended (was unsafe last tick, and safe now).
        // Force a fresh replan so the avatar doesn't immediately walk right back into the same spot.
        // See tryFrontiers for the only place a goal is actually proven permanently unreachable.
        if (wasInRecovery && !inRecoveryMode){
            if (currentGoal != null) lastFailedGoal = SpatialMemory.cellKey(currentGoal[0], currentGoal[1]);

            currentGoal = null;
            currentPath = null;
            currentPathIndex = 0;
        }


        if (inRecoveryMode) {
            return computeRecoveryDelta(spatial, curGx, curGy, rng);
        } else {
            recoveryPath = null;
            return computeDefaultDelta(spatial, curGx, curGy, rng);
        }
    }


    // <--------------------------- Recovery mode method ------------------------------>
    private Point computeRecoveryDelta(SpatialMemory spatial, int curGx, int curGy, Random rng) {
        if (recoveryPath == null || recoveryPath.isEmpty() || recoveryIndex >= recoveryPath.size()) {
            recoveryPath = BfsPathfinder.findRecoveryPath(spatial, curGx, curGy, RECOVERY_SEARCH_RADIUS_CELLS);
            recoveryIndex = 0;
        }

        if (recoveryPath.isEmpty()) {
            if (spatial.isSafeToOccupyFootprint(spatial.getEstimatedX(), spatial.getEstimatedY())) {
                return new Point(0, 0);
            }
            spatial.debugPrintInflationAround(curGx, curGy, 10); // <-------------------------------------------------  TEMP
            // Boxed in within the search radius
            return new Point(rng.nextInt(9) - 4, rng.nextInt(9) - 4);
        }

        BfsPathfinder.Node target = recoveryPath.get(recoveryIndex);

        // Advance when the center reaches the target cell
        if (curGx == target.gx() && curGy == target.gy()) {
            recoveryIndex++;

            if (recoveryIndex >= recoveryPath.size()) {
                return new Point(0, 0);
            }

            target = recoveryPath.get(recoveryIndex);
        }


        return seekCell(spatial, target.gx(), target.gy());
    }


    // <--------------------------- Normal mode methods-------------------------------->
    private Point computeDefaultDelta(SpatialMemory spatial, int curGx, int curGy, Random rng) {
        // Goal reached
        if (currentGoal != null && curGx == currentGoal[0] && curGy == currentGoal[1]) {
            currentGoal = null;
            currentPath = null;
            currentPathIndex = 0;
        }

        // Current navigation plan is invalid or finished
        if (currentGoal == null || currentPath == null || currentPath.isEmpty() || currentPathIndex >= currentPath.size()) {
            replan(spatial, curGx, curGy);

            // Still no path after replanning
            if (currentGoal == null || currentPath == null || currentPath.isEmpty() || currentPathIndex >= currentPath.size()) {
                return new Point(rng.nextInt(9) - 4, rng.nextInt(9) - 4);
            }
        }

        AStarPathfinder.Node target = currentPath.get(currentPathIndex);

        // Advance when the center reaches the target cell
        if (curGx == target.gx() && curGy == target.gy()) {
            currentPathIndex++;

            if (currentPathIndex >= currentPath.size()) {
                return new Point(0, 0);
            }

            target = currentPath.get(currentPathIndex);
        }

        double targetWorldX = target.gx() * spatial.getCellSize() + spatial.getCellSize() / 2.0; // <---------------------------TEMP
        double targetWorldY = target.gy() * spatial.getCellSize() + spatial.getCellSize() / 2.0;
        boolean targetFootprintSafe = spatial.isSafeToOccupyFootprint(targetWorldX, targetWorldY);
        System.out.printf("PATH_TARGET gx=%d gy=%d footprintSafe=%b%n", target.gx(), target.gy(), targetFootprintSafe);

        return seekCell(spatial, target.gx(), target.gy());
    }


    /**
     * Picks a frontier goal and paths to it via A*.
     * Goal continuity: keeps the existing goal (re-routing to it).
     */
    private void replan(SpatialMemory spatial, int curGx, int curGy) {
        // If there is already a goal and is safe to stand on, compute A* from current position to that same goal
        if (currentGoal != null && spatial.isSafeForPlanning(currentGoal[0], currentGoal[1])) {

            List<AStarPathfinder.Node> path = AStarPathfinder.findPath(spatial, curGx, curGy, currentGoal[0], currentGoal[1]);

            if (!path.isEmpty()) {
                currentPath = path;
                currentPathIndex = 0;
                return;
            }

            // Re-route failed even though the goal looked fine a moment ago — record it
            // so the very next replan doesn't immediately re-pay for the same failed search.
            spatial.markGoalUnreachable(currentGoal[0], currentGoal[1]);
        }

        List<int[]> frontiers = spatial.findFrontiers(SEARCH_RADIUS_CELLS);

        if (tryFrontiers(spatial, curGx, curGy, frontiers)) return;

        currentGoal = null;
        currentPath = null;
        currentPathIndex = 0;
    }

    private boolean tryFrontiers(SpatialMemory spatial, int curGx, int curGy, List<int[]> frontiers) {
        for (int[] frontier : frontiers) {
            long key = SpatialMemory.cellKey(frontier[0], frontier[1]);

            // Skip the frontier that most recently triggered recovery
            if (lastFailedGoal != null && lastFailedGoal == key) {
                continue;
            }

            // Skip anything SpatialMemory already knows is unreachable right now
            if (spatial.isKnownUnreachable(frontier[0], frontier[1])) {
                continue;
            }

            List<AStarPathfinder.Node> path = AStarPathfinder.findPath(spatial, curGx, curGy, frontier[0], frontier[1]);

            if (!path.isEmpty()) {
                currentGoal = frontier;
                currentPath = path;
                currentPathIndex = 0;
                lastFailedGoal = null;
                return true;
            }
        }

         return false;
    }


    // <--------------------------- Shared helper -------------------------------->
    private Point seekCell(SpatialMemory spatial, int targetGx, int targetGy) {
        int targetWorldX = targetGx * spatial.getCellSize() + spatial.getCellSize() / 2;
        int targetWorldY = targetGy * spatial.getCellSize() + spatial.getCellSize() / 2;

        double curX = spatial.getEstimatedX();
        double curY = spatial.getEstimatedY();

        double vx = targetWorldX - curX;
        double vy = targetWorldY - curY;
        double dist = Math.hypot(vx, vy);

        double len = Math.max(1e-6, dist);
        double step = Math.min(MAX_STEP, dist);
        int dx = (int) Math.round((vx / len) * step);
        int dy = (int) Math.round((vy / len) * step);

        return new Point(dx, dy);
    }


    // <--------------------------- Center found -------------------------------->
    private Point homeTowardCenter(LocationMemory location, Random rng) {
        double vx = location.getEstimatedCenterX() - location.getEstimatedX();
        double vy = location.getEstimatedCenterY() - location.getEstimatedY();
        double len = Math.max(1e-6, Math.hypot(vx, vy));

        int dx = (int) Math.round((vx / len) * MAX_STEP) + rng.nextInt(3) - 1;
        int dy = (int) Math.round((vy / len) * MAX_STEP) + rng.nextInt(3) - 1;
        return new Point(dx, dy);
    }
}