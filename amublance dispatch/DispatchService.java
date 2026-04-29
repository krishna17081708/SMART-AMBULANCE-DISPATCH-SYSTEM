import java.util.*;

/**
 * DispatchService.java
 * ─────────────────────────────────────────────────────────────
 * Core DSA engine of the Smart Ambulance Dispatch System.
 *
 * Data Structures
 * ───────────────
 *  1. PriorityQueue<Emergency>  — Max-Heap (ordered by TSI, highest first)
 *  2. Queue<Emergency>          — FIFO waiting queue (when all ambulances busy)
 *  3. ArrayList<Ambulance>      — Fleet of 4 ambulance units
 *  4. int[][] adjacencyMatrix   — Weighted city graph (6 nodes)
 *  5. ArrayList<Emergency>      — Full dispatch history (for statistics)
 *
 * Algorithms
 * ──────────
 *  • Max-Heap  — Java PriorityQueue with Emergency.compareTo() [O(log n)]
 *  • Dijkstra  — Shortest path with full predecessor array reconstruction
 *
 * City Graph — 6 nodes
 * ─────────────────────
 *  Node 0 = Hospital
 *  Node 1 = Zone A (Outskirts)
 *  Node 2 = Zone B (Suburban)
 *  Node 3 = Zone C (City Centre)
 *  Node 4 = Zone D (Industrial)
 *  Node 5 = Zone E (Market/Festival)
 *
 *  Edges (bidirectional, km):
 *    Hospital ↔ A : 4     Hospital ↔ B : 7     Hospital ↔ D : 6
 *    A ↔ B : 2            A ↔ C : 5
 *    B ↔ C : 3            B ↔ D : 4
 *    C ↔ E : 8
 *    D ↔ E : 5
 * ─────────────────────────────────────────────────────────────
 */
public class DispatchService {

    // ── Constants ────────────────────────────────────────────────
    public  static final int FLEET_SIZE = 4;
    private static final int N          = 6;     // number of graph nodes
    public  static final int INF        = Integer.MAX_VALUE / 2;

    // Node names (index 0–5)
    private static final String[] NODE_NAMES =
        {"Hospital", "Zone A", "Zone B", "Zone C", "Zone D", "Zone E"};

    // Adjacency matrix — symmetric, undirected, weighted
    private static final int[][] GRAPH = {
        //  Hosp   A    B    C    D    E
        {   0,   4,   7, INF,   6, INF },  // Hospital
        {   4,   0,   2,   5, INF, INF },  // Zone A
        {   7,   2,   0,   3,   4, INF },  // Zone B
        { INF,   5,   3,   0, INF,   8 },  // Zone C
        {   6, INF,   4, INF,   0,   5 },  // Zone D
        { INF, INF, INF,   8,   5,   0 },  // Zone E
    };

    // ── Core data structures ─────────────────────────────────────
    private PriorityQueue<Emergency> emergencyHeap;  // Max-Heap by TSI
    private Queue<Emergency>         waitingQueue;   // overflow FIFO queue
    private List<Ambulance>          fleet;
    private List<String>             activityLog;
    private List<Emergency>          dispatchHistory; // all dispatched emergencies

    // Zone call counters [A=0, B=1, C=2, D=3, E=4]
    private int[] zoneCalls = new int[5];

    // Hour-of-day call counters [0–23]
    private int[] hourCalls = new int[24];

    // ── Constructor ─────────────────────────────────────────────
    public DispatchService() {
        emergencyHeap   = new PriorityQueue<>();
        waitingQueue    = new LinkedList<>();
        fleet           = new ArrayList<>();
        activityLog     = new ArrayList<>();
        dispatchHistory = new ArrayList<>();

        for (int i = 1; i <= FLEET_SIZE; i++) fleet.add(new Ambulance(i));
        log("System initialised — " + FLEET_SIZE + " ambulances ready.");
    }

