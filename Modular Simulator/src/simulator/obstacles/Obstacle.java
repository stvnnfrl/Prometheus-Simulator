package simulator.obstacles;

import simulator.avatars.Avatar;

import java.awt.*;
import java.util.List;

public interface Obstacle {
    void update(int panelWidth, int panelHeight, List<Avatar> avatars, List<Obstacle> obstacles);

    /**
     * Whether this obstacle should block avatar movement via the generic
     * collision path (RobotAgent.collides()). Most obstacles are solid (true).
     *
     * Self-resolving obstacles like Crate override this to false, since they
     * handle their own avatar interaction via push/torque physics.
     *
     * Button, Home, Leaf, Battery also override this method.
     */
    default boolean blocksAvatarMovement() { return true; }


    Rectangle getCollisionBounds();
    Rectangle getPlacementBounds();

    void draw(Graphics g);
    void drawPreview(Graphics2D g2d, boolean valid);

    void setPosition(int x, int y);

    // <----------- Sensor methods ------------>
    float rayIntersects(int origin_x, int origin_y, float direction_x, float direction_y);
}
