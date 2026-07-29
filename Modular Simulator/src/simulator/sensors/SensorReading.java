package simulator.sensors;

public class SensorReading {
    int rayMaxRange;
    float[][] rayDirections;
    HitSource[] raySources;
    float[] rayData;

    float[] touchData;
    float[] soundData;

    float[] pheromoneData;

    public SensorReading(int maxRange, float[][] rayDirections, HitSource[] raySources, float[] rayData,
                         float[] touch,
                         float[] sound,
                         float[] pheromone)
    {
        this.rayMaxRange = maxRange;
        this.rayDirections = rayDirections;
        this.raySources = raySources;
        this.rayData = rayData;

        this.touchData = touch;
        this.soundData = sound;

        this.pheromoneData = pheromone;
    }

    public int totalSize() {
        return rayData.length + touchData.length + soundData.length + pheromoneData.length;
    }

    public float[] toVector() {
        float[] result = new float[totalSize()];
        int i = 0;

        for (float v : rayData) result[i++] = v;
        for (float v : touchData) result[i++] = v;
        for (float v : soundData) result[i++] = v;
        for (float v : pheromoneData) result[i++] = v;

        return result;
    }

    // <--------------------- Getters ------------------------->
    public int getRayMaxRange() { return rayMaxRange; }
    public float[][] getRayDirections() { return rayDirections; }
    public float[] getRayData() { return rayData; }
    public HitSource[] getRaySources() { return raySources; }

    public float[] getSoundData() { return soundData; }

    public float[] getTouchData() { return touchData; }

    public float[] getPheromoneData() { return pheromoneData; }
}