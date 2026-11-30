/**
 * The campus map: an undirected weighted graph stored in compressed adjacency arrays.
 * Shortest walking times are found with Dijkstra's algorithm. Full distance arrays
 * are cached per source node while a memory budget allows (the number of distinct
 * sources is small in practice). Beyond the budget, a point-to-point Dijkstra with
 * early exit is used, optionally bounded by a time limit, and its results are kept
 * in a pair cache.
 */
public class CampusGraph {

    static final int INF = Integer.MAX_VALUE;
    /** Total number of ints that the per-source distance arrays may use. */
    private static final long CACHE_BUDGET = 24_000_000L;

    private final StrMap<Integer> nodeIds = new StrMap<>(1024);
    private int nodeCount;

    // Edges collected while reading.
    private int[] edgeA = new int[1024];
    private int[] edgeB = new int[1024];
    private int[] edgeW = new int[1024];
    private int edgeCount;

    // Compressed adjacency: neighbours of v are adjTo[adjStart[v] .. adjStart[v+1]).
    private int[] adjStart;
    private int[] adjTo;
    private int[] adjW;

    private int[][] cache;
    private int maxCachedSources;
    private int cachedSources;

    /**
     * Pair cache for sources without a full array. Key: min(a,b) * nodeCount + max(a,b).
     * A value v >= 0 is the exact distance (INF if unreachable); a value v < 0 means
     * only that the distance is greater than (-v - 1).
     */
    private final LongIntMap pairCache = new LongIntMap();

    // Work space for the uncached point-to-point search.
    private int[] tempDist;
    private int[] touched;
    private final LongHeap queue = new LongHeap();

    /** Returns the id of a node, creating the node if it is new. */
    private int idOf(String name) {
        Integer id = nodeIds.get(name);
        if (id == null) {
            id = nodeCount++;
            nodeIds.put(name, id);
        }
        return id;
    }

    /** Returns the id of an existing node, or -1. */
    int find(String name) {
        Integer id = nodeIds.get(name);
        return id == null ? -1 : id;
    }

    void addEdge(String a, String b, int minutes) {
        if (edgeCount == edgeA.length) {
            edgeA = grow(edgeA);
            edgeB = grow(edgeB);
            edgeW = grow(edgeW);
        }
        edgeA[edgeCount] = idOf(a);
        edgeB[edgeCount] = idOf(b);
        edgeW[edgeCount] = minutes;
        edgeCount++;
    }

    private static int[] grow(int[] array) {
        int[] bigger = new int[array.length * 2];
        System.arraycopy(array, 0, bigger, 0, array.length);
        return bigger;
    }

    /** Builds the adjacency arrays; must be called after all edges are added. */
    void build() {
        adjStart = new int[nodeCount + 1];
        for (int e = 0; e < edgeCount; e++) {
            adjStart[edgeA[e] + 1]++;
            adjStart[edgeB[e] + 1]++;
        }
        for (int v = 0; v < nodeCount; v++) {
            adjStart[v + 1] += adjStart[v];
        }
        int[] fill = new int[nodeCount];
        System.arraycopy(adjStart, 0, fill, 0, nodeCount);
        adjTo = new int[2 * edgeCount];
        adjW = new int[2 * edgeCount];
        for (int e = 0; e < edgeCount; e++) {
            int a = edgeA[e];
            int b = edgeB[e];
            adjTo[fill[a]] = b;
            adjW[fill[a]++] = edgeW[e];
            adjTo[fill[b]] = a;
            adjW[fill[b]++] = edgeW[e];
        }
        edgeA = edgeB = edgeW = null;
        cache = new int[nodeCount][];
        maxCachedSources = (int) Math.min(nodeCount, CACHE_BUDGET / Math.max(1, nodeCount));
        tempDist = new int[nodeCount];
        for (int v = 0; v < nodeCount; v++) {
            tempDist[v] = INF;
        }
        touched = new int[nodeCount];
    }

    /** Walking time between two node ids, or INF if they are not connected. */
    int distance(int a, int b) {
        if (a < 0 || b < 0) {
            return INF;
        }
        if (a == b) {
            return 0;
        }
        int[] row = cachedRow(a, b);
        if (row != null) {
            return row == cache[a] ? row[b] : row[a];
        }
        long key = pairKey(a, b);
        int stored = pairCache.get(key);
        if (stored >= 0) {
            return stored;
        }
        int d = pointToPoint(a, b, INF);
        pairCache.put(key, d);
        return d;
    }

    /** True if the walking time between two node ids is at most limit. */
    boolean withinLimit(int a, int b, int limit) {
        if (a < 0 || b < 0) {
            return false;
        }
        if (a == b) {
            return limit >= 0;
        }
        int[] row = cachedRow(a, b);
        if (row != null) {
            int d = row == cache[a] ? row[b] : row[a];
            return d <= limit;
        }
        long key = pairKey(a, b);
        int stored = pairCache.get(key);
        if (stored >= 0) {
            return stored <= limit;
        }
        if (stored != LongIntMap.MISSING && limit <= -stored - 1) {
            return false;   // already known to be longer than this limit
        }
        int d = pointToPoint(a, b, limit);
        if (d >= 0) {
            pairCache.put(key, d);
            return d <= limit;
        }
        pairCache.put(key, -limit - 1);
        return false;
    }

