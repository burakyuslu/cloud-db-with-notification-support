package de.tum.cit.dis.cdb.group08.common.exception;

public class InvalidAddressException extends CloudDBException {
    public InvalidAddressException(String address) {
        super("Could not parse address " + address + ". Make sure it contains one : symbol that separates the host name and the port number.");
    }
}
