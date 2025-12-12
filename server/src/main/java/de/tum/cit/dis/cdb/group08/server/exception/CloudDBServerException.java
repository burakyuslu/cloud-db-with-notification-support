package de.tum.cit.dis.cdb.group08.server.exception;

import de.tum.cit.dis.cdb.group08.common.exception.CloudDBException;

public class CloudDBServerException extends CloudDBException {

    public CloudDBServerException(String message) {
        super(message);
    }

    public CloudDBServerException(String message, Throwable cause) {
        super(message, cause);
    }

}
