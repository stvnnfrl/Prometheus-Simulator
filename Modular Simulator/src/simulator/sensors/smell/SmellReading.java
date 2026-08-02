package simulator.sensors.smell;

import simulator.pheromone.PheromoneType;
import simulator.sensors.CategoryReading;

import java.util.Map;

public record SmellReading(Map<PheromoneType, float[]> byType, int anglesPerType) implements CategoryReading {

    public static final SmellReading EMPTY = new SmellReading(Map.of(), 0);

    public float at(PheromoneType type, int angleIndex) {
        float[] v = byType.get(type);
        return v == null ? 0f : v[angleIndex];
    }

    @Override
    public float[] toVector() {
        PheromoneType[] types = PheromoneType.values();
        float[] result = new float[types.length * anglesPerType];
        int i = 0;
        for (PheromoneType t : types) {
            float[] v = byType.get(t);
            for (int a = 0; a < anglesPerType; a++) {
                result[i++] = (v == null) ? 0f : v[a];
            }
        }
        return result;
    }
}
