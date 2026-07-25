package simulator.sensors;

import simulator.avatars.Avatar;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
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

        List<float[][]> dirChunks = new ArrayList<>();
        List<HitSource[]> sourceChunks = new ArrayList<>();
        List<float[]> distChunks = new ArrayList<>();
        int maxRange = 0;
        int totalRays = 0;

        for (Sensor s : sensors.values()) {
            if (!(s instanceof RaycastSensor rs)) continue;

            float[][] dirs = rs.getLastDirections();
            HitSource[] srcs = rs.getLastSources();
            float[] dists = readings.get(s.getName());

            if (dirs == null || srcs == null || dists == null) continue;

            dirChunks.add(dirs);
            sourceChunks.add(srcs);
            distChunks.add(dists);
            totalRays += dirs.length;
            maxRange = Math.max(maxRange, rs.getMaxRange());
        }

        float[][] rayDirections = new float[totalRays][];
        HitSource[] raySources = new HitSource[totalRays];
        float[] rayData = new float[totalRays];

        int idx = 0;
        for (int c = 0; c < distChunks.size(); c++) {
            float[][] dirs = dirChunks.get(c);
            HitSource[] srcs = sourceChunks.get(c);
            float[] dists = distChunks.get(c);

            for (int i = 0; i < dirs.length; i++) {
                rayDirections[idx] = dirs[i];
                raySources[idx] = srcs[i];
                rayData[idx] = dists[i];
                idx++;
            }
        }

        return new SensorReading(
            maxRange, rayDirections, raySources, rayData,

            readings.getOrDefault("Touch", new float[0]),
            readings.getOrDefault("Sound", new float[0]),
            readings.getOrDefault("Antenna", new float[0])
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
