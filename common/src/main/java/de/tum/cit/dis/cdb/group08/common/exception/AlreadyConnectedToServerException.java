package de.tum.cit.dis.cdb.group08.common.exception;

public class AlreadyConnectedToServerException extends CloudDBException {

    public AlreadyConnectedToServerException() {
        super("Already connected to a server!");
    }

}
