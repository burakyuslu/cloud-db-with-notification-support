package de.tum.cit.dis.cdb.group08.server.network;

import de.tum.cit.dis.cdb.group08.common.log.CustomLogManager;
import de.tum.cit.dis.cdb.group08.common.log.LoggerConfig;
import de.tum.cit.dis.cdb.group08.common.md5.MD5HashService;
import de.tum.cit.dis.cdb.group08.common.model.Metadata;
import de.tum.cit.dis.cdb.group08.common.model.PutTupleResult;
import de.tum.cit.dis.cdb.group08.common.network.KVClient;
import de.tum.cit.dis.cdb.group08.common.network.TCPServer;
import de.tum.cit.dis.cdb.group08.server.cache.CacheManager;
import de.tum.cit.dis.cdb.group08.server.exception.TupleDoesNotExistException;
import de.tum.cit.dis.cdb.group08.server.model.ServerState;
import de.tum.cit.dis.cdb.group08.server.notification.NotificationService;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.java.Log;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@Setter
@Getter
@Log(topic = LoggerConfig.LOG_TOPIC)
public class KVTCPServer extends TCPServer {
    private static final String SERVER_WRITE_LOCK = "server_write_lock";
    private static final String SERVER_NOT_RESPONSIBLE = "server_not_responsible";

    private static final UnaryOperator<String> KEY_REGEX = groupPrefix -> "(?<" + groupPrefix + "key>\\S+)";
    private static final String VALUE_REGEX = "(?<value>[^\\r\\n]+)";
    private static final String REGEX = "(?<putcmd>put(?<putReplica>_replica)?\\s+"
            + KEY_REGEX.apply("put") + "\\s" + VALUE_REGEX + ")|" +
            "(?<getcmd>get\\s+" + KEY_REGEX.apply("get") + ")|" +
            "(?<deletecmd>delete(?<deleteReplica>_replica)?\\s+" + KEY_REGEX.apply("delete") + ")|" +
            "(?<subscribecmd>(?<unsubscribe>un)?subscribe(?<subscribeReplica>_replica)?\\s+"
            + KEY_REGEX.apply("subscribe") + "\\s(?<subscriber>\\S+:\\d+))|" +
            "(?<keyrange>keyrange)|" +
            "(?<keyrangeRead>keyrange_read)";
    private static final Pattern PATTERN = Pattern.compile(REGEX);

    private final CacheManager<?> cacheManager;
    private final MD5HashService md5HashService = new MD5HashService();
    private final ECSClient ecsClient = new ECSClient(this);
    private final NotificationService notificationService;
    private final String address;
    private final String addressHash;
    private final ReplicaClient[] replicaClients = Stream.generate(ReplicaClient::new).limit(2)
            .toArray(ReplicaClient[]::new);

    private Metadata serverMetadata;
    private final Metadata valueMetadata = new Metadata();
    private volatile ServerState state = ServerState.STOPPED;

