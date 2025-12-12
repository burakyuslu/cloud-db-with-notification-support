package de.tum.cit.dis.cdb.group08.common.exception;

public class PutException extends CloudDBException {
    public PutException(String key) {
        super("Could not get " + key);
    }
}
