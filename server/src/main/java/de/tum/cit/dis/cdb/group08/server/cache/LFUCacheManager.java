package de.tum.cit.dis.cdb.group08.server.cache;

import de.tum.cit.dis.cdb.group08.server.file.FileManager;

import java.util.AbstractMap;
import java.util.Comparator;
import java.util.Map;
import java.util.PriorityQueue;

public class LFUCacheManager extends CacheManager<CacheManager.CacheEntry> {
    final PriorityQueue<Map.Entry<String, Integer>> pq;

    public LFUCacheManager(int size, FileManager fileManager) {
        super(size, fileManager);
        pq = new PriorityQueue<>(Comparator.comparingInt(Map.Entry::getValue));
    }

    @Override
    protected void entryUsed(String key, CacheEntry entry) {
        Map.Entry<String, Integer> removedEntry = null;
        synchronized (pq) {
            for (Map.Entry<String, Integer> el : pq) {
                if (el.getKey().equals(key)) {
                    removedEntry = el;

                }
            }
            if (removedEntry != null) {
                pq.remove(removedEntry);
                pq.add(new AbstractMap.SimpleEntry<>(key, removedEntry.getValue() + 1));
            }

        }

    }

    @Override
    protected CacheEntry newEntry(String key, String value) {
        synchronized (pq) {
            while (cache.size() >= size) {
                Map.Entry<String, Integer> removedPair = pq.remove();
                evict(removedPair.getKey());
            }
            pq.add(new AbstractMap.SimpleEntry<>(key, 1));
        }
        CacheEntry cacheEntry = new CacheEntry(value);
        cache.put(key, cacheEntry);
        return cacheEntry;
    }

}


