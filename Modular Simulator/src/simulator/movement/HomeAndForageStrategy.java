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
import java.util.Random;

public class HomeAndForageStrategy implements MovementStrategy, PheromoneEmitting {
    private enum Phase { LOST, OUTBOUND, RETURNING, SEARCHING, RETURNING_WITH_FOOD }

    private static final double MAX_STEP = 3.0;
    private static final double HEADING_JITTER = 0.35;  // wander drift (rad/tick)
    private static final double GRADIENT_TURN = 0.6;    // maximum turn toward a detected pheromone gradient (rad/tick)
    private static final double WANDER_RADIUS = 450.0;  // distance from home before heading back to refresh trail (px)
    private static final double TRAIL_STRENGTH = 5.0;   // pheromone deposited per tick while returning

    private static final double RETURN_TURN = 1.2;      // max turn when returning home (rad/tick)
    private static final double AVOID_TURN = 1.4;       // max turn when avoiding obstacles (rad/tick)
    private static final double AVOID_RANGE = 40.0;     // avoid obs when they are within some distance (px)

    private Phase phase = Phase.LOST;
    private NavMode navMode = NavMode.DIRECT;
    private double heading = 0.0;
    private PheromoneDeposit pendingDeposit = null;

    // DIRECT: straight line toward home (Bug2's "m-line" pursuit).
    // WALL_FOLLOW: circling whatever's currently blocking that line, one fixed turn direction,
    //              until back on the m-line closer to home than the point where it was first hit.
    private enum NavMode { DIRECT, OBS_FOLLOW }

    // Bug2 algorithm (RETURNING only)
    private static final int OBS_HUG_SIGN = 1;         // fixed direction — required for Bug2 to terminate
    private static final double OBS_FOLLOW_TURN = 1.4; // max turn the agent rotates each update while following the wall (rad/tick)
    private static final double M_LINE_EPSILON = 4.0;  // tolerance for deciding whether the agent is back on the M-line (px)

    private static final double STANDOFF_DISTANCE = 6.0;                      // desired distance from the wall (px)
    private static final double STANDOFF_GAIN = 0.045;                        // (rad/px)
    private static final double MAX_STANDOFF_CORRECTION = Math.toRadians(35); // maximum correction allowed (rad)

    // Bug2 state is valid only while navMode == WALL_FOLLOW.
    // Snapshotted the tick wall-following begins, in PathIntegrationMemory's home-relative frame (home = origin).
    private double hitX, hitY;
    private double hitDistanceToGoal;

    // Avatar-to-avatar yielding
    private static final double AVATAR_YIELD_TURN = 0.5;   // max turn while yielding to a touched avatar (rad/tick)
    private static final double AVATAR_YIELD_SWERVE = 1.1; // target swerve angle away from current heading (rad)
    private int yieldSign = 0;                             // 0 = not yielding; ±1 = committed swerve side for this contact episode


    // Obstacle yielding for LOST, OUTBOUND, and SEARCHING because they do not implement Bug2
    private static final double OBSTACLE_TOUCH_YIELD_TURN = 0.4;
    private static final double OBSTACLE_TOUCH_SWERVE = 0.5;
    private int obstacleTouchSign = 0; // (same sign convention as above)


    // Foraging constants
    private static final double EXIT_GRACE_DISTANCE = 30.0; // distance from Home before following pehromone gradient (px)
    private static final double FOOD_GRADIENT_TURN = 0.6;

    private double returnTripStartDistance = 1.0;  // Deposit TRAIL_STRENGTH is normalized (~0 near home)

    // One direction is sampled from the weighted concentrations instead of always taking the argmax.
    // (P_i = w_i / sum(w_j), where w_i = concentration_i ^ alpha)
    // Higher -> closer to greedy argmax
    // Lower -> more exploration, letting the colony route around/past a false peak
    private static final double PHEROMONE_ALPHA = 2.0;


