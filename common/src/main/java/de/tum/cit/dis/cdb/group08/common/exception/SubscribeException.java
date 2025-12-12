package de.tum.cit.dis.cdb.group08.common.exception;

public class SubscribeException extends CloudDBException {
    public SubscribeException(String key) {
        super("Could not subscribe to key " + key);
    }
}
