package simulator.obstacles;

import simulator.avatars.Avatar;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Objects;

public class Leaf implements Collectible {
    private final Image[] stages = new Image[5];

    private int x, y;
    private final int LEAF_W = 80;
    private final int LEAF_H = 80;

    public static final int MAX_HP = 10;

    private int hp = 10;                    // controls draw/update visibility
    private boolean fullyDelivered = false; // controls isFullyCollected (removal from list)
    private int pendingProgress = 0;

    public Leaf(int x, int y) {
        this.x = x;
        this.y = y;
        this.stages[0] = new ImageIcon(Objects.requireNonNull(getClass().getResource("/Leaf.png"))).getImage();
        this.stages[1] = new ImageIcon(Objects.requireNonNull(getClass().getResource("/LeafBitten1.png"))).getImage();
        this.stages[2] = new ImageIcon(Objects.requireNonNull(getClass().getResource("/LeafBitten2.png"))).getImage();
        this.stages[3] = new ImageIcon(Objects.requireNonNull(getClass().getResource("/LeafBitten3.png"))).getImage();
        this.stages[4] = new ImageIcon(Objects.requireNonNull(getClass().getResource("/LeafBitten4.png"))).getImage();
    }

    public void bite() {
        if (hp > 0) {
            hp--;
        }
    }


    @Override
    public boolean isFullyCollected() { return fullyDelivered && pendingProgress == 0; }

    public Image getCurrentSprite() {
        if (hp <= 0) { return null; }
        return stages[(MAX_HP - hp) / (MAX_HP / stages.length)];
    }

    @Override
    public void update(int panelWidth, int panelHeight, List<Avatar> avatars, List<Obstacle> obstacles) {
        if (isFullyCollected()) return;

        for (Avatar a : avatars) {
            if (getPlacementBounds().intersects(a.getBounds()) && !a.isCarryingItem()) {
                a.pickUp(this);
                bite();
                break;
            }
        }
    }


    @Override
    public boolean blocksAvatarMovement() {
        return false;
    }

    @Override
    public Rectangle getCollisionBounds() {
        return new Rectangle(x, y, LEAF_W, LEAF_H);
    }

    @Override
    public Rectangle getPlacementBounds() {
        return new Rectangle(x, y, LEAF_W, LEAF_H);
    }

    @Override
    public void draw(Graphics g) {
        if (hp <= 0) return;
        g.drawImage(getCurrentSprite(), x, y, LEAF_W, LEAF_H, null);
    }

    @Override
    public void drawPreview(Graphics2D g2d, boolean valid) {
        g2d.setColor(valid ? new Color(0, 255, 0, 60) : new Color(255, 0, 0, 60));
        g2d.fillRect(x, y, LEAF_W, LEAF_H);
        g2d.setColor(valid ? new Color(0, 255, 0, 180) : new Color(255, 0, 0, 180));
        g2d.drawRect(x, y, LEAF_W, LEAF_H);
    }

    @Override
    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }

    @Override
    public int getWidth() { return this.LEAF_W; }

    @Override
    public int getHeight() { return this.LEAF_H; }


    // <-------------- Send progress points to Home -------------->
    @Override
    public void markDelivered() {
        pendingProgress = 1;
        if (hp <= 0) fullyDelivered = true;
    }

    @Override
    public int consumeProgress() {
        int p = pendingProgress;
        pendingProgress = 0;
        return p;
    }
}
