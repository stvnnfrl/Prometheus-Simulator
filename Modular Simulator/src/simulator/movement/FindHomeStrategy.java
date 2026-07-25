package simulator.movement;

import simulator.avatars.Avatar;
import simulator.memory.MemoryManager;
import simulator.memory.PathIntegrationMemory;
import simulator.pheromone.PheromoneEmitting;
import simulator.pheromone.PheromoneType;
import simulator.sensors.Antennae;
import simulator.sensors.HitSource;
import simulator.sensors.SensorReading;
import simulator.sensors.TouchChannel;

import java.awt.Point;
import java.util.Arrays;
import java.util.Random;

public class FindHomeStrategy implements MovementStrategy, PheromoneEmitting {
    private enum Phase { LOST, OUTBOUND, RETURNING }



    private static final double MAX_STEP = 3.0;
    private static final double HEADING_JITTER = 0.35;  // wander drift (rad/tick)
    private static final double GRADIENT_TURN = 0.6;    // maximum turn toward a detected pheromone gradient (rad/tick)
    private static final double WANDER_RADIUS = 450.0;  // distance from home before heading back to refresh trail (px)
    private static final double TRAIL_STRENGTH = 5.0;   // pheromone deposited per tick while returning

    private static final double RETURN_TURN = 1.2;      // max turn when returning home (rad/tick)
    private static final double AVOID_TURN = 1.4;       // max turn when avoiding obstacles (rad/tick)
    private static final double AVOID_RANGE = 40.0;     // avoid obs when they are within some distance (px)

    // DIRECT: straight line toward home (Bug2's "m-line" pursuit).
    // WALL_FOLLOW: circling whatever's currently blocking that line, one fixed turn direction,
    //              until back on the m-line closer to home than the point where it was first hit.
    private enum NavMode { DIRECT, WALL_FOLLOW }

    // Bug2 algorithm (RETURNING only)
    private static final int WALL_HUG_SIGN = 1;         // fixed direction — required for Bug2 to terminate
    private static final double WALL_FOLLOW_TURN = 1.4; // max turn the agent rotates each update while following the wall (rad/tick)
    private static final double M_LINE_EPSILON = 4.0;   // tolerance for deciding whether the agent is back on the M-line (px)

    private Phase phase = Phase.LOST;
    private NavMode navMode = NavMode.DIRECT;
    private double heading = 0.0;
    private PheromoneDeposit pendingDeposit = null;

    // Bug2 state is valid only while navMode == WALL_FOLLOW.
    // Snapshotted the tick wall-following begins, in PathIntegrationMemory's home-relative frame (home = origin).
    private double hitX, hitY;
    private double hitDistanceToGoal;

    @Override
    public Point computeDelta(Avatar self, SensorReading reading, MemoryManager memoryManager, Random rng) {
        pendingDeposit = null;

        PathIntegrationMemory path = memoryManager.get(PathIntegrationMemory.class);
        if (path == null) return new Point(0, 0);

        if (phase == Phase.LOST && path.hasFoundHome()) {
            phase = Phase.OUTBOUND;
        }

        if (isTouchingHome(reading)) {
            path.resetAtHome();
            phase = Phase.OUTBOUND;
            navMode = NavMode.DIRECT;
        }

        return switch (phase) {
            case LOST -> computeLost(self, reading, rng);
            case OUTBOUND -> computeOutbound(self, reading, path, rng);
            case RETURNING -> computeReturning(self, reading, path);
        };
    }

    @Override
    public PheromoneDeposit pendingDeposit() { return pendingDeposit; }


    // <--------------------------- Lost -------------------------------->
    private Point computeLost(Avatar self, SensorReading reading, Random rng) {
        Double avoidAngle = obstacleAvoidanceAngle(self, reading);
        if (avoidAngle != null) {
            heading = turnToward(heading, avoidAngle, AVOID_TURN);
            return stepAlong(heading, MAX_STEP);
        }

        heading += (rng.nextDouble() * 2 - 1) * HEADING_JITTER;

        Double gradientAngle = strongestGradientAngle(self, reading);
        if (gradientAngle != null) {
            heading = turnToward(heading, gradientAngle, GRADIENT_TURN);
        }

        return stepAlong(heading, MAX_STEP);
    }


    // <--------------------------- Outbound -------------------------------->
    private Point computeOutbound(Avatar self, SensorReading reading, PathIntegrationMemory path, Random rng) {
        if (path.getDistanceFromHome() > WANDER_RADIUS) {
            phase = Phase.RETURNING;
            return computeReturning(self, reading, path);
        }

        Double avoidAngle = obstacleAvoidanceAngle(self, reading);
        if (avoidAngle != null) {
            heading = turnToward(heading, avoidAngle, AVOID_TURN);
            return stepAlong(heading, MAX_STEP);
        }

        heading += (rng.nextDouble() * 2 - 1) * HEADING_JITTER;
        return stepAlong(heading, MAX_STEP);
    }