    public KVTCPServer(InetAddress address, int port, String ecsAddress, int ecsPort, CacheManager<?> cacheManager) throws IOException {
        super(address, port);
        this.address = address.getHostAddress() + ":" + port;
        this.addressHash = md5HashService.hash(this.address);
        this.cacheManager = cacheManager;
        this.notificationService = new NotificationService(this);
        this.ecsClient.connect(ecsAddress, ecsPort);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                shutdown();
            } finally {
                CustomLogManager.resetFinally();
            }
        }));
    }

    @Override
    public void shutdown() {
        if (state == ServerState.SHUT_DOWN) {
            return;
        }

        log.info("Shutting down server...");
        state = ServerState.WRITE_LOCKED;
        for (ReplicaClient replicaClient : replicaClients) {
            try {
                replicaClient.shutdown();
            } catch (InterruptedException e) {
                log.warning("Replication client interrupted.");
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                log.warning("Error while shutting down replication client.");
            }
        }

        ecsClient.deregister();
        if (serverMetadata == null || serverMetadata.size() <= 1) {
            cacheManager.evictAll();
        } else {
            cacheManager.getFileManager().deleteAll();
        }
        state = ServerState.SHUT_DOWN;
        super.shutdown();
    }

    @Override
    public void run() {
        new Thread(super::run).start();
        ecsClient.register(address);
    }

    @Override
    public void handleConnection(Socket socket) {
        sendMessage(socket, "Welcome to KVServer!");
    }

    @Override
    public void handleDisconnection(Socket socket) {
        // Do nothing
    }

    @Override
    public String handleMessage(Socket socket, String message) {
        if (state == ServerState.STOPPED) {
            return "server_stopped";
        }
        if (message == null || message.isBlank()) {
            log.fine("User input is blank. Send error.");
            return "error: message is blank";
        }

        Matcher matcher = PATTERN.matcher(message);
        if (!matcher.matches()) {
            log.fine("User input is not a valid command. Send error.");
            return "error: message is not a valid command";
        }

        if (matcher.group("putcmd") != null) {
            String key = matcher.group("putkey");
            String value = matcher.group("value");
            if (key.startsWith("__")) {
                return "error: keys starting with '__' are reserved for internal use";
            }
            return handlePut(key, value, matcher.group("putReplica") != null);
        }
        if (matcher.group("getcmd") != null) {
            String key = matcher.group("getkey");
            return handleGet(key);
        }
        if (matcher.group("deletecmd") != null) {
            String key = matcher.group("deletekey");
            if (key.startsWith("__")) {
                return "error: keys starting with '__' are reserved for internal use";
            }
            return handleDelete(key, matcher.group("deleteReplica") != null);
        }
        if (matcher.group("subscribecmd") != null) {
            boolean isUnsubscribe = matcher.group("unsubscribe") != null;
            String key = matcher.group("subscribekey");
            String subscriber = matcher.group("subscriber");
            return handleSubscribe(isUnsubscribe, key, subscriber, matcher.group("subscribeReplica") != null);
        }
        if (matcher.group("keyrange") != null) {
            return "keyrange_success " + serverMetadata;
        }
        if (matcher.group("keyrangeRead") != null) {
            return "keyrange_read_success " + serverMetadata.toStringForRead();
        }
        return "error Invalid command";
    }

    private String handlePut(String key, String value, boolean isReplica) {
        if (state == ServerState.WRITE_LOCKED) {
            return SERVER_WRITE_LOCK;
        }

        String keyHash = md5HashService.hash(key);
        if (!isReplica && isServerNotResponsible(keyHash)) {
            return SERVER_NOT_RESPONSIBLE;
        }
        if (isReplica && isServerNotResponsibleForReplica(keyHash)) {
            log.warning("Replica is not responsible for key " + key +
                    ". Still storing the data because it is probably due to a server leaving.");
        }

        PutTupleResult putResult = cacheManager.put(key, value);
        valueMetadata.add(keyHash, key);
        if (!isReplica) {
            replicate(client -> client.putReplica(key, value));
            notificationService.publish(putResult == PutTupleResult.CREATED ? "created" : "updated", key, value);
        }
        return switch (putResult) {
            case CREATED -> "put_success " + key;
            case UPDATED -> "put_update " + key;
        };
    }

    private String handleGet(String key) {
        String keyHash = md5HashService.hash(key);
        if (isServerNotResponsibleForReplica(keyHash)) {
            return SERVER_NOT_RESPONSIBLE;
        }
        try {
            return "get_success " + key + " " + cacheManager.get(key);
        } catch (TupleDoesNotExistException e) {
            return "get_error " + key;
        }
    }

    private String handleDelete(String key, boolean isReplica) {
        if (state == ServerState.WRITE_LOCKED) {
            return SERVER_WRITE_LOCK;
        }

        String keyHash = md5HashService.hash(key);
        if (!isReplica && isServerNotResponsible(keyHash)) {
            return SERVER_NOT_RESPONSIBLE;
        }
        if (isReplica && isServerNotResponsibleForReplica(keyHash)) {
            log.warning("Replica is not responsible for key " + key + ". Still deleting the data in case it existed.");
        }

        try {
            cacheManager.delete(key);
            valueMetadata.remove(keyHash);
            if (!isReplica) {
                replicate(client -> client.deleteReplica(key));
                notificationService.publish("deleted", key, null);
            }
            return "delete_success " + key;
        } catch (TupleDoesNotExistException e) {
            return "delete_error " + key;
        }
    }

    private String handleSubscribe(boolean isUnsubscribe, String key, String subscriber, boolean isReplica) {
        String keyHash = md5HashService.hash(key);
        if (!isReplica && isServerNotResponsible(keyHash)) {
            return SERVER_NOT_RESPONSIBLE;
        }
        if (isReplica && isServerNotResponsibleForReplica(keyHash)) {
            log.warning("Replica is not responsible for key " + key +
                    ". Still handling subscription because it is probably due to a server leaving.");
        }

        String responsePrefix = isUnsubscribe ? "un" : "";
        try {
            if (isUnsubscribe) {
                notificationService.unsubscribe(key, subscriber);
                if (!isReplica) {
                    replicate(client -> client.unsubscribeReplica(key, subscriber));
                }
            } else {
                notificationService.subscribe(key, subscriber);
                if (!isReplica) {
                    replicate(client -> client.subscribeReplica(key, subscriber));
                }
            }
            return responsePrefix + "subscribe_success " + key + " " + subscriber;
        } catch (Exception e) {
            return responsePrefix + "subscribe_error " + key + " " + subscriber;
        }
    }

    private boolean isServerNotResponsible(String keyHash) {
        String responsibleServerAddress = serverMetadata.ceilingValue(keyHash);
        return !address.equals(responsibleServerAddress);
    }

    private boolean isServerNotResponsibleForReplica(String keyHash) {
        return !serverMetadata.allowedToRead(keyHash).contains(address);
    }

    private void replicate(Consumer<KVClient> cmd) {
        if (serverMetadata.size() < 3) {
            return;
        }

        List<String> servers = serverMetadata.allowedToRead(addressHash);
        for (int i = 1; i < servers.size(); i++) {
            String[] serverAddressParts = servers.get(i).split(":");
            String replicaAddress = serverAddressParts[0];
            int replicaPort = Integer.parseInt(serverAddressParts[1]);
            replicaClients[i - 1].connectAndExecute(replicaAddress, replicaPort, cmd);
        }
    }
}
