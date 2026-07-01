package simulator.movement;

import simulator.avatars.Avatar;
import simulator.memory.MemoryManager;
import simulator.sensors.SensorReading;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public class UserInputStrategy implements MovementStrategy {
    private final Set<Integer> keysPressed = new HashSet<>();

    public void keyPressed(int keyCode) {
        keysPressed.add(keyCode);
    }

    public void keyReleased(int keyCode) {
        keysPressed.remove(keyCode);
    }

    @Override
    public Point computeDelta(Avatar avatar, SensorReading reading, MemoryManager memoryManager, Random rng) {
        int speed = 6;
        int dx = 0, dy = 0;
        if (keysPressed.contains(KeyEvent.VK_W)) dy -= speed;
        if (keysPressed.contains(KeyEvent.VK_A)) dx -= speed;
        if (keysPressed.contains(KeyEvent.VK_S)) dy += speed;
        if (keysPressed.contains(KeyEvent.VK_D)) dx += speed;
        return new Point(dx, dy);
    }
}
