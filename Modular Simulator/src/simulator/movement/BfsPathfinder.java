package simulator.movement;

import simulator.memory.SpatialMemory;

import java.util.*;

/**
 * BFS is used to find a FREE cell when the Avatar walks onto a BLOCKED cell.
 */

public class BfsPathfinder {
    public record Node(int gx, int gy, Node parent) {}

    public static List<Node> findRecoveryPath(SpatialMemory spatial, int startGx, int startGy, int maxRadius, int avatarRadius) {
        double startCx = (startGx + 0.5) * spatial.getCellSize();
        double startCy = (startGy + 0.5) * spatial.getCellSize();

        if (spatial.isSafeToOccupyFootprint(startCx, startCy, avatarRadius)) {
            return Collections.emptyList(); // already safe, no movement needed
        }

        Deque<Node> queue = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();

        int[][] neighbors = {
            {1,0},{-1,0},{0,1},{0,-1},
            {1,1},{1,-1},{-1,1},{-1,-1}
        };

        Node start = new Node(startGx, startGy, null);
        queue.add(start);
        visited.add(SpatialMemory.cellKey(startGx, startGy));

        while (!queue.isEmpty()) {
            Node current = queue.poll();

            double cx = (current.gx() + 0.5) * spatial.getCellSize();
            double cy = (current.gy() + 0.5) * spatial.getCellSize();

            if (spatial.isSafeToOccupyFootprint(cx, cy, avatarRadius)) {
                LinkedList<Node> path = new LinkedList<>();

                for (Node n = current; n != null; n = n.parent()) {
                    path.addFirst(n);
                }

                if (!path.isEmpty()) {
                    path.removeFirst();
                }

                return path;
            }

            for (int[] d : neighbors) {
                int nx = current.gx + d[0];
                int ny = current.gy + d[1];

                if (Math.abs(nx - startGx) > maxRadius || Math.abs(ny - startGy) > maxRadius) continue;

                long k = SpatialMemory.cellKey(nx, ny);
                if (visited.contains(k)) continue;

                if (!spatial.isTraversableForRecovery(nx, ny)) continue;

                visited.add(k);
                queue.add(new Node(nx, ny, current));
            }
        }

        return Collections.emptyList(); // Completely boxed in within the max radius
    }
}
