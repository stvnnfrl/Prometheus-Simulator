package simulator.sensors.sight;


public enum HitSource {
    NONE,      // ray reached max range without hitting anything
    WALL,      // canvas boundary
    OBSTACLE,
    AVATAR,
    HOME,
    CRATE,
    UNCERTAIN  // weak eveidence as a fallback
}
