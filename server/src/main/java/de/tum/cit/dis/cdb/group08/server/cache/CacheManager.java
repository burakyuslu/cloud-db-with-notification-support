package de.tum.cit.dis.cdb.group08.server.cache;

import de.tum.cit.dis.cdb.group08.common.model.PutTupleResult;
import de.tum.cit.dis.cdb.group08.server.exception.TupleDoesNotExistException;
import de.tum.cit.dis.cdb.group08.server.file.FileManager;
import lombok.Data;
import lombok.Getter;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public abstract class CacheManager<E extends CacheManager.CacheEntry> {

    protected final Map<String, E> cache;
    protected final int size;

    @Getter
    protected final FileManager fileManager;

    private final Map<String, Object> entryLocks = new WeakHashMap<>();
    private final ReentrantReadWriteLock entryLocksLock = new ReentrantReadWriteLock();

    protected CacheManager(int size, FileManager fileManager) {
        this.size = size;
        this.fileManager = fileManager;
        cache = new ConcurrentHashMap<>(size);
    }

    public String get(String key) {
        E entry = cache.get(key);
        if (entry != null) {
            if (entry.isDeleted()) {
                throw new TupleDoesNotExistException(key);
            }

            entryUsed(key, entry);
            return entry.getValue();
        }

        synchronized (getEntryLock(key)) {
            entry = cache.get(key);
            if (entry != null) {
                entryUsed(key, entry);
                return entry.getValue();
            }

            String value = fileManager.read(key);
            newEntry(key, value);
            return value;
        }
    }

    public PutTupleResult put(String key, String value) {
        synchronized (getEntryLock(key)) {
            if (cache.containsKey(key)) {
                E entry = cache.get(key);
                boolean wasDeleted = entry.isDeleted();

                entry.setValue(value);
                entry.setDirty(true);
                entry.setDeleted(false);
                entryUsed(key, entry);
                return wasDeleted ? PutTupleResult.CREATED : PutTupleResult.UPDATED;
            }

            CacheEntry entry = newEntry(key, value);
            entry.setDirty(true);
            return fileManager.exists(key) ? PutTupleResult.UPDATED : PutTupleResult.CREATED;
        }
    }

    public void delete(String key) {
        synchronized (getEntryLock(key)) {
            if (cache.containsKey(key)) {
                E entry = cache.get(key);
                if (entry.isDeleted()) {
                    throw new TupleDoesNotExistException(key);
                }

                entry.setDeleted(true);
                entry.setDirty(true);
                entryUsed(key, entry);
                return;
            }

            fileManager.delete(key, false);
        }
    }

    protected void evict(String key) {
        CacheEntry entry = cache.remove(key);
        if (entry != null && entry.dirty) {
            handleEvictedEntry(key, entry);
        }
    }

    private void handleEvictedEntry(String key, CacheEntry entry) {
        if (entry.deleted) {
            try {
                fileManager.delete(key, false);
            } catch (TupleDoesNotExistException e) {
                // ignore: entry has never been written to a file
            }
        } else {
            fileManager.write(key, entry.value);
        }
    }

    protected Object getEntryLock(String key) {
        entryLocksLock.readLock().lock();
        try {
            if (entryLocks.containsKey(key)) {
                return entryLocks.get(key);
            }
        } finally {
            entryLocksLock.readLock().unlock();
        }

        entryLocksLock.writeLock().lock();
        try {
            if (entryLocks.containsKey(key)) {
                return entryLocks.get(key);
            }

            Object lock = new Object();
            entryLocks.put(key, lock);
            return lock;
        } finally {
            entryLocksLock.writeLock().unlock();
        }
    }

    public void evictAll() {
        cache.forEach(this::handleEvictedEntry);
        cache.clear();
    }

    protected abstract void entryUsed(String key, E entry);

    protected abstract E newEntry(String key, String value);

    @Data
    protected static class CacheEntry {
        private volatile String value;
        private volatile boolean dirty = false;
        private volatile boolean deleted = false;

        public CacheEntry(String value) {
            this.value = value;
        }
    }

}
