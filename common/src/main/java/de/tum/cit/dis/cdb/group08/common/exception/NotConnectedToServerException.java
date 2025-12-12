package de.tum.cit.dis.cdb.group08.common.exception;

public class NotConnectedToServerException extends CloudDBException {

    public NotConnectedToServerException() {
        super("Not connected to a server!");
    }

}
