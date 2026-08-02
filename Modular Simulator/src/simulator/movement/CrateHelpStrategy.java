package simulator.movement;

import simulator.avatars.Avatar;
import simulator.avatars.CrateAction;
import simulator.memory.MemoryManager;
import simulator.memory.PathIntegrationMemory;
import simulator.obstacles.Crate;
import simulator.pheromone.PheromoneEmitting;
import simulator.pheromone.PheromoneType;
import simulator.sensors.SensorReading;

import simulator.sensors.mechanoreception.CrateSlots;
import simulator.sensors.mechanoreception.MechanoReading;
import simulator.sensors.sight.*;
import simulator.sensors.smell.*;
import simulator.ui.GameModel;

import java.awt.*;
import java.util.Random;

public class CrateHelpStrategy implements MovementStrategy, PheromoneEmitting {
    private enum Phase { SEARCHING, WORKING }

    private static final double MAX_STEP = 3.0;
    private static final double ARRIVAL_TOLERANCE = 8.0; // distance from assigned grip position considered "close enough" to start working" (px)
    private static final double ALIGNED_THRESHOLD = 0.2; // angular difference below which the ant goes straight to slot instead of orbiting (rad)

    private static final double CRATE_CORNER_RADIUS = CrateSlots.HALF * Math.sqrt(2);
    private static final double CLEARANCE_MARGIN = 10.0; // extra buffer beyond the crate to avoid grazing its corners while orbiting (px)
    private static final double SAFE_ORBIT_RADIUS = CRATE_CORNER_RADIUS + 2 * GameModel.AVATAR_SIZE + CLEARANCE_MARGIN;
    private static final double MIN_CLEARANCE_RADIUS = CRATE_CORNER_RADIUS + GameModel.AVATAR_SIZE + CLEARANCE_MARGIN;

    private static final double APPROACH_TURN = 0.8;     // max turn toward while approaching assigned slot (rad/tick)
    private static final double WORK_TURN = 1.2;         // max turn when PUSH/PULL allowing faster alignment (rad/tick)
    private static final double WORK_DOT_EPSILON = 0.15; // treat |dot| < ε as approximately perpendicular
    private static final double CRATE_HELP_STRENGTH = 5.0;

    private static final int APPROACH_TIMEOUT_TICKS = 180; // ~3s at 60 ticks/sec — give up if not arrived by then

    // Searching — mirrors HomeAndForageStrategy.computeSearching exactly
    private static final double HEADING_JITTER = 0.35;
    private static final double AVOID_TURN = 1.4;
    private static final double AVOID_RANGE = 40.0;
    private static final double CRATE_GRADIENT_TURN = 0.6;
    private static final double PHEROMONE_ALPHA = 2.0;

    private static final double AVATAR_YIELD_TURN = 0.5;
    private static final double AVATAR_YIELD_SWERVE = 1.1;
    private int yieldSign = 0;

    private static final double OBSTACLE_TOUCH_YIELD_TURN = 0.4;
    private static final double OBSTACLE_TOUCH_SWERVE = 0.5;
    private int obstacleTouchSign = 0;

    private Phase phase = Phase.SEARCHING;
    private int slot = -1;
    private double heading = 0.0;
    private PheromoneDeposit pendingDeposit = null;
    private int ticksApproaching = 0;

    @Override
    public Point computeDelta(Avatar self, SensorReading reading, MemoryManager memoryManager, Random rng) {
        pendingDeposit = null;

        PathIntegrationMemory path = memoryManager.get(PathIntegrationMemory.class);
        if (path == null || !path.hasFoundHome()) { return new Point(0, 0); }

        if (reading.touch().inHome()) {
            path.resetAtHome();
        }

        MechanoReading grip = reading.mechano();

        // Exit WORKING state
        if (phase == Phase.WORKING && !grip.cratePresent()) {
            release(self);
        }

        // Enter WORKING state
        if (phase == Phase.SEARCHING && reading.touch().touchingCrate() && path.hasFoundHome() && !reading.touch().inHome()) {
            phase = Phase.WORKING;
            ticksApproaching = 0;
        }

        return switch (phase) {
            case SEARCHING -> computeSearching(self, reading, rng);
            case WORKING -> computeWorking(self, reading, grip, path, rng);
        };
    }

    @Override
    public PheromoneDeposit pendingDeposit() { return pendingDeposit; }


