package simulator.memory;

import simulator.avatars.Avatar;
import simulator.sensors.SensorReading;

import java.util.*;

public class SpatialMemory implements Memory {
    public enum CellState { UNKNOWN, FREE, BLOCKED }

    private final int cellSize;
    private final Map<Long, CellState>  grid = new HashMap<>();

    private double estimated_x = 0, estimated_y = 0;
    private int avatarRadius = 0;

    public SpatialMemory(int cellSize) {
        this.cellSize = cellSize;
    }

    @Override
    public String getName() {
        return "Spatial";
    }

    @Override
    public void update(Avatar self, SensorReading reading, double actualDx, double actualDy) {
        estimated_x += actualDx;
        estimated_y += actualDy;
        avatarRadius = self.getRadius();

        double cx = estimated_x + avatarRadius;
        double cy = estimated_y + avatarRadius;

        // mark the avatar's own footprint as FREE (it's standing there)
        markFootprint(cx, cy, avatarRadius);

        // use LiDAR to mark cells along each ray as FREE (up to hit) and then BLOCKED (at hit)
        float[][] directions = reading.getLidarDirections();
        float[] raysOutput = reading.getLidarData();
        if (directions == null || raysOutput == null) return;

        int lidarRange = reading.getLidarMaxRange();

        for (int i = 0; i < directions.length; i++) {
            float distance = raysOutput[i];
            boolean hitSomething = distance < lidarRange;

            for (int step = cellSize; step <= distance; step += cellSize) {
                int gx = toGridX(cx + directions[i][0] * step);
                int gy = toGridY(cy + directions[i][1] * step);
                setIfUnknownOrUpgrade(gx, gy);
            }

            if (hitSomething) {
                int gx = toGridX(cx + directions[i][0] * distance);
                int gy = toGridY(cy + directions[i][1] * distance);
                grid.put(cellKey(gx, gy), CellState.BLOCKED);
            }
        }
    }

    private void markFootprint(double cx, double cy, int radius) {
        int left = toGridX(cx - radius);
        int right = toGridX(cx + radius);

        int top = toGridY(cy - radius);
        int bottom = toGridY(cy + radius);

        for (int gx = left; gx <= right; gx++ ) {
            for (int gy = top; gy <= bottom; gy++) {
                grid.put(cellKey(gx, gy), CellState.FREE);
            }
        }
    }

    private void setIfUnknownOrUpgrade(int gx, int gy) {
        long key = cellKey(gx, gy);
        CellState current = grid.get(key);
        if (current == null || current == CellState.UNKNOWN) {
            grid.put(key, CellState.FREE);
        }
    }

    public CellState getState(int gx, int gy) {
        return grid.getOrDefault(cellKey(gx, gy), CellState.UNKNOWN);
    }

    /**
     * A frontier cell = FREE cell adjacent to at least one UNKNOWN cell.
     * Returns frontier cells as grid coordinates, nearest-first.
     */
    public List<int[]> findFrontiers(int searchRadiusCells) {
        int originGx = toGridX(estimated_x + avatarRadius);
        int originGy = toGridY(estimated_y + avatarRadius);

        List<int[]> frontiers = new ArrayList<>();

        for (int dx = -searchRadiusCells; dx <= searchRadiusCells; dx++) {
            for (int dy = -searchRadiusCells; dy <= searchRadiusCells; dy++) {
                int gx = originGx + dx;
                int gy = originGy + dy;

                if (getState(gx, gy) != CellState.FREE) continue;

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
            if (getState(gx + d[0], gy + d[1]) == CellState.UNKNOWN) return true;
        }
        return false;
    }


    private long cellKey(int gx, int gy) {
        return (((long) gx) << 32) ^ (gy & 0xffffffffL);
    }

    public int toGridX(double x) { return (int) Math.floor(x / cellSize); }
    public int toGridY(double y) { return (int) Math.floor(y / cellSize); }

    public int getCellSize() { return cellSize; }
    public int getAvatarRadius() { return avatarRadius; }
    public double getEstimated_x() { return estimated_x; }
    public double getEstimated_y() { return estimated_y; }

    public int getCurrentGx() { return toGridX(estimated_x + avatarRadius); }
    public int getCurrentGy() { return toGridY(estimated_y + avatarRadius); }
}
