/**
 * An indexed binary heap of applications. Every application remembers its index in
 * the heap, so an arbitrary application can be removed in O(log n).
 *
 * With strongestOnTop = true the root is the strongest application (waiting list);
 * with strongestOnTop = false the root is the weakest application (enrolled list).
 */
public class AppHeap {

    private Application[] heap = new Application[4];
    private int size;
    private final boolean strongestOnTop;

    AppHeap(boolean strongestOnTop) {
        this.strongestOnTop = strongestOnTop;
    }

    int size() {
        return size;
    }

    Application peek() {
        return size == 0 ? null : heap[0];
    }

    /** True if a should be closer to the root than b. */
    private boolean above(Application a, Application b) {
        return strongestOnTop ? Application.stronger(a, b) : Application.stronger(b, a);
    }

    void add(Application app) {
        if (size == heap.length) {
            Application[] bigger = new Application[size * 2];
            System.arraycopy(heap, 0, bigger, 0, size);
            heap = bigger;
        }
        heap[size] = app;
        app.heapIndex = size;
        size++;
        siftUp(size - 1);
    }

    Application poll() {
        if (size == 0) {
            return null;
        }
        Application top = heap[0];
        removeAt(0);
        return top;
    }

    /** Removes the given application, which must be inside this heap. */
    void remove(Application app) {
        removeAt(app.heapIndex);
    }

    private void removeAt(int i) {
        size--;
        if (i != size) {
            heap[i] = heap[size];
            heap[i].heapIndex = i;
            heap[size] = null;
            siftDown(i);
            siftUp(i);
        } else {
            heap[size] = null;
        }
    }

    private void siftUp(int i) {
        Application x = heap[i];
        while (i > 0) {
            int parent = (i - 1) >>> 1;
            if (!above(x, heap[parent])) {
                break;
            }
            heap[i] = heap[parent];
            heap[i].heapIndex = i;
            i = parent;
        }
        heap[i] = x;
        x.heapIndex = i;
    }

    private void siftDown(int i) {
        Application x = heap[i];
        while (true) {
            int child = 2 * i + 1;
            if (child >= size) {
                break;
            }
            if (child + 1 < size && above(heap[child + 1], heap[child])) {
                child++;
            }
            if (!above(heap[child], x)) {
                break;
            }
            heap[i] = heap[child];
            heap[i].heapIndex = i;
            i = child;
        }
        heap[i] = x;
        x.heapIndex = i;
    }

    /** Returns a copy of the heap contents sorted from strongest to weakest. */
    Application[] sortedStrongestFirst() {
        Application[] copy = new Application[size];
        System.arraycopy(heap, 0, copy, 0, size);
        Sorter.sort(copy, (a, b) -> Application.stronger(a, b) ? -1 : (Application.stronger(b, a) ? 1 : 0));
        return copy;
    }
}
