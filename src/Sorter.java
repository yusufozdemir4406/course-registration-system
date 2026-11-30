/**
 * A stable top-down merge sort written for this project, since the
 * library sorting methods may not be used.
 */
public class Sorter {

    /** Our own comparison interface (java.util.Comparator is not allowed). */
    public interface Order<T> {
        /** Negative if a comes before b, positive if after, zero if equal. */
        int compare(T a, T b);
    }

    /** Sorts the whole array in place according to the given order. */
    public static <T> void sort(T[] array, Order<T> order) {
        if (array.length < 2) {
            return;
        }
        T[] buffer = array.clone();
        mergeSort(buffer, array, 0, array.length, order);
    }

    /**
     * Sorts src[from, to) into dst[from, to). Both arrays hold the same elements on
     * entry; the roles swap at each level so no copying back is needed.
     */
    private static <T> void mergeSort(T[] src, T[] dst, int from, int to, Order<T> order) {
        int length = to - from;
        if (length < 16) {
            // Insertion sort on small ranges, done directly in dst.
            for (int i = from + 1; i < to; i++) {
                T x = dst[i];
                int j = i - 1;
                while (j >= from && order.compare(dst[j], x) > 0) {
                    dst[j + 1] = dst[j];
                    j--;
                }
                dst[j + 1] = x;
            }
            return;
        }
        int mid = (from + to) >>> 1;
        mergeSort(dst, src, from, mid, order);
        mergeSort(dst, src, mid, to, order);
        // Already in order: just copy.
        if (order.compare(src[mid - 1], src[mid]) <= 0) {
            System.arraycopy(src, from, dst, from, length);
            return;
        }
        int i = from;
        int j = mid;
        for (int k = from; k < to; k++) {
            if (j >= to || (i < mid && order.compare(src[i], src[j]) <= 0)) {
                dst[k] = src[i++];
            } else {
                dst[k] = src[j++];
            }
        }
    }
}
