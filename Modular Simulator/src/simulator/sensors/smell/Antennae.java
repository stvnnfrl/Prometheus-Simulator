package simulator.sensors.smell;

import simulator.avatars.Avatar;
import simulator.pheromone.PheromoneType;
import simulator.sensors.CategoryReading;
import simulator.sensors.Environment;
import simulator.sensors.Sensor;
import simulator.sensors.SensorCategory;

import java.util.EnumMap;
import java.util.Map;

public class Antennae implements Sensor {
    public static final int ANGLE_COUNT = 3;
    private static final int LEFT = 0, CENTER = 1, RIGHT = 2;
    private static final double ANTENNAE_SPREAD = Math.toRadians(50);

    // The antennae are placed near the edges of the Ant. That value represents a distance from the center (in px).
    private final double antennaDistance;

    public Antennae() {
        this.antennaDistance = 12;
    }

    public Antennae(double antennaDistance) { this.antennaDistance = antennaDistance; }

    @Override
    public SensorCategory getCategory() { return SensorCategory.SMELL; }

    @Override
    public CategoryReading sense(Avatar self, Environment env) {
        int cx = self.getX() + self.getRadius();
        int cy = self.getY() + self.getRadius();
        double facingAngle = self.getFacingAngle();
        double[] angleOffsets = {-ANTENNAE_SPREAD / 2, 0, ANTENNAE_SPREAD / 2};

        Map<PheromoneType, float[]> byType = new EnumMap<>(PheromoneType.class);

        for (PheromoneType type : PheromoneType.values()) {
            float[] vals = new float[ANGLE_COUNT];
            for (int a = 0; a < ANGLE_COUNT; a++) {
                double angle = facingAngle + angleOffsets[a];
                double px = cx + Math.cos(angle) * antennaDistance;
                double py = cy + Math.sin(angle) * antennaDistance;
                vals[a] = (float) env.samplePheromone(type, px, py);
            }
            byType.put(type, vals);
        }

        return new SmellReading(byType, ANGLE_COUNT);
    }


    public static double angleOffsetFor(int angleIndex) {
        return switch (angleIndex) {
            case LEFT -> -ANTENNAE_SPREAD / 2;
            case RIGHT -> ANTENNAE_SPREAD / 2;
            default -> 0.0;
        };
    }
}
