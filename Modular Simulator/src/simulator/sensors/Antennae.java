package simulator.sensors;

import simulator.avatars.Avatar;
import simulator.pheromone.PheromoneType;

public class Antennae implements Sensor {
    public static final int ANGLE_COUNT = 3;
    private static final int LEFT = 0, CENTER = 1, RIGHT = 2;
    private static final double ANTENNAE_SPREAD = Math.toRadians(50);

    // The antennae are placed near the edges of the Ant. That value represents a distance from the center (in px).
    private final double antennaDistance;

    public Antennae() {
        this.antennaDistance = 12;
    }

    public Antennae(double antennaDistance) {
        this.antennaDistance = antennaDistance;
    }

    @Override
    public String getName() { return "Antenna"; }

    @Override
    public int getOutputSize() { return ANGLE_COUNT * PheromoneType.values().length; }

    @Override
    public float[] sense(Avatar self, Environment env) {
        float[] out = new float[getOutputSize()];

        int cx = self.getX() + self.getRadius();
        int cy = self.getY() + self.getRadius();
        double facingAngle = self.getFacingAngle();
        double[] angleOffsets = {-ANTENNAE_SPREAD / 2, 0, ANTENNAE_SPREAD / 2};

        PheromoneType[] types = PheromoneType.values();
        for (int t = 0; t < types.length; t++) {
            for (int a = 0; a < ANGLE_COUNT; a++) {
                double angle = facingAngle + angleOffsets[a];
                double antennaPosX = cx + Math.cos(angle) * antennaDistance;
                double antennaPosY = cy + Math.sin(angle) * antennaDistance;
                out[t * ANGLE_COUNT + a] = (float) env.samplePheromone(types[t], antennaPosX, antennaPosY);
            }
        }

        return out;
    }


    // <---------------------- Extra helper methods used in other files ------------------->
    public static float getReading(float[] antennaData, PheromoneType type, int angleIndex) {
        return antennaData[type.ordinal() * ANGLE_COUNT + angleIndex];
    }

    public static double angleOffsetFor(int angleIndex) {
        return switch (angleIndex) {
            case LEFT -> -ANTENNAE_SPREAD / 2;
            case RIGHT -> ANTENNAE_SPREAD / 2;
            default -> 0.0;
        };
    }
}
