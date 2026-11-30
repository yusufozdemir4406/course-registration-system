/**
 * A hash table that maps String keys to values, implemented with open addressing
 * and linear probing. The table is resized when it becomes half full, so probe
 * sequences stay short.
 */
public class StrMap<V> {

    private String[] keys;
    private Object[] values;
    private int size;
    private int mask;

    public StrMap(int expected) {
        int capacity = 16;
        while (capacity < expected * 2) {
            capacity <<= 1;
        }
        keys = new String[capacity];
        values = new Object[capacity];
        mask = capacity - 1;
    }

    /** Spreads the bits of the String hash so that the low bits are well mixed. */
    private static int hash(String key) {
        int h = key.hashCode();
        h ^= (h >>> 16);
        h *= 0x45d9f3b;
        h ^= (h >>> 16);
        return h;
    }

    /** Returns the value stored for the key, or null if the key is absent. */
    @SuppressWarnings("unchecked")
    public V get(String key) {
        int i = hash(key) & mask;
        while (keys[i] != null) {
            if (keys[i].equals(key)) {
                return (V) values[i];
            }
            i = (i + 1) & mask;
        }
        return null;
    }

    /** Inserts or replaces the value of the key. */
    public void put(String key, V value) {
        int i = hash(key) & mask;
        while (keys[i] != null) {
            if (keys[i].equals(key)) {
                values[i] = value;
                return;
            }
            i = (i + 1) & mask;
        }
        keys[i] = key;
        values[i] = value;
        size++;
        if (size * 2 > keys.length) {
            resize();
        }
    }

    public int size() {
        return size;
    }

    /** Doubles the table and re-inserts every entry. */
    private void resize() {
        String[] oldKeys = keys;
        Object[] oldValues = values;
        keys = new String[oldKeys.length * 2];
        values = new Object[oldKeys.length * 2];
        mask = keys.length - 1;
        for (int j = 0; j < oldKeys.length; j++) {
            if (oldKeys[j] != null) {
                int i = hash(oldKeys[j]) & mask;
                while (keys[i] != null) {
                    i = (i + 1) & mask;
                }
                keys[i] = oldKeys[j];
                values[i] = oldValues[j];
            }
        }
    }
}
