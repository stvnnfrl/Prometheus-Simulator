package simulator.sensors;

/**
 * RaycastSensor marker interface. SensorManager merges the output of every sensor that implements it,
 * instead of hardcoding LiDAR. Add a new raycast sensor later.
 */
public interface RaycastSensor extends Sensor {
    float[][] getLastDirections();
    int getMaxRange();
    HitSource[] getLastSources();
}