    /**
     * Returns a full distance array of a or b if one exists, computing one for a while
     * the memory budget allows; returns null otherwise.
     */
    private int[] cachedRow(int a, int b) {
        if (cache[a] != null) {
            return cache[a];
        }
        if (cache[b] != null) {
            return cache[b];
        }
        if (cachedSources < maxCachedSources) {
            cache[a] = allDistances(a);
            cachedSources++;
            return cache[a];
        }
        return null;
    }

    private long pairKey(int a, int b) {
        return a < b ? (long) a * nodeCount + b : (long) b * nodeCount + a;
    }

    /** Dijkstra from the source to every node. */
    private int[] allDistances(int source) {
        int[] dist = new int[nodeCount];
        for (int v = 0; v < nodeCount; v++) {
            dist[v] = INF;
        }
        dist[source] = 0;
        queue.clear();
        queue.add(source);
        while (!queue.isEmpty()) {
            long top = queue.poll();
            int d = (int) (top >>> 32);
            int v = (int) top;
            if (d > dist[v]) {
                continue;
            }
            for (int k = adjStart[v]; k < adjStart[v + 1]; k++) {
                int u = adjTo[k];
                int nd = d + adjW[k];
                if (nd < dist[u]) {
                    dist[u] = nd;
                    queue.add(((long) nd << 32) | u);
                }
            }
        }
        return dist;
    }

    /**
     * Dijkstra from a that stops as soon as b is settled. Nodes farther than limit are
     * never expanded. Returns the exact distance (INF if b is unreachable), or -1 if the
     * distance is known only to be greater than limit.
     */
    private int pointToPoint(int a, int b, int limit) {
        int touchedCount = 0;
        tempDist[a] = 0;
        touched[touchedCount++] = a;
        queue.clear();
        queue.add(a);
        int result = INF;
        while (!queue.isEmpty()) {
            long top = queue.poll();
            int d = (int) (top >>> 32);
            int v = (int) top;
            if (d > tempDist[v]) {
                continue;
            }
            if (v == b) {
                result = d;
                break;
            }
            if (d > limit) {
                result = -1;
                break;
            }
            for (int k = adjStart[v]; k < adjStart[v + 1]; k++) {
                int u = adjTo[k];
                int nd = d + adjW[k];
                if (nd < tempDist[u]) {
                    if (tempDist[u] == INF) {
                        touched[touchedCount++] = u;
                    }
                    tempDist[u] = nd;
                    queue.add(((long) nd << 32) | u);
                }
            }
        }
        for (int i = 0; i < touchedCount; i++) {
            tempDist[touched[i]] = INF;
        }
        return result;
    }

    /** An open-addressing hash table from long keys to int values. */
    private static final class LongIntMap {
        static final int MISSING = Integer.MIN_VALUE;
        private long[] keys = new long[1 << 12];
        private int[] values = new int[1 << 12];
        private boolean[] used = new boolean[1 << 12];
        private int size;

        private static int slot(long key, int mask) {
            long h = key * 0x9E3779B97F4A7C15L;
            return (int) (h >>> 40) & mask;
        }

        int get(long key) {
            int mask = keys.length - 1;
            int i = slot(key, mask);
            while (used[i]) {
                if (keys[i] == key) {
                    return values[i];
                }
                i = (i + 1) & mask;
            }
            return MISSING;
        }

        void put(long key, int value) {
            int mask = keys.length - 1;
            int i = slot(key, mask);
            while (used[i]) {
                if (keys[i] == key) {
                    values[i] = value;
                    return;
                }
                i = (i + 1) & mask;
            }
            used[i] = true;
            keys[i] = key;
            values[i] = value;
            if (++size * 2 > keys.length) {
                resize();
            }
        }

        private void resize() {
            long[] oldKeys = keys;
            int[] oldValues = values;
            boolean[] oldUsed = used;
            keys = new long[oldKeys.length * 2];
            values = new int[oldKeys.length * 2];
            used = new boolean[oldKeys.length * 2];
            int mask = keys.length - 1;
            for (int j = 0; j < oldKeys.length; j++) {
                if (oldUsed[j]) {
                    int i = slot(oldKeys[j], mask);
                    while (used[i]) {
                        i = (i + 1) & mask;
                    }
                    used[i] = true;
                    keys[i] = oldKeys[j];
                    values[i] = oldValues[j];
                }
            }
        }
    }

    /** A binary min-heap of packed (distance << 32 | node) values. */
    private static final class LongHeap {
        private long[] data = new long[1024];
        private int size;

        void clear() {
            size = 0;
        }

        boolean isEmpty() {
            return size == 0;
        }

        void add(long x) {
            if (size == data.length) {
                long[] bigger = new long[size * 2];
                System.arraycopy(data, 0, bigger, 0, size);
                data = bigger;
            }
            int i = size++;
            while (i > 0) {
                int parent = (i - 1) >>> 1;
                if (data[parent] <= x) {
                    break;
                }
                data[i] = data[parent];
                i = parent;
            }
            data[i] = x;
        }

        long poll() {
            long top = data[0];
            long x = data[--size];
            int i = 0;
            while (true) {
                int child = 2 * i + 1;
                if (child >= size) {
                    break;
                }
                if (child + 1 < size && data[child + 1] < data[child]) {
                    child++;
                }
                if (data[child] >= x) {
                    break;
                }
                data[i] = data[child];
                i = child;
            }
            data[i] = x;
            return top;
        }
    }
}
