package simulator.sensors;


public enum HitSource {
    NONE,     // ray reached max range without hitting anything
    WALL,     // canvas boundary
    OBSTACLE, // an Obstacle, including Collectibles
    AVATAR,    // another moving Avatar
    UNCERTAIN // a hit occurred but the source tag didn't arrive (missing/ malformed SensorReading)
              // treated as weak evidence rather than a confirmed permanent obstacle
}
