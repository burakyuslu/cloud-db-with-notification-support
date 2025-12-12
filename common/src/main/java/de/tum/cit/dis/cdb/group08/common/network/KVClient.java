package de.tum.cit.dis.cdb.group08.common.network;

import de.tum.cit.dis.cdb.group08.common.exception.*;
import de.tum.cit.dis.cdb.group08.common.model.Metadata;
import de.tum.cit.dis.cdb.group08.common.model.PutTupleResult;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class KVClient extends TCPClient {

    private static final String SERVER_STOPPED_GROUP_NAME = "serverStopped";
    private static final String SERVER_STOPPED_REGEX = "(?<" + SERVER_STOPPED_GROUP_NAME + ">server_stopped)";
    private static final String SERVER_NOT_RESPONSIBLE_GROUP_NAME = "serverNotResponsible";
    private static final String SERVER_NOT_RESPONSIBLE_REGEX = "(?<" + SERVER_NOT_RESPONSIBLE_GROUP_NAME + ">server_not_responsible)";
    private static final String SERVER_WRITE_LOCK_GROUP_NAME = "serverWriteLock";
    private static final String SERVER_WRITE_LOCK_REGEX = "(?<" + SERVER_WRITE_LOCK_GROUP_NAME + ">server_write_lock)";
    private static final String SUCCESS_GROUP_NAME = "success";
    private static final String ERROR_GROUP_NAME = "error";

    public String connectAndGetWelcome(String address, int port) {
        connect(address, port);
        return receiveString();
    }

    public PutTupleResult put(String key, String value) {
        return genericPut("put", key, value);
    }

    public void putReplica(String key, String value) {
        genericPut("put_replica", key, value);
    }

    private PutTupleResult genericPut(String cmd, String key, String value) {
        send(cmd + " " + key + " " + value);

        String response = receiveString();
        String regex = "(?<" + SUCCESS_GROUP_NAME + ">put_success.*)|" +
                "(?<update>put_update.*)|" +
                "(?<" + ERROR_GROUP_NAME + ">put_error)|" +
                SERVER_STOPPED_REGEX + "|" +
                SERVER_NOT_RESPONSIBLE_REGEX + "|" +
                SERVER_WRITE_LOCK_REGEX;
        Pattern pattern = Pattern.compile(regex);
        Matcher matcher = pattern.matcher(response);
        if (!matcher.matches()) {
            throw new UnknownMessageException(response);
        }

        if (matcher.group(SUCCESS_GROUP_NAME) != null) {
            return PutTupleResult.CREATED;
        }
        if (matcher.group("update") != null) {
            return PutTupleResult.UPDATED;
        }
        if (matcher.group(ERROR_GROUP_NAME) != null) {
            throw new PutException(key);
        }
        if (matcher.group(SERVER_STOPPED_GROUP_NAME) != null) {
            throw new ServerStoppedException();
        }
        if (matcher.group(SERVER_NOT_RESPONSIBLE_GROUP_NAME) != null) {
            throw new ServerNotResponsibleException();
        }
        throw new ServerWriteLockException();
    }

    public String get(String key) {
        send("get " + key);

        String response = receiveString();
        String regex = "(?<" + SUCCESS_GROUP_NAME + ">get_success\\s\\S*\\s(?<value>.*))|" +
                "(?<" + ERROR_GROUP_NAME + ">get_error.*)|" +
                SERVER_STOPPED_REGEX + "|" +
                SERVER_NOT_RESPONSIBLE_REGEX;
        Pattern pattern = Pattern.compile(regex);
        Matcher matcher = pattern.matcher(response);
        if (!matcher.matches()) {
            throw new UnknownMessageException(response);
        }

        if (matcher.group(SUCCESS_GROUP_NAME) != null) {
            return matcher.group("value");
        }
        if (matcher.group(ERROR_GROUP_NAME) != null) {
            throw new GetException(key);
        }
        if (matcher.group(SERVER_STOPPED_GROUP_NAME) != null) {
            throw new ServerStoppedException();
        }
        throw new ServerNotResponsibleException();
    }

    public void delete(String key) {
        genericDelete("delete", key);
    }

    public void deleteReplica(String key) {
        try {
            genericDelete("delete_replica", key);
        } catch (DeleteException e) {
            // ignore
        }
    }

    private void genericDelete(String cmd, String key) {
        send(cmd + " " + key);

        String response = receiveString();
        String regex = "(?<" + SUCCESS_GROUP_NAME + ">delete_success\\s\\S*)|" +
                "(?<" + ERROR_GROUP_NAME + ">delete_error.*)|" +
                SERVER_STOPPED_REGEX + "|" +
                SERVER_NOT_RESPONSIBLE_REGEX + "|" +
                SERVER_WRITE_LOCK_REGEX;
        Pattern pattern = Pattern.compile(regex);
        Matcher matcher = pattern.matcher(response);
        if (!matcher.matches()) {
            throw new UnknownMessageException(response);
        }

        if (matcher.group(SUCCESS_GROUP_NAME) != null) {
            return;
        }
        if (matcher.group(ERROR_GROUP_NAME) != null) {
            throw new DeleteException(key);
        }
        if (matcher.group(SERVER_STOPPED_GROUP_NAME) != null) {
            throw new ServerStoppedException();
        }
        if (matcher.group(SERVER_NOT_RESPONSIBLE_GROUP_NAME) != null) {
            throw new ServerNotResponsibleException();
        }
        throw new ServerWriteLockException();
    }

    public void subscribe(String key, String subscriber) {
        genericSubscribe("subscribe", key, subscriber);
    }

    public void subscribeReplica(String key, String subscriber) {
        genericSubscribe("subscribe_replica", key, subscriber);
    }

    public void unsubscribe(String key, String subscriber) {
        genericSubscribe("unsubscribe", key, subscriber);
    }

    public void unsubscribeReplica(String key, String subscriber) {
        genericSubscribe("unsubscribe_replica", key, subscriber);
    }

    private void genericSubscribe(String cmd, String key, String subscriber) {
        send(cmd + " " + key + " " + subscriber);

        String response = receiveString();
        String regex = "(?<" + SUCCESS_GROUP_NAME + ">(un)?subscribe_success.*)|" +
                "(?<" + ERROR_GROUP_NAME + ">(un)?subscribe_error.*)|" +
                SERVER_STOPPED_REGEX + "|" +
                SERVER_NOT_RESPONSIBLE_REGEX;
        Pattern pattern = Pattern.compile(regex);
        Matcher matcher = pattern.matcher(response);
        if (!matcher.matches()) {
            throw new UnknownMessageException(response);
        }

        if (matcher.group(SUCCESS_GROUP_NAME) != null) {
            return;
        }
        if (matcher.group(ERROR_GROUP_NAME) != null) {
            throw new SubscribeException(key);
        }
        if (matcher.group(SERVER_STOPPED_GROUP_NAME) != null) {
            throw new ServerStoppedException();
        }
        throw new ServerNotResponsibleException();
    }

    public Metadata keyrange() {
        return genericKeyrange("keyrange");
    }

    public Metadata keyrangeRead() {
        return genericKeyrange("keyrange_read");
    }

    private Metadata genericKeyrange(String cmd) {
        send(cmd);

        String response = receiveString();
        String regex = "(?<" + SUCCESS_GROUP_NAME + ">" + cmd + "_success\\s(?<metadata>.*))|" +
                SERVER_STOPPED_REGEX;
        Pattern pattern = Pattern.compile(regex);
        Matcher matcher = pattern.matcher(response);
        if (!matcher.matches()) {
            throw new UnknownMessageException(response);
        }

        if (matcher.group(SUCCESS_GROUP_NAME) != null) {
            return new Metadata(matcher.group("metadata"));
        }
        throw new ServerStoppedException();
    }

}
