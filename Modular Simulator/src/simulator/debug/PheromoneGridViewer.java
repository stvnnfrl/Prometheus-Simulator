package simulator.debug;

import simulator.avatars.Avatar;
import simulator.obstacles.Home;
import simulator.obstacles.Obstacle;
import simulator.pheromone.PheromoneGrid;
import simulator.pheromone.PheromoneType;

import javax.swing.*;
import java.awt.*;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Debug viewer for PheromoneGrid: one tab per PheromoneType, cell concentration
 * rendered as alpha over a fixed base color. Home's outline and avatar
 * positions are drawn as a spatial reference frame.
 */
public class PheromoneGridViewer extends JFrame {
    private final Map<PheromoneType, FieldPanel> panels = new EnumMap<>(PheromoneType.class);

    public PheromoneGridViewer(PheromoneGrid pheromoneGrid, List<Obstacle> obstacles, List<Avatar> avatars,
                               int canvasWidth, int canvasHeight) {
        super("Pheromone Grid Debugger");

        setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
        setSize(canvasWidth + 16, canvasHeight + 60);
        setLocationByPlatform(true);

        JTabbedPane tabs = new JTabbedPane();
        for (PheromoneType type : PheromoneType.values()) {
            FieldPanel panel = new FieldPanel(type, pheromoneGrid, obstacles, avatars, canvasWidth, canvasHeight);
            panels.put(type, panel);
            tabs.addTab(type.name(), panel);
        }

        setContentPane(tabs);
    }

    public void refresh() {
        for (FieldPanel panel : panels.values()) panel.repaint();
    }

    // <---------------- Panel for each pheromone type ------------------>
    private static class FieldPanel extends JPanel {
        private final PheromoneType type;
        private final PheromoneGrid pheromoneGrid;
        private final List<Obstacle> obstacles;
        private final List<Avatar> avatars;
        private final int cellSize;

        private static final Color BASE_COLOR_HOME = new Color(255, 193, 7);
        private static final Color BASE_COLOR_LEAF = new Color(0, 191, 165);
        private static final Color BASE_COLOR_CRATE = new Color(216, 27, 176);
        private static final Color HOME_OUTLINE_COLOR = new Color(255, 255, 255, 160);
        private static final Color AVATAR_COLOR = Color.WHITE;


        private final Color[] alphaCache = new Color[256];

        FieldPanel(PheromoneType type, PheromoneGrid pheromoneGrid, List<Obstacle> obstacles, List<Avatar> avatars,
                   int canvasWidth, int canvasHeight) {
            this.type = type;
            this.pheromoneGrid = pheromoneGrid;
            this.obstacles = obstacles;
            this.avatars = avatars;
            this.cellSize = pheromoneGrid.getCellSize();

            Color base = baseColorFor(type);
            for (int a = 0; a < 256; a++) {
                alphaCache[a] = new Color(base.getRed(), base.getGreen(), base.getBlue(), a);
            }

            setPreferredSize(new Dimension(canvasWidth, canvasHeight));
            setBackground(Color.DARK_GRAY);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);

            Graphics2D g2 = (Graphics2D) g.create();

            for (Map.Entry<Long, Double> e : pheromoneGrid.getLayerSnapshot(type).entrySet()) {
                long key = e.getKey();
                int gx = (int) (key >> 32);
                int gy = (int) key;

                double ratio = Math.max(0.0, Math.min(1.0, e.getValue() / type.maxConcentration));
                int alpha = (int) Math.round(220 * Math.sqrt(ratio)); // sqrt boosts faint cells' visibility

                g2.setColor(alphaCache[alpha]);
                g2.fillRect(gx * cellSize, gy * cellSize, cellSize, cellSize);
            }

            // Grid lines, same real-pixel frame as GamePanel
            g2.setColor(new Color(255, 255, 255, 25));
            for (int x = 0; x < getWidth(); x += cellSize) g2.drawLine(x, 0, x, getHeight());
            for (int y = 0; y < getHeight(); y += cellSize) g2.drawLine(0, y, getWidth(), y);

            // Home outline, as a spatial reference frame
            g2.setColor(HOME_OUTLINE_COLOR);
            for (Obstacle o : obstacles) {
                if (o instanceof Home) {
                    Rectangle b = o.getPlacementBounds();
                    g2.drawRect(b.x, b.y, b.width, b.height);
                }
            }

            // Avatars' real on-screen positions/sizes, same technique as SpatialMemoryViewer
            g2.setColor(AVATAR_COLOR);
            for (Avatar a : avatars) {
                int r = a.getRadius();
                g2.fillOval(a.getX() + r - 2, a.getY() + r - 2, 4, 4);
            }

            g2.setColor(Color.LIGHT_GRAY);
            g2.drawString(type.name() + "  (max=" + (int) type.maxConcentration + ")", 8, 14);

            g2.dispose();
        }

        private static Color baseColorFor(PheromoneType type) {
            return switch (type) {
                case HOME_TRAIL -> BASE_COLOR_HOME;
                case LEAF_TRAIL -> BASE_COLOR_LEAF;
                case CRATE_HELP -> BASE_COLOR_CRATE;
            };
        }
    }
}