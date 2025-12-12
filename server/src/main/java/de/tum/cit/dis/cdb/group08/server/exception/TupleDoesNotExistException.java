package de.tum.cit.dis.cdb.group08.server.exception;

public class TupleDoesNotExistException extends CloudDBServerException {
    public TupleDoesNotExistException(String key) {
        super("Tuple with key " + key + " does not exist");
    }
}
