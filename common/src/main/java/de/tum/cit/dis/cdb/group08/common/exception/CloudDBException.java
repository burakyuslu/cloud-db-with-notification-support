package de.tum.cit.dis.cdb.group08.common.exception;

public class CloudDBException extends RuntimeException {

    public CloudDBException() {
        super();
    }

    public CloudDBException(String message) {
        super(message);
    }

    public CloudDBException(String message, Throwable cause) {
        super(message, cause);
    }

}
