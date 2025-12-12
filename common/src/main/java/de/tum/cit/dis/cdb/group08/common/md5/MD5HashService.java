package de.tum.cit.dis.cdb.group08.common.md5;

import de.tum.cit.dis.cdb.group08.common.exception.CloudDBException;
import de.tum.cit.dis.cdb.group08.common.log.LoggerConfig;
import lombok.extern.java.Log;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

@Log(topic = LoggerConfig.LOG_TOPIC)
public class MD5HashService {

    private final MessageDigest messageDigest;

    public MD5HashService() {
        try {
            messageDigest = MessageDigest.getInstance("MD5");
        } catch (NoSuchAlgorithmException e) {
            throw new CloudDBException("Could not initialize message digest", e);
        }
    }

    public String hash(String value) {
        byte[] bytes;
        synchronized (messageDigest) {
            bytes = messageDigest.digest(value.getBytes());
        }
        return bytesToHex(bytes);
    }

    private static final byte[] HEX_ARRAY = "0123456789ABCDEF".getBytes(StandardCharsets.US_ASCII);

    private static String bytesToHex(byte[] bytes) {
        byte[] hexChars = new byte[bytes.length * 2];
        for (int j = 0; j < bytes.length; j++) {
            int v = bytes[j] & 0xFF;
            hexChars[j * 2] = HEX_ARRAY[v >>> 4];
            hexChars[j * 2 + 1] = HEX_ARRAY[v & 0x0F];
        }
        return new String(hexChars, StandardCharsets.UTF_8);
    }
}
