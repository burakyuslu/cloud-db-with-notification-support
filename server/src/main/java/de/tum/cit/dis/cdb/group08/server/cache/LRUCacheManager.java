package de.tum.cit.dis.cdb.group08.server.cache;

import de.tum.cit.dis.cdb.group08.server.cache.datastructure.CustomLinkedList;
import de.tum.cit.dis.cdb.group08.server.file.FileManager;

public class LRUCacheManager extends CacheManager<LRUCacheManager.LRUCacheEntry> {

    private final CustomLinkedList lruList = new CustomLinkedList();

    public LRUCacheManager(int size, FileManager fileManager) {
        super(size, fileManager);
    }

    @Override
    protected void entryUsed(String key, LRUCacheEntry entry) {
        if (entry.listNode.getNext() == null) {
            return;
        }

        synchronized (lruList) {
            if (entry.listNode.getNext() == null) {
                return;
            }

            lruList.remove(entry.listNode);
            entry.listNode = lruList.add(key);
        }
    }

    @Override
    protected LRUCacheEntry newEntry(String key, String value) {
        synchronized (lruList) {
            while (cache.size() >= size) {
                String removedKey = lruList.remove();
                evict(removedKey);
            }

            LRUCacheEntry cacheEntry = new LRUCacheEntry(value);
            cacheEntry.listNode = lruList.add(key);
            cache.put(key, cacheEntry);
            return cacheEntry;
        }
    }

    static class LRUCacheEntry extends CacheEntry {

        private volatile CustomLinkedList.ListNode listNode;

        public LRUCacheEntry(String value) {
            super(value);
        }
    }

}
