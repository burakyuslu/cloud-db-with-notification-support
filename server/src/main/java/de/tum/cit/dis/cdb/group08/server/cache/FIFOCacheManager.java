package de.tum.cit.dis.cdb.group08.server.cache;

import de.tum.cit.dis.cdb.group08.server.cache.datastructure.CustomLinkedList;
import de.tum.cit.dis.cdb.group08.server.file.FileManager;

public class FIFOCacheManager extends CacheManager<CacheManager.CacheEntry> {

    private final CustomLinkedList fifoList = new CustomLinkedList();

    public FIFOCacheManager(int size, FileManager fileManager) {
        super(size, fileManager);
    }

    @Override
    protected void entryUsed(String key, CacheEntry entry) {
        // No need to update the FIFO list
    }

    @Override
    protected CacheEntry newEntry(String key, String value) {
        synchronized (fifoList) {
            while (cache.size() >= size) {
                String removedKey = fifoList.remove();
                evict(removedKey);
            }

            CacheEntry cacheEntry = new CacheEntry(value);
            fifoList.add(key);
            cache.put(key, cacheEntry);
            return cacheEntry;
        }
    }

}