    // <--------------------------- Searching -------------------------------->
    private Point computeSearching(Avatar self, SensorReading reading, Random rng) {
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

        Double obstacleYieldAngle = obstacleTouchYieldAngle(reading, rng);
        if (obstacleYieldAngle != null) {
            heading = turnToward(heading, obstacleYieldAngle, OBSTACLE_TOUCH_YIELD_TURN);
            return stepAlong(heading, MAX_STEP);
        }

        heading += (rng.nextDouble() * 2 - 1) * HEADING_JITTER;

        Double crateGradient = pheromoneTrailAngle(self, reading, PheromoneType.CRATE_HELP, rng);
        if (crateGradient != null) {
            heading = turnToward(heading, crateGradient, CRATE_GRADIENT_TURN);
        }

        return stepAlong(heading, MAX_STEP);
    }


    // <--------------------------- Working -------------------------------->
    private Point computeWorking(Avatar self, SensorReading reading, MechanoReading grip, PathIntegrationMemory path, Random rng) {
        if (reading.touch().inHome()) {
            release(self);
            return new Point(0, 0);
        }

        if (slot == -1 || grip.isSlotOccupied(slot)) {
            slot = chooseSlot(grip, self);
            ticksApproaching = 0;
            if (slot == -1) {
                release(self); // fully staffed elsewhere
                return new Point(0, 0);
            }
        }

        double crateCenterX = grip.crateCenterX();
        double crateCenterY = grip.crateCenterY();
        double crateAngle = grip.crateAngle();
        boolean gripped = grip.crateGripped();

        CrateSlots.SlotPose pose = CrateSlots.worldPose(crateCenterX, crateCenterY, crateAngle, slot);
        double standX = pose.standX(self.getRadius());
        double standY = pose.standY(self.getRadius());

        int selfCx = self.getX() + self.getRadius();
        int selfCy = self.getY() + self.getRadius();
        double distToStand = Math.hypot(standX - selfCx, standY - selfCy);

        boolean arrived = gripped && distToStand < ARRIVAL_TOLERANCE;

        if (!arrived) {
            if (++ticksApproaching > APPROACH_TIMEOUT_TICKS) {
                release(self);
                return new Point(0, 0);
            }

            self.setCrateAction(CrateAction.MOVE);
            return approach(crateCenterX, crateCenterY, standX, standY, selfCx, selfCy);
        }

        ticksApproaching = 0;
        return work(self, path, pose, crateCenterX, crateCenterY);
    }

    private Point approach(double crateCenterX, double crateCenterY, double standX, double standY,
                           int selfCenterX, int selfCenterY) {
        double distToCrateCenter = Math.hypot(selfCenterX - crateCenterX, selfCenterY - crateCenterY);
        double targetAngle = Math.atan2(standY - crateCenterY, standX - crateCenterX);
        double currentAngle = Math.atan2(selfCenterY - crateCenterY, selfCenterX - crateCenterX);
        double angularDiff = normalizeAngle(targetAngle - currentAngle);

        double aimX, aimY;
        if (Math.abs(angularDiff) < ALIGNED_THRESHOLD || distToCrateCenter > SAFE_ORBIT_RADIUS + 30) {
            aimX = standX;
            aimY = standY;
        } else {
            double effectiveRadius = Math.max(MIN_CLEARANCE_RADIUS, Math.min(distToCrateCenter, SAFE_ORBIT_RADIUS));

            double maxAngularStep = MAX_STEP / effectiveRadius;
            double orbitAngle = currentAngle + Math.max(-maxAngularStep, Math.min(angularDiff, maxAngularStep));

            aimX = crateCenterX + SAFE_ORBIT_RADIUS * Math.cos(orbitAngle);
            aimY = crateCenterY + SAFE_ORBIT_RADIUS * Math.sin(orbitAngle);
        }

        double targetHeading = Math.atan2(aimY - selfCenterY, aimX - selfCenterX);
        heading = turnToward(heading, targetHeading, APPROACH_TURN);
        return stepAlong(heading, MAX_STEP);
    }

