package simulator.sensors;


public enum HitSource {
    NONE,      // ray reached max range without hitting anything
    WALL,      // canvas boundary
    OBSTACLE,  // an Obstacle, including Collectibles
    AVATAR,    // another moving Avatar
    HOME,      // ray hit a Home
    UNCERTAIN  // weak eveidence as a fallback
}
