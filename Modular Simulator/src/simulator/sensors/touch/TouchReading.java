package simulator.sensors.touch;


import simulator.sensors.CategoryReading;

public record TouchReading(
    boolean inHome,
    boolean touchingObstacle,
    boolean touchingAvatar,
    boolean touchingBattery,
    boolean touchingLeaf,
    boolean touchingCrate
) implements CategoryReading {

    public static final TouchReading EMPTY =
        new TouchReading(false, false, false, false, false, false);

    @Override
    public float[] toVector() {
        return new float[] {
            booleanToFloat(inHome), booleanToFloat(touchingObstacle), booleanToFloat(touchingAvatar),
            booleanToFloat(touchingBattery), booleanToFloat(touchingLeaf), booleanToFloat(touchingCrate)
        };
    }

    private static float booleanToFloat(boolean v) { return v ? 1f : 0f; }
}
