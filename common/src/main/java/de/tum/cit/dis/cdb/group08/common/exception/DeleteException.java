package de.tum.cit.dis.cdb.group08.common.exception;

public class DeleteException extends CloudDBException {
    public DeleteException(String key) {
        super("Could not delete " + key);
    }
}
