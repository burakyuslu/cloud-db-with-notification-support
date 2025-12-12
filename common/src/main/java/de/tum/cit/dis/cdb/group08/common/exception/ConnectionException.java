package de.tum.cit.dis.cdb.group08.common.exception;

public class ConnectionException extends CloudDBException {

    public ConnectionException(Throwable cause) {
        super("Error while connecting to the server", cause);
    }

}