    @Override
    public Point computeDelta(Avatar self, SensorReading reading, MemoryManager memoryManager, Random rng) {
        pendingDeposit = null;

        PathIntegrationMemory path = memoryManager.get(PathIntegrationMemory.class);
        if (path == null) return new Point(0, 0);

        // First time the ant discovers home
        if (phase == Phase.LOST && isTouchingHome(reading)) {
            path.resetAtHome();
            phase = Phase.OUTBOUND;
        }

        // Return home (with or without food)
        if ((phase == Phase.RETURNING || phase == Phase.RETURNING_WITH_FOOD) && isTouchingHome(reading)) {
            path.resetAtHome();
            phase = Phase.SEARCHING;
            navMode = NavMode.DIRECT;
        }

        // Picked up food
        if (self.isCarryingItem() && phase == Phase.SEARCHING) {
            phase = Phase.RETURNING_WITH_FOOD;
            navMode = NavMode.DIRECT;
            returnTripStartDistance = Math.max(1.0, path.getDistanceFromHome());
        }

        return switch (phase) {
            case LOST -> computeLost(self, reading, rng);
            case OUTBOUND -> computeOutbound(self, reading, path, rng);
            case RETURNING -> computeReturning(self, reading, path, rng);
            case SEARCHING -> computeSearching(self, reading, path, rng);
            case RETURNING_WITH_FOOD -> computeReturningWithFood(self, reading, path, rng);
        };
    }

    @Override
    public PheromoneDeposit pendingDeposit() { return pendingDeposit; }


    // <--------------------------- Lost -------------------------------->
    private Point computeLost(Avatar self, SensorReading reading, Random rng) {
        Double yieldAngle = avatarYieldAngle(reading, rng);
        if (yieldAngle != null) {
            heading = turnToward(heading, yieldAngle, AVATAR_YIELD_TURN);
            return stepAlong(heading, MAX_STEP);
        }

        Double avoidAngle = obstacleAvoidanceAngle(self, reading);
        if (avoidAngle != null) {
            heading = turnToward(heading, avoidAngle, AVOID_TURN);
            return stepAlong(heading, MAX_STEP);
        }

        heading += (rng.nextDouble() * 2 - 1) * HEADING_JITTER;

        Double gradientAngle = pheromoneTrailAngle(self, reading, PheromoneType.HOME_TRAIL, rng);
        if (gradientAngle != null) {
            heading = turnToward(heading, gradientAngle, GRADIENT_TURN);
        }

        return stepAlong(heading, MAX_STEP);
    }


    // <--------------------------- Outbound -------------------------------->
    private Point computeOutbound(Avatar self, SensorReading reading, PathIntegrationMemory path, Random rng) {
        if (path.getDistanceFromHome() > WANDER_RADIUS) {
            phase = Phase.RETURNING;
            return computeReturning(self, reading, path, rng);
        }

        Double avatarYieldAngle = avatarYieldAngle(reading, rng);
        if (avatarYieldAngle != null) {
            heading = turnToward(heading, avatarYieldAngle, AVATAR_YIELD_TURN);
            return stepAlong(heading, MAX_STEP);
        }

        Double obstacleAvoidanceAngle = obstacleAvoidanceAngle(self, reading);
        if (obstacleAvoidanceAngle != null) {
            heading = turnToward(heading, obstacleAvoidanceAngle, AVOID_TURN);
            return stepAlong(heading, MAX_STEP);
        }

        heading += (rng.nextDouble() * 2 - 1) * HEADING_JITTER;
        return stepAlong(heading, MAX_STEP);
    }


    // <--------------------------- Returning home (Bug2) -------------------------------->
    private Point computeReturning(Avatar self, SensorReading reading, PathIntegrationMemory path, Random rng) {
        return navigateHome(self, reading, path, rng, PheromoneType.HOME_TRAIL, TRAIL_STRENGTH);
    }


    // <--------------------------- Searching for food -------------------------------->
    private Point computeSearching(Avatar self, SensorReading reading, PathIntegrationMemory path, Random rng) {
        // Avatar contact check
        Double avatarYieldAngle = avatarYieldAngle(reading, rng);
        if (avatarYieldAngle != null) {
            heading = turnToward(heading, avatarYieldAngle, AVATAR_YIELD_TURN);
            return stepAlong(heading, MAX_STEP);
        }

        // Visible obstacle in Eyes sensor check
        Double obstacleAvoidanceAngle = obstacleAvoidanceAngle(self, reading);
        if (obstacleAvoidanceAngle != null) {
            heading = turnToward(heading, obstacleAvoidanceAngle, AVOID_TURN);
            return stepAlong(heading, MAX_STEP);
        }

        // Physical obstacle contact check
        Double obstacleYieldAngle = obstacleTouchYieldAngle(reading, rng);
        if (obstacleYieldAngle != null) {
            heading = turnToward(heading, obstacleYieldAngle, OBSTACLE_TOUCH_YIELD_TURN);
            return stepAlong(heading, MAX_STEP);
        }

        heading += (rng.nextDouble() * 2 - 1) * HEADING_JITTER;

        // Follow pheormone trail
        if (path.getDistanceFromHome() >= EXIT_GRACE_DISTANCE) {
            Double foodGradient = pheromoneTrailAngle(self, reading, PheromoneType.LEAF_TRAIL, rng);
            if (foodGradient != null) {
                heading = turnToward(heading, foodGradient, FOOD_GRADIENT_TURN);
            }
        }

        return stepAlong(heading, MAX_STEP);
    }


