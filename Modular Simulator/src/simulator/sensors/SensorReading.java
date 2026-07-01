package simulator.sensors;

public class SensorReading {
    int lidarMaxRange;
    float[][] lidarDirections;
    float[] lidarData;

    float[] touchData;

    float[] soundData;

    public SensorReading(int maxRange, float[][] lidarDirections, float[] lidar, float[] touch, float[] sound) {
        this.lidarMaxRange = maxRange;
        this.lidarDirections = lidarDirections;
        this.lidarData = lidar;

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

    public float[] getSoundData() { return soundData; }

    public void setTouchData(float[] touchData) { this.touchData = touchData; }
}