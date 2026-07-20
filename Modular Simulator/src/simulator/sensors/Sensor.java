package simulator.sensors;

import simulator.avatars.Avatar;

public interface Sensor {
    String getName();
    int getOutputSize();

    /**
     * This function returns a vector of different dimensions, depending on the sensor. Those float arrays
     * will be used in RL training later. Check each sensor implementation to know the size of the returned vector,
     * or simply use getOutputSize().
     */
    float[] sense(Avatar self, Environment env);
}
