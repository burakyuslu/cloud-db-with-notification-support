package de.tum.cit.dis.cdb.group08.common.exception;

public class GetException extends CloudDBException {
    public GetException(String key) {
        super("Could not get " + key);
    }
}
