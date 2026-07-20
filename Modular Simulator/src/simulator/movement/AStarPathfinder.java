package simulator.movement;

import simulator.memory.SpatialMemory;

import java.util.*;


/**
 * A* is used to find a path to a frontier for exploration.
 */

public class AStarPathfinder {
    public record Node(int gx, int gy, double g, double f, Node parent) {}

    public static List<Node> findPath(SpatialMemory spatial, int startGx, int startGy, int goalGx, int goalGy) {
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::f));
        Map<Long, Double> best_g_cost = new HashMap<>();

        Node start = new Node(startGx, startGy, 0, heuristic(startGx, startGy, goalGx, goalGy), null);
        open.add(start);
        best_g_cost.put(SpatialMemory.cellKey(startGx, startGy), 0.0);

        int[][] neighbors = {
            {1,0},{-1,0},{0,1},{0,-1},
            {1,1},{1,-1},{-1,1},{-1,-1}
        };

        Node goalNode = null;

        int iterations = 0;
        int maxIterations = 1000;

        while (!open.isEmpty() && iterations < maxIterations) {
            iterations++;
            Node current = open.poll();

            if (current.gx == goalGx && current.gy == goalGy) {
                goalNode = current;
                break;
            }

            for (int[] d : neighbors) {
                int nx = current.gx + d[0];
                int ny = current.gy + d[1];

                if (!spatial.isSafeForPlanning(nx, ny)) continue;

                double new_g_cost = current.g() + Math.hypot(d[0], d[1]) + spatial.dynamicPenalty(nx, ny);
                long k = SpatialMemory.cellKey(nx, ny);

                if (best_g_cost.containsKey(k) && best_g_cost.get(k) <= new_g_cost) continue;

                best_g_cost.put(k, new_g_cost);
                double f = new_g_cost + heuristic(nx, ny, goalGx, goalGy);
                open.add(new Node(nx, ny, new_g_cost, f, current));
            }
        }

        if (goalNode == null) return Collections.emptyList();

        LinkedList<Node> path = new LinkedList<>();
        for (Node n = goalNode; n != null; n = n.parent()) {
            path.addFirst(n);
        }
        if (!path.isEmpty()) path.removeFirst();

        return path;
    }

    private static double heuristic(int gx, int gy, int goalGx, int goalGy) {
        return Math.hypot(goalGx - gx, goalGy - gy);
    }
}