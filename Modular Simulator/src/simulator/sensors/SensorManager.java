package simulator.sensors;

import simulator.avatars.Avatar;

import java.util.EnumMap;
import java.util.Map;

public class SensorManager {
    private final Map<SensorCategory, Sensor> sensors = new EnumMap<>(SensorCategory.class);

    public void add(Sensor sensor) {
        SensorCategory cat = sensor.getCategory();
        if (sensors.containsKey(cat)) {
            throw new IllegalStateException(
                "Sensor category already occupied: " + cat + " (existing: "
                    + sensors.get(cat).getClass().getSimpleName()
                    + ", new: " + sensor.getClass().getSimpleName() + ")");
        }
        sensors.put(cat, sensor);
    }

    public SensorReading scan(Avatar self, Environment env) {
        Map<SensorCategory, CategoryReading> readings = new EnumMap<>(SensorCategory.class);
        for (Sensor s : sensors.values()) {
            readings.put(s.getCategory(), s.sense(self, env));
        }
        return new SensorReading(readings);
    }

    @SuppressWarnings("unchecked")
    public <T extends Sensor> T get(SensorCategory category) {
        return (T) sensors.get(category);
    }
}
