package de.tum.cit.dis.cdb.group08.common.model;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MetadataTest {

    private static Metadata metadata;

    @BeforeEach
    void initialize() {
        metadata = new Metadata(
                "00000000000000000000000000000000, 50000000000000000000000000000000, 127.0.0.1:5000; 5000000000000000000000000000000, 00000000000000000000000000000000, 127.0.0.1:5001");
    }

    @Test
    void sizeTest() {
        Assertions.assertEquals(2, metadata.size());
    }

    @Test
    void addTest() {
        metadata.add("01C2A3A6A99837796BAD2F82F71DFC33", "127.0.0.1:3000");
        Assertions.assertEquals(3, metadata.size());
    }

    @Test
    void ceilingValue() {
        metadata.add("01C2A3A6A99837796BAD2F82F71DFC33", "127.0.0.1:3000");
        String keyHash = "01C2A3A6A99837796BAD2F82F71DFC32";
        String assignedServer = metadata.ceilingValue(keyHash);
        Assertions.assertEquals("127.0.0.1:3000", assignedServer);
    }

    @Test
    void higherValue() {
        metadata.add("01C2A3A6A99837796BAD2F82F71DFC33", "127.0.0.1:3000");
        String keyHash = "01C2A3A6A99837796BAD2F82F71DFC32";
        String assignedServer = metadata.higherValue(keyHash);
        Assertions.assertEquals("127.0.0.1:3000", assignedServer);
    }

    @Test
    void lowerKey() {
        metadata.add("01C2A3A6A99837796BAD2F82F71DFC33", "127.0.0.1:3000");
        String keyHash = "01C2A3A6A99837796BAD2F82F71DFC34";
        String assignedServer = metadata.lowerKey(keyHash);
        Assertions.assertEquals("01C2A3A6A99837796BAD2F82F71DFC33", assignedServer);
    }

    @Test
    void testGetValuesInKeyRange() {
        Assertions.assertEquals(metadata.getValuesInKeyRange("FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF0", true,
                "00000000000000000000000000000000", true).size(), 2);
    }

    @Test
    void testRemove() {
        metadata.add("01C2A3A6A99837796BAD2F82F71DFC33", "127.0.0.1:3000");
        Assertions.assertEquals(3, metadata.size());
        metadata.remove("01C2A3A6A99837796BAD2F82F71DFC33");
        Assertions.assertEquals(2, metadata.size());
    }
}
