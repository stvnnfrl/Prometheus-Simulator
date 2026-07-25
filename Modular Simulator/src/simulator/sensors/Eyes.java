package simulator.sensors;

import simulator.avatars.Avatar;
import simulator.obstacles.Home;
import simulator.obstacles.Obstacle;

import java.util.List;

public class Eyes implements RaycastSensor {
    private final int rayCount;
    private final int maxRange;
    private final double fovRadians;

    private HitSource[] lastSources;
    private float[][] lastDirections;

    public Eyes(int rayCount, int maxRange, double fovDegrees) {
        this.rayCount = rayCount;
        this.maxRange = maxRange;
        this.fovRadians = Math.toRadians(fovDegrees);
    }

    private float[][] buildDirs(double facingAngle) {
        float[][] out = new float[rayCount][2];
        double half = fovRadians / 2.0;

        for (int i = 0; i < rayCount; i++) {
            double t;
            if (rayCount == 1) {
                t = 0.5;
            } else {
                t = (double) i / (rayCount - 1);
            }

            double angle = facingAngle - half + t * fovRadians;
            out[i] = new float[]{(float) Math.cos(angle), (float) Math.sin(angle)};
        }

        return out;
    }

    @Override
    public String getName() {
        return "Eyes";
    }

    @Override
    public int getOutputSize() {
        return rayCount;
    }

    @Override
    public float[] sense(Avatar self, Environment env) {
        this.lastDirections = buildDirs(self.getFacingAngle());

        float[] result = new float[rayCount];
        HitSource[] sources = new HitSource[rayCount];

        int cx = self.getX() + self.getRadius();
        int cy = self.getY() + self.getRadius();

        List<Obstacle> obs = env.getObstaclesNear(cx, cy, maxRange);
        List<Avatar> avs = env.getAvatarsNear(cx, cy, maxRange);

        for (int i = 0; i < rayCount; i++) {
            RayHit hit = castRay(cx, cy, lastDirections[i][0], lastDirections[i][1], self, obs, avs, env);
            result[i] = hit.distance();
            sources[i] = hit.source();
        }

        this.lastSources = sources;
        return result;
    }

    private record RayHit(float distance, HitSource source) {}

    private RayHit castRay(int cx, int cy, float dx, float dy, Avatar self,
                           List<Obstacle> obstacles, List<Avatar> avatars, Environment env) {
        float closest = maxRange;
        HitSource source = HitSource.NONE;

        float wallDist = distanceToWalls(cx, cy, dx, dy, env);
        if (wallDist >= 0 && wallDist < closest) {
            closest = wallDist;
            source = HitSource.WALL;
        }

        for (Obstacle o : obstacles) {
            if (!o.blocksLidarSensor()) continue;
            float t = o.rayIntersects(cx, cy, dx, dy);
            if (t >= 0 && t < closest) {
                closest = t;
                source = (o instanceof Home) ? HitSource.HOME : HitSource.OBSTACLE;
            }
        }

        for (Avatar a : avatars) {
            if (a == self) continue;
            float t = a.rayIntersects(cx, cy, dx, dy);
            if (t >= 0 && t < closest) {
                closest = t;
                source = HitSource.AVATAR;
            }
        }

        return new RayHit(closest, source);
    }

    private float distanceToWalls(int cx, int cy, float dx, float dy, Environment env) {
        int W = env.getCanvasWidth();
        int H = env.getCanvasHeight();
        float t_min = Float.POSITIVE_INFINITY;

        if (dx < 0) { float t = -cx / dx; if (t >= 0) t_min = Math.min(t_min, t); }
        if (dx > 0) { float t = (W - cx) / dx; if (t >= 0) t_min = Math.min(t_min, t); }
        if (dy < 0) { float t = -cy / dy; if (t >= 0) t_min = Math.min(t_min, t); }
        if (dy > 0) { float t = (H - cy) / dy; if (t >= 0) t_min = Math.min(t_min, t); }

        return (t_min == Float.POSITIVE_INFINITY) ? -1 : t_min;
    }

    @Override
    public float[][] getLastDirections() { return lastDirections; }

    @Override
    public int getMaxRange() { return maxRange; }

    @Override
    public HitSource[] getLastSources() { return lastSources; }
}
