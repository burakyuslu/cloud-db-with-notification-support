package de.tum.cit.dis.cdb.group08.common.exception;

public class UnknownMessageException extends CloudDBException {

    public UnknownMessageException(String message) {
        super("Could not parse message: " + message);
    }

}