    // ── Register a new emergency ─────────────────────────────────
    public String registerEmergency(Emergency e) {
        emergencyHeap.add(e);
        // track zone & hour stats
        int zIdx = e.getZone().charAt(0) - 'A';
        if (zIdx >= 0 && zIdx < 5) zoneCalls[zIdx]++;
        hourCalls[e.getHour()]++;
        log("REGISTERED  " + e);
        return tryDispatch();
    }

    // ── Try to dispatch highest-priority emergency ────────────────
    public String tryDispatch() {
        if (emergencyHeap.isEmpty()) return null;

        Ambulance free = null;
        for (Ambulance a : fleet) if (a.isAvailable()) { free = a; break; }

        if (free == null) {
            Emergency top = emergencyHeap.peek();
            if (!inWaiting(top)) {
                waitingQueue.add(emergencyHeap.poll());
                String msg = "⚠ All units busy — " + top.getPatientName() + " queued.";
                log(msg); return msg;
            }
            return null;
        }

        Emergency top = emergencyHeap.poll();
        free.assign(top);
        dispatchHistory.add(top);

        // Full Dijkstra path
        int dest          = zoneToNode(top.getZone());
        DijkstraResult dr = dijkstra(0);
        String path       = reconstructPath(dr.prev, dest);
        int    km         = dr.dist[dest];

        String msg = String.format("✔ DISPATCHED %s → %s | TSI:%.2f | Route: %s (%d km)",
                free.getLabel(), top.getPatientName(), top.getTsi(), path, km);
        log(msg);
        return msg;
    }

    // ── Release ambulance ─────────────────────────────────────────
    public String releaseAmbulance(int id) {
        for (Ambulance a : fleet) {
            if (a.getId() == id && !a.isAvailable()) {
                String name = a.getCurrentJob().getPatientName();
                a.release();
                log("RELEASED  " + a.getLabel() + " — completed job for " + name);
                if (!waitingQueue.isEmpty()) {
                    emergencyHeap.add(waitingQueue.poll());
                    tryDispatch();
                }
                return a.getLabel() + " is now available.";
            }
        }
        return "Not found or already available.";
    }

    // ════════════════════════════════════════════════════════════
    //  DIJKSTRA — Full implementation with predecessor tracking
    // ════════════════════════════════════════════════════════════

    public static class DijkstraResult {
        public int[] dist;   // shortest dist from source to each node
        public int[] prev;   // predecessor array for path reconstruction
        public int   steps;  // how many relaxation steps were done
        public DijkstraResult(int[] dist, int[] prev, int steps) {
            this.dist = dist; this.prev = prev; this.steps = steps;
        }
    }

    /**
     * Dijkstra's algorithm from a given source node.
     * Uses a simple O(V²) scan (appropriate for small graphs).
     * Builds predecessor array for full path reconstruction.
     */
    public DijkstraResult dijkstra(int source) {
        int[]     dist    = new int[N];
        int[]     prev    = new int[N];     // predecessor for path reconstruction
        boolean[] visited = new boolean[N];
        int       steps   = 0;

        Arrays.fill(dist, INF);
        Arrays.fill(prev, -1);    // -1 means no predecessor
        dist[source] = 0;

        for (int iter = 0; iter < N - 1; iter++) {
            // Pick unvisited node with minimum distance
            int u = -1;
            for (int v = 0; v < N; v++)
                if (!visited[v] && (u == -1 || dist[v] < dist[u])) u = v;
            if (u == -1 || dist[u] == INF) break;
            visited[u] = true;

            // Relax all neighbours of u
            for (int v = 0; v < N; v++) {
                if (!visited[v] && GRAPH[u][v] != INF && GRAPH[u][v] != 0) {
                    int newDist = dist[u] + GRAPH[u][v];
                    if (newDist < dist[v]) {
                        dist[v] = newDist;
                        prev[v] = u;         // track predecessor
                        steps++;
                    }
                }
            }
        }
        return new DijkstraResult(dist, prev, steps);
    }