    private Point work(Avatar self, PathIntegrationMemory path, CrateSlots.SlotPose pose,
                       double crateCenterX, double crateCenterY) {
        pendingDeposit = new PheromoneDeposit(PheromoneType.CRATE_HELP, CRATE_HELP_STRENGTH);

        int selfCx = self.getX() + self.getRadius();
        int selfCy = self.getY() + self.getRadius();

        double crateToHomeX = path.getVectorHomeX() + (selfCx - crateCenterX);
        double crateToHomeY = path.getVectorHomeY() + (selfCy - crateCenterY);
        double crateHomeLen = Math.hypot(crateToHomeX, crateToHomeY);

        double dot = (crateHomeLen > 1e-6)
            ? (pose.normalX() * crateToHomeX + pose.normalY() * crateToHomeY) / crateHomeLen
            : 0.0;

        if (Math.abs(dot) < WORK_DOT_EPSILON) {
            self.setCrateAction(CrateAction.MOVE);
            return new Point(0, 0);
        }

        CrateAction mode = (dot > 0) ? CrateAction.PULL : CrateAction.PUSH;
        self.setCrateAction(mode);

        double workAngle = (mode == CrateAction.PULL)
            ? Math.atan2(pose.normalY(), pose.normalX())
            : Math.atan2(-pose.normalY(), -pose.normalX());

        heading = turnToward(heading, workAngle, WORK_TURN);
        return stepAlong(heading, MAX_STEP);
    }


    // <--------------------------- Slot selection -------------------------------->
    private int chooseSlot(MechanoReading grip, Avatar self) {
        double crateCenterX = grip.crateCenterX();
        double crateCenterY = grip.crateCenterY();
        double crateAngle = grip.crateAngle();

        int selfCx = self.getX() + self.getRadius();
        int selfCy = self.getY() + self.getRadius();

        int best = -1;
        double bestDistSquared = Double.MAX_VALUE;

        for (int s = 0; s < CrateSlots.SLOT_COUNT; s++) {
            if (grip.isSlotOccupied(s)) continue;

            CrateSlots.SlotPose pose = CrateSlots.worldPose(crateCenterX, crateCenterY, crateAngle, s);
            double dx = pose.standX(self.getRadius()) - selfCx;
            double dy = pose.standY(self.getRadius()) - selfCy;
            double distSquared = dx * dx + dy * dy;

            if (distSquared < bestDistSquared) {
                bestDistSquared = distSquared;
                best = s;
            }
        }

        return best;
    }

    private void release(Avatar self) {
        self.setCrateAction(CrateAction.PUSH);
        slot = -1;
        ticksApproaching = 0;
        phase = Phase.SEARCHING;
    }


    // <--------------------------- Obstacle / avatar sensing (same as HomeAndForageStrategy) -------------------------------->
    private record NearbyObstacle(double awayAngle, double nearestDistance, boolean nearestIsWall) {}

    private NearbyObstacle senseNearbyObstacle(Avatar self, SensorReading reading) {
        RaycastReading rc = reading.raycast();
        float[][] directions = rc.directions();
        float[] distances = rc.distances();
        HitSource[] sources = rc.sources();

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
            angle = normalizeAngle(hit.awayAngle() + Math.PI / 2);
        }

        return angle;
    }

    private Double avatarYieldAngle(SensorReading reading, Random rng) {
        if (!reading.touch().touchingAvatar()) {
            yieldSign = 0;
            return null;
        }

        if (yieldSign == 0) {
            yieldSign = rng.nextBoolean() ? 1 : -1;
        }

        return normalizeAngle(heading + yieldSign * AVATAR_YIELD_SWERVE);
    }

    private Double obstacleTouchYieldAngle(SensorReading reading, Random rng) {
        if (!reading.touch().touchingObstacle()) {
            obstacleTouchSign = 0;
            return null;
        }

        if (obstacleTouchSign == 0) {
            obstacleTouchSign = rng.nextBoolean() ? 1 : -1;
        }

        return normalizeAngle(heading + obstacleTouchSign * OBSTACLE_TOUCH_SWERVE);
    }

    private Double pheromoneTrailAngle(Avatar self, SensorReading reading, PheromoneType type, Random rng) {
        SmellReading smell = reading.smell();

        double[] weights = new double[Antennae.ANGLE_COUNT];
        double totalWeight = 0.0;
        boolean anySignal = false;

        for (int a = 0; a < Antennae.ANGLE_COUNT; a++) {
            float v = smell.at(type, a);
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


    // <--------------------------- Shared helpers -------------------------------->
    private Point stepAlong(double angle, double step) {
        int dx = (int) Math.round(Math.cos(angle) * step);
        int dy = (int) Math.round(Math.sin(angle) * step);
        return new Point(dx, dy);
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