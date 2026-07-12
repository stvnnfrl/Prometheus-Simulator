package simulator.sensors;

public class SensorReading {
    int lidarMaxRange;
    float[][] lidarDirections;
    HitSource[] lidarSources;
    float[] lidarData;

    float[] touchData;

    float[] soundData;

    public SensorReading(int maxRange, float[][] lidarDirections, HitSource[] lidarSources, float[] lidarData,
                         float[] touch,
                         float[] sound)
    {
        this.lidarMaxRange = maxRange;
        this.lidarDirections = lidarDirections;
        this.lidarSources = lidarSources;
        this. lidarData = lidarData;

        this.touchData = touch;

        this.soundData = sound;
    }


    public int totalSize() {
        return lidarData.length + touchData.length + soundData.length;
    }

    public float[] toVector() {
        float[] result = new float[totalSize()];
        int i = 0;

        for (float v : lidarData) result[i++] = v;
        for (float v : touchData) result[i++] = v;
        for (float v : soundData) result[i++] = v;

        return result;
    }


    // <--------------------- Getters ------------------------->
    public int getLidarMaxRange() { return lidarMaxRange; }
    public float[][] getLidarDirections() { return lidarDirections; }
    public float[] getLidarData() { return lidarData; }
    public HitSource[] getLidarSources() { return lidarSources; }

    public float[] getSoundData() { return soundData; }

    public float[] getTouchData() { return touchData; }
}