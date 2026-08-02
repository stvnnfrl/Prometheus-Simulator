package simulator.sensors;

import simulator.sensors.mechanoreception.MechanoReading;
import simulator.sensors.sight.RaycastReading;
import simulator.sensors.smell.SmellReading;
import simulator.sensors.touch.TouchReading;

import java.util.Map;

public class SensorReading {
    private final Map<SensorCategory, CategoryReading> readings;

    SensorReading(Map<SensorCategory, CategoryReading> readings) {
        this.readings = readings;
    }

    public RaycastReading raycast() {
        CategoryReading r = readings.get(SensorCategory.RAYCAST);
        return r != null ? (RaycastReading) r : RaycastReading.EMPTY;
    }

    public TouchReading touch() {
        CategoryReading r = readings.get(SensorCategory.TOUCH);
        return r != null ? (TouchReading) r : TouchReading.EMPTY;
    }

    public SmellReading smell() {
        CategoryReading r = readings.get(SensorCategory.SMELL);
        return r != null ? (SmellReading) r : SmellReading.EMPTY;
    }

    public MechanoReading mechano() {
        CategoryReading r = readings.get(SensorCategory.MECHANO);
        return r != null ? (MechanoReading) r : MechanoReading.EMPTY;
    }

    public float[] toVector() {
        float[] ray = raycast().toVector();
        float[] touch = touch().toVector();
        float[] smell = smell().toVector();
        float[] mechano = mechano().toVector();

        float[] result = new float[ray.length + touch.length + smell.length + mechano.length];
        int i = 0;
        for (float v : ray) result[i++] = v;
        for (float v : touch) result[i++] = v;
        for (float v : smell) result[i++] = v;
        for (float v : mechano) result[i++] = v;
        return result;
    }

    public int totalSize() {
        return raycast().toVector().length + touch().toVector().length + smell().toVector().length + mechano().toVector().length;
    }
}