    // <--------------------------- Returning with food (Bug2) -------------------------------->
    private Point computeReturningWithFood(Avatar self, SensorReading reading, PathIntegrationMemory path, Random rng) {
        double gradientFraction = Math.min(1.0, path.getDistanceFromHome() / returnTripStartDistance);
        return navigateHome(self, reading, path, rng, PheromoneType.LEAF_TRAIL, TRAIL_STRENGTH * gradientFraction);
    }


    // <--------------------------- Shared Bug2 navigation -------------------------------->
    private Point navigateHome(Avatar self, SensorReading reading, PathIntegrationMemory path, Random rng,
                               PheromoneType depositType, double depositAmount) {
        double px = path.getPositionRelativeToHomeX();
        double py = path.getPositionRelativeToHomeY();
        double distanceToGoal = Math.hypot(px, py);

        pendingDeposit = new PheromoneDeposit(depositType, depositAmount);

        Double yieldAngle = avatarYieldAngle(reading, rng);
        if (yieldAngle != null) {
            heading = turnToward(heading, yieldAngle, AVATAR_YIELD_TURN);
            return stepAlong(heading, Math.min(MAX_STEP, distanceToGoal));
        }

        NearbyObstacle sensed = senseNearbyObstacle(self, reading);

        // Exit wall-following: back on the m-line with progress (the real Bug2 termination
        // check), touching the crate we're circling, touching the canvas boundary,
        // or nothing left in range to follow (e.g. the crate we were circling got removed).
        if (navMode == NavMode.OBS_FOLLOW) {
            boolean onWall = sensed != null && sensed.nearestIsWall();
            boolean onCrate = isTouchingCrate(reading);
            boolean onMLineWithProgress = isBackOnMLine(px, py) && distanceToGoal < hitDistanceToGoal;
            boolean lostTrack = sensed == null;

            if (onWall || onCrate || onMLineWithProgress || lostTrack) {
                navMode = NavMode.DIRECT;
            }
        }

        // Enter wall-following on physical contact only (Tarsi — omnidirectional, catches
        // the corner/blind-spot cases Eyes' cone misses)
        if (navMode == NavMode.DIRECT && (isTouchingObstacle(reading) || isTouchingAvatar(reading))) {
            navMode = NavMode.OBS_FOLLOW;
            hitX = px;
            hitY = py;
            hitDistanceToGoal = distanceToGoal;
        }

        double targetAngle;
        double turnRate;
        if (navMode == NavMode.OBS_FOLLOW) {
            targetAngle = obstacleFollowAngle(self, sensed);
            turnRate = OBS_FOLLOW_TURN;
        } else {
            targetAngle = Math.atan2(path.getVectorHomeY(), path.getVectorHomeX());
            turnRate = RETURN_TURN;
        }

        heading = turnToward(heading, targetAngle, turnRate);

        return stepAlong(heading, Math.min(MAX_STEP, distanceToGoal));
    }

    private double obstacleFollowAngle(Avatar self, NearbyObstacle hit) {
        if (hit == null) return heading;
        double tangentAngle = normalizeAngle(hit.awayAngle() + OBS_HUG_SIGN * Math.PI / 2);

        double desiredCenterDistance = self.getRadius() + STANDOFF_DISTANCE;
        double standoffError = hit.nearestDistance() - desiredCenterDistance;
        double correction = Math.max(-MAX_STANDOFF_CORRECTION, Math.min(standoffError * STANDOFF_GAIN, MAX_STANDOFF_CORRECTION));

        return tangentAngle + OBS_HUG_SIGN * correction;
    }

    private record NearbyObstacle(double awayAngle, double nearestDistance, boolean nearestIsWall) {}