    /**
     * Reconstruct the full path from source to dest using predecessor array.
     * Returns a readable string like: "Hospital → Zone B → Zone C"
     */
    public String reconstructPath(int[] prev, int dest) {
        List<String> path = new ArrayList<>();
        for (int at = dest; at != -1; at = prev[at])
            path.add(0, NODE_NAMES[at]);
        return String.join(" → ", path);
    }

    /**
     * Full Dijkstra result for a given zone — used by UI for display.
     * Returns: dist[], prev[], path string, km, and step-by-step table data.
     */
    public String getDijkstraResult(String zone) {
        int            dest = zoneToNode(zone);
        DijkstraResult dr   = dijkstra(0);
        String         path = reconstructPath(dr.prev, dest);
        return String.format(
            "Destination : %s\nShortest Path : %s\nTotal Distance : %d km\nRelaxation Steps : %d",
            Emergency.getZoneDescription(zone), path, dr.dist[dest], dr.steps);
    }

    /**
     * Returns a table of all node distances (for Dijkstra step table in UI).
     * Each row: [NodeName, Distance, Path]
     */
    public String[][] getDijkstraTable(String zone) {
        int            dest = zoneToNode(zone);
        DijkstraResult dr   = dijkstra(0);
        String[][]     rows = new String[N][3];
        for (int i = 0; i < N; i++) {
            rows[i][0] = NODE_NAMES[i];
            rows[i][1] = dr.dist[i] == INF ? "∞" : String.valueOf(dr.dist[i]) + " km";
            rows[i][2] = i == 0 ? "Source" : reconstructPath(dr.prev, i);
        }
        return rows;
    }

    // ── Statistics ───────────────────────────────────────────────

    public double getAverageTSI() {
        if (dispatchHistory.isEmpty()) return 0;
        return dispatchHistory.stream().mapToDouble(Emergency::getTsi).average().orElse(0);
    }

    public double getMaxTSI() {
        return dispatchHistory.stream().mapToDouble(Emergency::getTsi).max().orElse(0);
    }

    public String getBusiestZone() {
        int max = 0, idx = 0;
        for (int i = 0; i < 5; i++) if (zoneCalls[i] > max) { max = zoneCalls[i]; idx = i; }
        return max == 0 ? "N/A" : String.valueOf((char)('A' + idx)) + " (" + max + " calls)";
    }

    public int getPeakHour() {
        int max = 0, idx = 0;
        for (int i = 0; i < 24; i++) if (hourCalls[i] > max) { max = hourCalls[i]; idx = i; }
        return idx;
    }

    public int getTotalDispatched()   { return dispatchHistory.size(); }
    public int getTotalRegistered()   {
        return dispatchHistory.size() + emergencyHeap.size() + waitingQueue.size();
    }
    public int[] getZoneCalls()       { return zoneCalls; }
    public int[] getHourCalls()       { return hourCalls; }

    // ── Helpers ──────────────────────────────────────────────────
    private int zoneToNode(String zone) {
        switch (zone.toUpperCase()) {
            case "A": return 1; case "B": return 2; case "C": return 3;
            case "D": return 4; case "E": return 5; default: return 1;
        }
    }

    private boolean inWaiting(Emergency e) {
        for (Emergency w : waitingQueue) if (w.getId() == e.getId()) return true;
        return false;
    }

    private void log(String msg) {
        activityLog.add(msg);
        if (activityLog.size() > 300) activityLog.remove(0);
    }

    // ── Public accessors ─────────────────────────────────────────
    public List<Ambulance>          getFleet()           { return fleet; }
    public PriorityQueue<Emergency> getHeap()            { return new PriorityQueue<>(emergencyHeap); }
    public Queue<Emergency>         getWaitingQueue()    { return waitingQueue; }
    public List<String>             getActivityLog()     { return activityLog; }
    public List<Emergency>          getDispatchHistory() { return dispatchHistory; }
    public static int[][]           getCityGraph()       { return GRAPH; }
    public static String[]          getNodeNames()       { return NODE_NAMES; }
    public static int               getINF()             { return INF; }
}
