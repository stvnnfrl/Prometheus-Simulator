package simulator.sensors;

import simulator.avatars.Avatar;

import java.util.LinkedHashMap;
import java.util.Map;

public class SensorManager {
    private final Map<Class<? extends Sensor>, Sensor> sensors = new LinkedHashMap<>();
    private final Map<String, float[]> readings = new LinkedHashMap<>();

    public void add(Sensor sensor) {
        sensors.put(sensor.getClass(), sensor);
    }

    public SensorReading scan(Avatar self, Environment env) {
        readings.clear();
        for (Sensor s : sensors.values()) {
            readings.put(s.getName(), s.sense(self, env));
        }

        LiDARSensor lidar = (LiDARSensor) sensors.get(LiDARSensor.class);

        return new SensorReading(
            lidar != null ? lidar.getMaxRange() : 0,
            lidar != null ? lidar.getDirections() : new float[0][0],
            lidar != null ? lidar.getLastSources() : new HitSource[0],
            readings.getOrDefault("LiDAR", new float[0]),

            readings.getOrDefault("Touch", new float[0]),

            readings.getOrDefault("Sound", new float[0])
        );
    }

    @SuppressWarnings("unchecked")
    public <T extends Sensor> T get(Class<T> type) {
        return (T) sensors.get(type);
    }

    public float[] getRaw(String sensorName) {
        return readings.getOrDefault(sensorName, new float[0]);
    }
}
