package simulator.sensors;

public enum TouchChannel {
    IN_HOME(0),
    TOUCHING_OBSTACLE(1),
    TOUCHING_AVATAR(2),
    TOUCHING_BATTERY(3),
    TOUCHING_LEAF(4),
    TOUCHING_CRATE(5);

    private final int index;
    TouchChannel(int index) { this.index = index; }
    public int getIndex() { return index; }
}
