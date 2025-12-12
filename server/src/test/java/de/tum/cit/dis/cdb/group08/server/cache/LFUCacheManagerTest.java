package de.tum.cit.dis.cdb.group08.server.cache;

import de.tum.cit.dis.cdb.group08.server.exception.TupleDoesNotExistException;
import de.tum.cit.dis.cdb.group08.server.file.FileManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LFUCacheManagerTest {
    private static FIFOCacheManager fifoCacheManager;

    private static String testKey;

    private static String testValue;

    @BeforeAll
    public static void beforeAll() {
        FileManager fileManager = mock(FileManager.class);
        when(fileManager.read(anyString())).thenThrow(TupleDoesNotExistException.class);
        when(fileManager.exists(anyString())).thenReturn(false);
        fifoCacheManager = new FIFOCacheManager(3, fileManager);
        testKey = "testKey";
        testValue = "testValue";
    }
/*
    @Test
    void getMissingKey() {
        String response = fifoCacheManager.get(testKey);
        assertEquals("get_error " + testKey, response);
    }

 */

    @Test
    void getExistingKey() {
        fifoCacheManager.put(testKey, testValue);
        String storedValue = fifoCacheManager.get(testKey);
        assertEquals(testValue, storedValue);
    }

    @Test
    void checkEvict() {

        fifoCacheManager.put(testKey, testValue);
        fifoCacheManager.evict(testKey);
        assertFalse(fifoCacheManager.cache.containsKey(testKey));

    }

    @Test
    void putFullCache() {
        for (int i = 1; i <= fifoCacheManager.size; i++) {
            fifoCacheManager.put("key" + i, "value" + i);
        }

        fifoCacheManager.put(testKey, testValue);

        String storedValue = fifoCacheManager.get(testKey);
        assertEquals(testValue, storedValue);
    }


    @Test
    void checkReplacementMethod() {
        for (int i = 1; i <= fifoCacheManager.size; i++) {
            fifoCacheManager.put("key" + i, "value" + i);
        }

        fifoCacheManager.get("key1"); // key1 count = 2

        for (int i = 2; i <= fifoCacheManager.size; i++) { // other keys count = 3
            fifoCacheManager.get("key" + i);
            fifoCacheManager.get("key" + i);
        }

        fifoCacheManager.put(testKey, testValue);
        assertFalse(fifoCacheManager.cache.containsKey("key1")); // key1 is the least frequently used item in the cache


    }


}