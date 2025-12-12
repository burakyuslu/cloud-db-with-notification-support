package de.tum.cit.dis.cdb.group08.common.exception;

public class DisconnectionException extends CloudDBException {

    public DisconnectionException(Throwable cause) {
        super("Error while disconnecting from the server", cause);
    }

}
