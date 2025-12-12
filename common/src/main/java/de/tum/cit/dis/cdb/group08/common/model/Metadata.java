package de.tum.cit.dis.cdb.group08.common.model;

import lombok.NoArgsConstructor;

import java.util.*;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;

@NoArgsConstructor
public class Metadata {
    private final NavigableMap<String, String> metadataMap = new TreeMap<>();
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    public Metadata(String metadata) {
        String[] entries = metadata.split(";");
        for (String entry : entries) {
            String[] parts = entry.split(",");
            this.metadataMap.put(parts[1], parts[2]);
        }
    }

    public int size() {
        return readOperation(metadataMap::size);
    }

    public void add(String hash, String address) {
        writeOperation(() -> metadataMap.put(hash, address));
    }

    /**
     * @return First value >= hash, or first value if no such value exists
     */
    public String ceilingValue(String hash) {
        return readOperation(() -> metadataMap.isEmpty() ? null : metadataMap.get(ceilingKey(hash)));
    }

    /**
     * @return First key >= hash, or first key if no such key exists
     */
    public String ceilingKey(String hash) {
        return readOperation(() -> {
            if (metadataMap.isEmpty()) {
                return null;
            }

            var key = metadataMap.ceilingKey(hash);
            return key != null ? key : metadataMap.firstKey();
        });
    }

    /**
     * @return First value > hash, or first value if no such value exists
     */
    public String higherValue(String hash) {
        return readOperation(() -> metadataMap.isEmpty() ? null : metadataMap.get(higherKey(hash)));
    }

    /**
     * @return First key > hash, or first key if no such key exists
     */
    public String higherKey(String hash) {
        return readOperation(() -> {
            if (metadataMap.isEmpty()) {
                return null;
            }

            var key = metadataMap.higherKey(hash);
            return key != null ? key : metadataMap.firstKey();
        });
    }

    /**
     * @return Last value < hash, or last value if no such value exists
     */
    public String lowerKey(String hash) {
        return readOperation(() -> {
            if (metadataMap.isEmpty()) {
                return null;
            }

            var key = metadataMap.lowerKey(hash);
            return key != null ? key : metadataMap.lastKey();
        });
    }

    /**
     * @return List of all servers allowed to read the given key (coordinator, replica1, replica2)
     */
    public List<String> allowedToRead(String key) {
        if (metadataMap.size() < 3) {
            return List.of(ceilingValue(key));
        }

        var coordinatorKey = ceilingKey(key);
        var replica1Key = higherKey(coordinatorKey);
        var replica2 = higherValue(replica1Key);
        return List.of(metadataMap.get(coordinatorKey), metadataMap.get(replica1Key), replica2);
    }

    public Collection<String> getValuesInKeyRange(String from, boolean fromInclusive, String to, boolean toInclusive) {
        return readOperation(() -> {
            if (from.compareTo(to) < 0) {
                return metadataMap.subMap(from, fromInclusive, to, toInclusive).values();
            }

            List<String> result = new ArrayList<>(metadataMap.tailMap(from, fromInclusive).values());
            result.addAll(metadataMap.headMap(to, toInclusive).values());
            return result;
        });
    }

    public void remove(String hash) {
        writeOperation(() -> metadataMap.remove(hash));
    }

    @Override
    public String toString() {
        return readOperation(() -> {
            if (metadataMap.isEmpty()) {
                return "";
            }

            var iter = metadataMap.entrySet().iterator();
            String from = incrementHash(metadataMap.lastEntry().getKey());
            StringBuilder sb = new StringBuilder();
            while (iter.hasNext()) {
                var entry = iter.next();
                sb.append(from)
                        .append(",")
                        .append(entry.getKey())
                        .append(",")
                        .append(entry.getValue());
                if (iter.hasNext()) {
                    sb.append(";");
                    from = incrementHash(entry.getKey());
                }
            }
            return sb.toString();
        });
    }

    public String toStringForRead() {
        return readOperation(() -> {
            if (metadataMap.size() < 3) {
                return toString();
            }

            var iterBegin = metadataMap.entrySet().iterator();
            var iterEnd = metadataMap.entrySet().iterator();
            iterEnd.next();
            iterEnd.next();
            iterEnd.next();

            StringBuilder sb = new StringBuilder();
            while (iterBegin.hasNext()) {
                if (!iterEnd.hasNext()) {
                    iterEnd = metadataMap.entrySet().iterator();
                }
                var entryBegin = iterBegin.next();
                var entryEnd = iterEnd.next();
                if (!sb.isEmpty()) {
                    sb.append(";");
                }
                sb.append(incrementHash(entryBegin.getKey()))
                        .append(",")
                        .append(entryEnd.getKey())
                        .append(",")
                        .append(entryEnd.getValue());
            }
            return sb.toString();
        });
    }

    private static String incrementHash(String hash) {
        char[] chars = hash.toCharArray();
        for (int i = chars.length - 1; i >= 0; i--) {
            if (chars[i] == 'F') {
                chars[i] = '0';
            } else {
                if (chars[i] == '9') {
                    chars[i] = 'A';
                } else {
                    chars[i]++;
                }
                break;
            }
        }
        return new String(chars);
    }

    private <T> T readOperation(Supplier<T> supplier) {
        lock.readLock().lock();
        try {
            return supplier.get();
        } finally {
            lock.readLock().unlock();
        }
    }

    private void writeOperation(Runnable runnable) {
        lock.writeLock().lock();
        try {
            runnable.run();
        } finally {
            lock.writeLock().unlock();
        }
    }

}
