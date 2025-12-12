package de.tum.cit.dis.cdb.group08.common.exception;

public class MessagingException extends CloudDBException {

    public MessagingException(String message) {
        super(message);
    }

    public MessagingException(String message, Throwable cause) {
        super(message, cause);
    }

}