    private NearbyObstacle senseNearbyObstacle(Avatar self, SensorReading reading) {
        float[][] directions = reading.getRayDirections();
        float[] distances = reading.getRayData();
        HitSource[] sources = reading.getRaySources();

        if (directions == null || distances == null || sources == null) return null;

        double pushX = 0, pushY = 0;
        float nearest = Float.POSITIVE_INFINITY;
        boolean nearestIsWall = false;
        boolean blocked = false;

        for (int i = 0; i < distances.length; i++) {
            if (sources[i] != HitSource.WALL && sources[i] != HitSource.OBSTACLE) continue;
            if (distances[i] >= AVOID_RANGE) continue;

            blocked = true;
            double proximity = (AVOID_RANGE - distances[i]) / AVOID_RANGE;
            double urgency = proximity * proximity * proximity;
            pushX -= directions[i][0] * urgency;
            pushY -= directions[i][1] * urgency;

            if (distances[i] < nearest) {
                nearest = distances[i];
                nearestIsWall = (sources[i] == HitSource.WALL);
            }
        }

        if (!blocked) return null;

        double awayAngle = (Math.abs(pushX) < 1e-6 && Math.abs(pushY) < 1e-6)
            ? self.getFacingAngle() + Math.PI / 2
            : Math.atan2(pushY, pushX);

        return new NearbyObstacle(awayAngle, nearest, nearestIsWall);
    }



    private Double obstacleAvoidanceAngle(Avatar self, SensorReading reading) {
        NearbyObstacle hit = senseNearbyObstacle(self, reading);
        if (hit == null) return null;

        double angle = hit.awayAngle();

        if (hit.nearestIsWall()) {
            angle = normalizeAngle(hit.awayAngle + OBS_HUG_SIGN * Math.PI / 2);
        }

        return angle;
    }

    /**
     * If another avatar is touching, choose a random side once (left or right) and
     * returns a target heading angle.
     */
    private Double avatarYieldAngle(SensorReading reading, Random rng) {
        if (!isTouchingAvatar(reading)) {
            yieldSign = 0;
            return null;
        }

        if (yieldSign == 0) {
            yieldSign = rng.nextBoolean() ? 1 : -1;
        }

        return normalizeAngle(heading + yieldSign * AVATAR_YIELD_SWERVE);
    }

    /**
     * Handles obstacle contact that may be missed by directional sensors and
     * returns a target heading angle.
     */
    private Double obstacleTouchYieldAngle(SensorReading reading, Random rng) {
        if (!isTouchingObstacle(reading)) {
            obstacleTouchSign = 0;
            return null;
        }

        if (obstacleTouchSign == 0) {
            obstacleTouchSign = rng.nextBoolean() ? 1 : -1;
        }

        return normalizeAngle(heading + obstacleTouchSign * OBSTACLE_TOUCH_SWERVE);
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

    // ACO-style trail choice: antenna directions are weighted by
    // concentration^PHEROMONE_ALPHA and sampled probabilistically instead of always
    // choosing the strongest signal, allowing exploration and avoiding false peaks.
    private Double pheromoneTrailAngle(Avatar self, SensorReading reading, PheromoneType type, Random rng) {
        float[] antennaData = reading.getPheromoneData();
        if (antennaData == null || antennaData.length == 0) return null;

        double[] weights = new double[Antennae.ANGLE_COUNT];
        double totalWeight = 0.0;
        boolean anySignal = false;

        for (int a = 0; a < Antennae.ANGLE_COUNT; a++) {
            float v = Antennae.getReading(antennaData, type, a);

            if (v > 0) anySignal = true;
            double w = Math.pow(v, PHEROMONE_ALPHA);
            weights[a] = w;
            totalWeight += w;
        }

        if (!anySignal || totalWeight < 1e-9) return null;

        double r = rng.nextDouble() * totalWeight;
        int chosen = Antennae.ANGLE_COUNT - 1;
        double cumulative = 0.0;
        for (int a = 0; a < Antennae.ANGLE_COUNT; a++) {
            cumulative += weights[a];
            if (cumulative > r) {
                chosen = a;
                break;
            }
        }

        return self.getFacingAngle() + Antennae.angleOffsetFor(chosen);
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


    // <--------------------------- Touch related methods ------------------------>
    private boolean isTouchingHome(SensorReading reading) {
        return touchChannel(reading, TouchChannel.IN_HOME) > 0.5f;
    }

    private boolean isTouchingObstacle(SensorReading reading) {
        return touchChannel(reading, TouchChannel.TOUCHING_OBSTACLE) > 0.5f;
    }

    private boolean isTouchingAvatar(SensorReading reading) {
        return touchChannel(reading, TouchChannel.TOUCHING_AVATAR) > 0.5f;
    }

    private boolean isTouchingCrate(SensorReading reading) {
        return touchChannel(reading, TouchChannel.TOUCHING_CRATE) > 0.5f;
    }

    private float touchChannel(SensorReading reading, TouchChannel channel) {
        float[] touch = reading.getTouchData();
        if (touch == null || touch.length <= channel.getIndex()) return 0f;
        return touch[channel.getIndex()];
    }
}
