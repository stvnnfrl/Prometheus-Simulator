package simulator.sensors.sight;

import simulator.sensors.CategoryReading;

public record RaycastReading(float[][] directions, HitSource[] sources, float[] distances, int maxRange) implements CategoryReading {

    public static final RaycastReading EMPTY = new RaycastReading(new float[0][], new HitSource[0], new float[0], 0);

    @Override public float[] toVector() { return distances; }
}
