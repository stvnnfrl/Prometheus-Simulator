package simulator.sensors;

import simulator.avatars.Avatar;
import simulator.obstacles.Obstacle;

import java.util.List;

public class LiDARSensor implements Sensor {
    private static final boolean DEBUG_MODE = false;

    private final int directions_count;
    private final int maxRange;
    private final float[][] directions;

    private HitSource[] lastSources;

    // default constructor (8 directions, 120 range)
    public LiDARSensor() {
        this(8, 120);
    }

    // custom constructor
    public LiDARSensor(int directions, int maxRange) {
        this.directions_count = directions;
        this.maxRange = maxRange;
        this.directions = buildDirs(directions);
    }

    private float[][] buildDirs(int n) {
        float[][] out = new float[n][2];
        for (int i = 0; i < n; i++) {
            double angle = 2 * Math.PI * i / n;
            out[i] = new float[]{
                (float) Math.cos(angle),
                (float) Math.sin(angle)
            };
        }
        return out;
    }

    @Override
    public String getName() {
        return "LiDAR";
    }

    @Override
    public int getOutputSize() {
        return directions_count;
    }

    @Override
    public float[] sense(Avatar self, Environment env) {
        float[] result = new float[directions_count];
        HitSource[] sources = new HitSource[directions_count];

        int cx = self.getX() + self.getRadius();
        int cy = self.getY() + self.getRadius();

        List<Obstacle> obs = env.getObstaclesNear(cx, cy, maxRange);
        List<Avatar> avs = env.getAvatarsNear(cx, cy,  maxRange);

        for (int i = 0; i < directions_count; i++) {
            RayHit hit = castRay(cx, cy, directions[i][0], directions[i][1], self, obs, avs, env);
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
                source = HitSource.OBSTACLE;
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

        // For debugging
        if (DEBUG_MODE && closest < maxRange) {
            float hitX = cx + closest * dx;
            float hitY = cy + closest * dy;
            System.out.printf("[LiDAR Hit] Origin:(%d,%d) -> Hit:(%.2f,%.2f) | Dist: %.2f | Dir:(%.2f,%.2f) | Source: %s%n",
                cx, cy, hitX, hitY, closest, dx, dy, source);
        }

        return new RayHit(closest, source);
    }

    private float distanceToWalls(int cx, int cy, float dx, float dy, Environment env) {
        int W = env.getCanvasWidth();
        int H = env.getCanvasHeight();

        float t_min = Float.POSITIVE_INFINITY;

        // the ray equations are:
        // x(t) = cx + t * dx
        // y(t) = cy + t * dy

        // left wall (x = 0)
        //    0 = cx + t * dx
        // => t = (0 - cx) / dx
        if (dx < 0) {
            float t = -cx / dx;
            if (t >= 0) t_min = Math.min(t_min, t);
        }

        // right wall (x = W)
        if (dx > 0) {
            float t = (W - cx) / dx;
            if (t >= 0) t_min = Math.min(t_min, t);
        }

        // top wall (y = 0)
        if (dy < 0) {
            float t = -cy / dy;
            if (t >= 0) t_min = Math.min(t_min, t);
        }

        // bottom wall (y = H)
        if (dy > 0) {
            float t = (H - cy) / dy;
            if (t >= 0) t_min = Math.min(t_min, t);
        }

        return (t_min == Float.POSITIVE_INFINITY) ? -1 : t_min;
    }

    public float[][] getDirections() { return directions; }

    public int getMaxRange() { return maxRange; }

    public HitSource[] getLastSources() { return lastSources; }
}
