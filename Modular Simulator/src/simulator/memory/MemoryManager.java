package simulator.memory;

import simulator.avatars.Avatar;
import simulator.sensors.SensorReading;

import java.util.LinkedHashMap;
import java.util.Map;

public class MemoryManager {
    private final Map<Class<? extends Memory>, Memory> memories = new LinkedHashMap<>();

    public void add(Memory memory) {
        memories.put(memory.getClass(), memory);
    }

    public void update(Avatar self, SensorReading reading, double actualDx, double actualDy) {
        for (Memory m : memories.values()) {
            m.update(self, reading, actualDx, actualDy);
        }
    }

    @SuppressWarnings("unchecked")
    public <T extends Memory> T get(Class<T> type) {
        return (T) memories.get(type);
    }
}
