package simulator.pheromone;

import java.util.*;

public class PheromoneGrid {
    /**
     * Reaction-diffusion field: ∂P/∂t = D∇²P − λP + S(x,y), discretized per tick.
     *
     * - D∇²P (diffusion): each active cell pushes D·P to each of its 4 orthogonal
     *   neighbors and retains the rest. Summing all contributions a given cell
     *   receives (from itself + its 4 neighbors) reduces to P + D·[sum(neighbors) − 4P]
     *   pushing from active cells keeps this sparse-map friendly instead of scanning the whole plane.
     *
     *   STABILITY: diffusionRate (D) must stay ≤ 0.25 per PheromoneType.
     *   The von Neumann bound says that r = D * Δt / h^2. This scheme is only stable for r <= 1/4.
     *   For Δt = 1 and h = 1, r = D, so D needs to be below 0.25
     *   Above that, concentration oscillates/goes negative instead of smoothing out.
     */
    private final int cellSize;
    private final Map<PheromoneType, Map<Long, Double>> layers = new EnumMap<>(PheromoneType.class);
    private static final double MIN_CONCENTRATION = 0.01;
    private static final int[][] NEIGHBOR_OFFSETS = {{1,0},{-1,0},{0,1},{0,-1}};

    public PheromoneGrid(int cellSize) {
        this.cellSize = cellSize;
        for (PheromoneType t : PheromoneType.values()) layers.put(t, new HashMap<>());
    }

    public void deposit(PheromoneType type, double worldX, double worldY, double amount) {
        long k = cellKey(toGridX(worldX), toGridY(worldY));
        Map<Long, Double> layer = layers.get(type);
        layer.put(k, Math.min(type.maxConcentration, layer.getOrDefault(k, 0.0) + amount));
    }

    public double sample(PheromoneType type, double worldX, double worldY) {
        return layers.get(type).getOrDefault(cellKey(toGridX(worldX), toGridY(worldY)), 0.0);
    }

    /**
     * Advances every layer by one tick: diffuse, then decay, then prune
     * negligible cells. Called once per tick by GameModel — NOT per-avatar,
     * or N avatars would step the field N times per tick.
     */
    public void diffuseAndDecayAll() {
        for (PheromoneType type : PheromoneType.values()) {
            layers.put(type, diffuseAndDecay(layers.get(type), type));
        }
    }

    private Map<Long, Double> diffuseAndDecay(Map<Long, Double> current, PheromoneType type) {
        if (current.isEmpty()) return current;

        double D = type.diffusionRate;
        double lambda = type.evaporationRate;
        Map<Long, Double> next = new HashMap<>();

        for (Map.Entry<Long, Double> e : current.entrySet()) {
            long key = e.getKey();
            double p = e.getValue();
            int gx = (int) (key >> 32);
            int gy = (int) key;

            double outflowPerNeighbor = D * p;
            next.merge(key, p - 4 * outflowPerNeighbor, Double::sum);

            for (int[] offset : NEIGHBOR_OFFSETS) {
                next.merge(cellKey(gx + offset[0], gy + offset[1]), outflowPerNeighbor, Double::sum);
            }
        }

        next.entrySet().removeIf(e -> {
            double decayed = e.getValue() * (1 - lambda);
            if (decayed < MIN_CONCENTRATION) return true;
            e.setValue(Math.min(type.maxConcentration, decayed));
            return false;
        });

        return next;
    }

    public int getCellSize() { return cellSize; }

    private long cellKey(int gx, int gy) { return (((long) gx) << 32) ^ (gy & 0xffffffffL); }
    private int toGridX(double x) { return (int) Math.floor(x / cellSize); }
    private int toGridY(double y) { return (int) Math.floor(y / cellSize); }


    // <----------------------- Testing -------------------------->
    public Map<Long, Double> getLayerSnapshot(PheromoneType type) {
        return Map.copyOf(layers.get(type));
    }

    public void clearAll() {
        for (Map<Long, Double> layer : layers.values()) {
            layer.clear();
        }
    }
}
