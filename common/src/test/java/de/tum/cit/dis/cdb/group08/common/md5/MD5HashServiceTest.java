package de.tum.cit.dis.cdb.group08.common.md5;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;


class MD5HashServiceTest {

    private static MD5HashService md5HashService;

    @BeforeAll
    static void initialize() {
        md5HashService = new MD5HashService();
    }

    @Test
    void testAddress() {
        String testAddress = "127.0.0.1:3000";
        String hash = md5HashService.hash(testAddress);
        Assertions.assertEquals("01C2A3A6A99837796BAD2F82F71DFC33", hash);
    }

    @Test
    void testBlankAddress() {
        String testAddress = "   ";
        String hash = md5HashService.hash(testAddress);
        Assertions.assertEquals("628631F07321B22D8C176C200C855E1B", hash);
    }

    @Test
    void testEmptyAddress() {
        String testAddress = "";
        String hash = md5HashService.hash(testAddress);
        Assertions.assertEquals("D41D8CD98F00B204E9800998ECF8427E", hash);
    }


}