package simulator.memory;

import simulator.avatars.Avatar;
import simulator.sensors.SensorReading;

import java.util.ArrayDeque;
import java.util.Deque;

public class HistoryMemory implements Memory {
    private final int capacity;
    private final Deque<double[]> recentDeltas = new ArrayDeque<>();

    public HistoryMemory(int capacity) {
        this.capacity = capacity;
    }

    @Override
    public String getName() {
        return "History";
    }

    @Override
    public void update(Avatar self, SensorReading reading, double actualDx, double actualDy) {
        recentDeltas.addLast(new double[]{actualDx, actualDy});
        if (recentDeltas.size() > capacity) recentDeltas.removeFirst();
    }

    public boolean isStuck(double threshold) {
        if (recentDeltas.size() < capacity) return false;

        double sum_x = 0, sum_y = 0;
        for (double[] d : recentDeltas) {
            sum_x += d[0];
            sum_y += d[1];
        }

        return Math.hypot(sum_x, sum_y) < threshold;
    }

    public float[] toFloatArray() {
        float[] result = new float[recentDeltas.size() * 2];

        int i = 0;
        for (double[] d : recentDeltas) {
            result[i++] = (float) d[0];
            result[i++] = (float) d[1];
        }

        return result;
    }
}
