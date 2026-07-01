package simulator.movement;

import simulator.memory.SpatialMemory;
import simulator.memory.SpatialMemory.CellState;

import java.util.*;

public class AStarPathfinder {
    public static List<int[]> findPath(SpatialMemory spatial, int startGx, int startGy, int goalGx, int goalGy) {
        record Node(int grid_x, int grid_y, double g, double f, Node parent) {}

        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::f));
        Map<Long, Double> best_g_cost = new HashMap<>();

        Node start = new Node(startGx, startGy, 0, heuristic(startGx, startGy, goalGx, goalGy), null);
        open.add(start);
        best_g_cost.put(key(startGx, startGy), 0.0);

        int[][] neighbors = {{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};

        Node goalNode = null;
        int iterations = 0;
        int maxIterations = 2000; // safety cap

        while (!open.isEmpty() && iterations < maxIterations) {
            Node current = open.poll();
            iterations++;

            if (current.grid_x == goalGx && current.grid_y == goalGy) {
                goalNode = current;
                break;
            }

            for (int[] d : neighbors) {
                int nx = current.grid_x + d[0];
                int ny = current.grid_y + d[1];

                // only traverse FREE or UNKNOWN cells
                CellState state = spatial.getState(nx, ny);
                if (state == CellState.BLOCKED) continue;

                double moveCost = Math.sqrt(d[0] * d[0] + d[1] * d[1]);
                double unknownPenalty = (state == CellState.UNKNOWN) ? 0.5 : 0.0;
                double new_g_cost = current.g + moveCost + unknownPenalty;

                long k = key(nx, ny);
                if (best_g_cost.containsKey(k) && best_g_cost.get(k) <= new_g_cost) continue;

                best_g_cost.put(k, new_g_cost);
                double f = new_g_cost + heuristic(nx, ny, goalGx, goalGy);
                open.add(new Node(nx, ny, new_g_cost, f, current));
            }
        }

        if (goalNode == null) return Collections.emptyList();

        LinkedList<int[]> path = new LinkedList<>();
        for (Node n = goalNode; n != null; n = n.parent()) {
            path.addFirst(new int[]{n.grid_x, n.grid_y});
        }
        return path;
    }

    private static double heuristic(int gx, int gy, int goalGx, int goalGy) {
        return Math.hypot(goalGx - gx, goalGy - gy);
    }

    private static long key(int gx, int gy) {
        return (((long) gx) << 32) ^ (gy & 0xffffffffL);
    }
}