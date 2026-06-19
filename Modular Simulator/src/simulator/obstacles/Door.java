package simulator.obstacles;

import simulator.avatars.Avatar;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.util.List;


public class Door implements Obstacle {
    // The pivot of the door can be on any corner of the doorframe region (square)
    private enum PivotCorner { TOP_LEFT, BOTTOM_LEFT, BOTTOM_RIGHT, TOP_RIGHT }

    public void rotatePivot() {
        switch (pivot) {
            case TOP_LEFT -> pivot = PivotCorner.BOTTOM_LEFT;
            case BOTTOM_LEFT -> pivot = PivotCorner.BOTTOM_RIGHT;
            case BOTTOM_RIGHT -> pivot = PivotCorner.TOP_RIGHT;
            case TOP_RIGHT -> pivot = PivotCorner.TOP_LEFT;
        }
    }

    private int[] getPivotPoint() {
        return switch (pivot) {
            case TOP_LEFT     -> new int[]{x, y};
            case BOTTOM_LEFT  -> new int[]{x, y + 80};
            case BOTTOM_RIGHT -> new int[]{x + 80, y + 80};
            case TOP_RIGHT    -> new int[]{x + 80, y};
        };
    }


    // The 80x80 box is just the doorframe region
    private int x, y;
    protected final Color color;

    private PivotCorner pivot = PivotCorner.TOP_LEFT;

    private double openAngle = 0; // 0 = closed, 90 = open
    private static final int DOOR_THICKNESS = 20;
    private static final int DOORFRAME_REGION = 80;

    private boolean isOpen = false;

    public Door(int x, int y, Color color) {
        this.x = x; this.y = y;
        this.color = color;
    }

    public Color getColor() {
        return this.color;
    }

    @Override
    public void update(int panelWidth, int panelHeight, List<Avatar> avatars, List<Obstacle> obstacles) {
        if (isOpen && openAngle > -90) openAngle -= 3;
        if (!isOpen && openAngle < 0) openAngle += 3;
    }

    @Override
    public Rectangle getCollisionBounds() {
        // The avatars should not be able to squeeze through the door while it is opening.
        if (isOpen && openAngle == -90) return getOpenBounds();
        if (!isOpen && openAngle == 0) return getClosedBounds();
        return getPlacementBounds(); // animating — block entire sweep
    }

    @Override
    public Rectangle getPlacementBounds() {
        return getClosedBounds().union(getOpenBounds());
    }

    @Override
    public void draw(Graphics g) {
        Graphics2D g2d = (Graphics2D) g;
        AffineTransform old = g2d.getTransform();

        int[] p = getPivotPoint();
        g2d.rotate(Math.toRadians(openAngle), p[0], p[1]);
        g2d.setColor(color);

        switch (pivot) {
            case TOP_LEFT     -> g2d.fillRect(x, y, DOOR_THICKNESS, DOORFRAME_REGION);
            case BOTTOM_LEFT  -> g2d.fillRect(x, y + DOORFRAME_REGION - DOOR_THICKNESS, DOORFRAME_REGION, DOOR_THICKNESS);
            case BOTTOM_RIGHT -> g2d.fillRect(x + DOORFRAME_REGION - DOOR_THICKNESS, y, DOOR_THICKNESS, DOORFRAME_REGION);
            case TOP_RIGHT    -> g2d.fillRect(x, y, DOORFRAME_REGION, DOOR_THICKNESS);
        }

        g2d.setTransform(old);
    }

    @Override
    public void drawPreview(Graphics2D g2d, boolean valid) {
        Color fill = valid ? new Color(0, 255, 0, 60) : new Color(255, 0, 0, 60);
        Color outline = valid ? new Color(0, 255, 0, 120) : new Color(255, 0, 0, 120);
        Color plank = valid ? new Color(0, 180, 0, 180) : new Color(180, 0, 0, 180);

        Rectangle hull = getPlacementBounds();

        g2d.setColor(fill);
        g2d.fillRect(hull.x, hull.y, hull.width, hull.height);
        g2d.setColor(outline);
        g2d.drawRect(hull.x, hull.y, hull.width, hull.height);

        // Current plank on top
        g2d.setColor(plank);
        Rectangle current = getClosedBounds();
        g2d.fillRect(current.x, current.y, current.width, current.height);
    }


    @Override
    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }


    // <------------------- Door interaction methods ----------------->
    public void open() {
        isOpen = true;
    }

    public void close() {
        isOpen = false;
    }

    public boolean isOpen() {
        return this.isOpen;
    }

    // <------------------- Helpers -------------------------->

    private Rectangle getOpenBounds() {
        return switch (pivot) {
            case TOP_LEFT -> new Rectangle(x, y - DOOR_THICKNESS, DOORFRAME_REGION, DOOR_THICKNESS);
            case BOTTOM_LEFT -> new Rectangle(x - DOOR_THICKNESS, y, DOOR_THICKNESS, DOORFRAME_REGION);
            case BOTTOM_RIGHT -> new Rectangle(x, y + DOORFRAME_REGION, DOORFRAME_REGION, DOOR_THICKNESS);
            case TOP_RIGHT -> new Rectangle(x + DOORFRAME_REGION, y, DOOR_THICKNESS, DOORFRAME_REGION);
        };
    }

    private Rectangle getClosedBounds() {
        return switch (pivot) {
            case TOP_LEFT -> new Rectangle(x, y, DOOR_THICKNESS, DOORFRAME_REGION);
            case BOTTOM_LEFT -> new Rectangle(x, y + DOORFRAME_REGION - DOOR_THICKNESS, DOORFRAME_REGION, DOOR_THICKNESS);
            case BOTTOM_RIGHT -> new Rectangle(x + DOORFRAME_REGION - DOOR_THICKNESS, y, DOOR_THICKNESS, DOORFRAME_REGION);
            case TOP_RIGHT -> new Rectangle(x, y, DOORFRAME_REGION, DOOR_THICKNESS);
        };
    }
}