    // <--------------------------- Returning -------------------------------->
    private Point computeReturning(Avatar self, SensorReading reading, PathIntegrationMemory path) {
        double px = path.getPositionRelativeToHomeX();
        double py = path.getPositionRelativeToHomeY();
        double distanceToGoal = Math.hypot(px, py);

        // Exit wall-following once back on the m-line AND strictly closer to home
        // than when the obstacle was first hit — the actual Bug2 termination check.
        if (navMode == NavMode.WALL_FOLLOW && isBackOnMLine(px, py) &&  distanceToGoal < hitDistanceToGoal) {
            navMode = NavMode.DIRECT;
        }

        // Enter wall-following on physical contact (Tarsi — omnidirectional, catches
        // the corner/blind-spot cases Eyes' 45° cone misses).
        if (navMode == NavMode.DIRECT && (isTouchingObstacle(reading) || isTouchingAvatar(reading))) {
            navMode = NavMode.WALL_FOLLOW;
            hitX = px;
            hitY = py;
            hitDistanceToGoal = distanceToGoal;
        }

        double targetAngle;
        double turnRate;
        if (navMode == NavMode.WALL_FOLLOW) {
            targetAngle = wallFollowAngle(self, reading);
            turnRate = WALL_FOLLOW_TURN;
        } else {
            targetAngle = Math.atan2(path.getVectorHomeY(), path.getVectorHomeX());
            turnRate = RETURN_TURN;
        }

        heading = turnToward(heading, targetAngle, turnRate);
        pendingDeposit = new PheromoneDeposit(PheromoneType.HOME_TRAIL, TRAIL_STRENGTH);

        return stepAlong(heading, Math.min(MAX_STEP, distanceToGoal));
    }

    private double wallFollowAngle (Avatar self, SensorReading reading) {
        Double avoidAngle = obstacleAvoidanceAngle(self, reading);
        if (avoidAngle == null) {
            return heading + WALL_HUG_SIGN * Math.PI / 2;
        }

        return avoidAngle + WALL_HUG_SIGN * Math.PI / 2;
    }

    /**
     * True if the current position is within tolerance of the Bug2 M-line (from home/origin to hit point)
     * Point-to-line-through-origin distance: |hitX * py - hitY * px| / |hit|.
     */
    private boolean isBackOnMLine(double px, double py) {
        double hitLen = Math.hypot(hitX, hitY);
        if (hitLen < 1e-6) return true; // for safety, but should never happen
        double perpDist = Math.abs(hitX * py - hitY * px) / hitLen;
        return perpDist <= M_LINE_EPSILON;
    }

    // <--------------------------- Shared helpers -------------------------------->
    private Point stepAlong(double angle, double step) {
        int dx = (int) Math.round(Math.cos(angle) * step);
        int dy = (int) Math.round(Math.sin(angle) * step);
        return new Point(dx, dy);
    }


    private boolean isTouchingHome(SensorReading reading) {
        return touchChannel(reading, TouchChannel.IN_HOME) > 0.5f;
    }

    private boolean isTouchingObstacle(SensorReading reading) {
        return touchChannel(reading, TouchChannel.TOUCHING_OBSTACLE) > 0.5f;
    }

    private boolean isTouchingAvatar(SensorReading reading) {
        return touchChannel(reading, TouchChannel.TOUCHING_AVATAR) > 0.5f;
    }

    private float touchChannel(SensorReading reading, TouchChannel channel) {
        float[] touch = reading.getTouchData();
        if (touch == null || touch.length <= channel.getIndex()) return 0f;
        return touch[channel.getIndex()];
    }



    /**
     * Computes the best direction to turn to avoid nearby walls/obstacles.
     */
    private Double obstacleAvoidanceAngle(Avatar self, SensorReading reading) {
        float[][] directions = reading.getRayDirections();
        float[] distances = reading.getRayData();
        HitSource[] sources = reading.getRaySources();

        if (directions == null || distances == null || sources == null) return null;

        double pushX = 0;
        double pushY = 0;
        boolean blocked = false;

        for (int i = 0; i < distances.length; i++) {
            if (sources[i] != HitSource.WALL && sources[i] != HitSource.OBSTACLE) continue;
            if (distances[i] >= AVOID_RANGE) continue;

            blocked = true;
            double urgency = (AVOID_RANGE - distances[i] / AVOID_RANGE);
            pushX -= directions[i][0] * urgency;
            pushY -= directions[i][1] * urgency;
        }

        if (!blocked) return null;
        if (Math.abs(pushX) < 1e-6 && Math.abs(pushY) < 1e-6) {
            return self.getFacingAngle() + Math.PI / 2;
        }

        return Math.atan2(pushY, pushX);
    }

    private Double strongestGradientAngle(Avatar self, SensorReading reading) {
        float[] antennaData = reading.getPheromoneData();

        if (antennaData == null || antennaData.length == 0) return null;

        int best = -1;
        float bestValue = 0f;

        for (int a = 0; a < Antennae.ANGLE_COUNT; a++) {
            float v = Antennae.getReading(antennaData, PheromoneType.HOME_TRAIL, a);
            if (v > bestValue) {
                bestValue = v;
                best = a;
            }
        }

        if (best == -1) return null;
        return self.getFacingAngle() + Antennae.angleOffsetFor(best);
    }

    private double turnToward(double current, double target, double maxTurn) {
        double diff = normalizeAngle(target - current);
        return current + Math.max(-maxTurn, Math.min(maxTurn, diff));
    }

    private double normalizeAngle(double a) {
        while (a > Math.PI) a -= 2 * Math.PI;
        while (a < -Math.PI) a += 2 * Math.PI;
        return a;
    }
}
