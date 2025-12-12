package de.tum.cit.dis.cdb.group08.server.network;

import de.tum.cit.dis.cdb.group08.common.exception.MessagingException;
import de.tum.cit.dis.cdb.group08.common.log.LoggerConfig;
import de.tum.cit.dis.cdb.group08.common.model.Metadata;
import de.tum.cit.dis.cdb.group08.common.network.KVClient;
import de.tum.cit.dis.cdb.group08.common.network.TCPClient;
import de.tum.cit.dis.cdb.group08.server.exception.CloudDBServerException;
import de.tum.cit.dis.cdb.group08.server.exception.TupleDoesNotExistException;
import de.tum.cit.dis.cdb.group08.server.model.ServerState;
import lombok.extern.java.Log;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Log(topic = LoggerConfig.LOG_TOPIC)
public class ECSClient extends TCPClient implements Runnable {

    private static final UnaryOperator<String> HASH_REGEX = groupPrefix -> "(?<" + groupPrefix + "Hash>[A-F0-9]{32})";
    private static final UnaryOperator<String> ADDRESS_REGEX = groupPrefix -> "(?<" + groupPrefix + "Address>\\S+)";
    private static final String MESSAGE_REGEX = "(?<metadataCmd>metadata\\s(?<metadata>.*))|" +
            "(?<newPredecessorCmd>new_predecessor\\s"
            + HASH_REGEX.apply("newPredecessor") + "\\s" + ADDRESS_REGEX.apply("newPredecessor") + ")|" +
            "(?<metadataUpdateAddCmd>metadata_update_add\\s"
            + HASH_REGEX.apply("metadataAdd") + "\\s" + ADDRESS_REGEX.apply("metadataAdd") + ")|" +
            "(?<releaseWriteLock>release_write_lock)|" +
            "(?<metadataUpdateRemoveCmd>metadata_update_remove\\s" + HASH_REGEX.apply("metadataRemove") + ")|" +
            "(?<shutdownCmd>shutdown)";
    private static final Pattern MESSAGE_PATTERN = Pattern.compile(MESSAGE_REGEX);

    private final KVTCPServer server;

    private final Object shutdownSync = new Object();
    private volatile boolean shutdown = false;

    public ECSClient(KVTCPServer server) {
        super();
        this.server = server;
    }

    @Override
    public void connect(String address, int port) {
        super.connect(address, port);
        new Thread(this).start();
    }

    @Override
    public void run() {
        while (!shutdown) {
            String message;
            try {
                message = receiveString();
            } catch (MessagingException e) {
                log.warning("Could not receive message: " + e.getMessage());
                continue;
            }
            handleMessage(message);
        }
    }

    private void handleMessage(String message) {
        Matcher matcher = MESSAGE_PATTERN.matcher(message);
        if (!matcher.matches()) {
            throw new CloudDBServerException("Could not parse ECS message: " + message);
        }

        if (matcher.group("metadataCmd") != null) {
            String metadata = matcher.group("metadata");
            server.setServerMetadata(new Metadata(metadata));
            server.setState(ServerState.RUNNING);
            return;
        }

        if (matcher.group("newPredecessorCmd") != null) {
            String newPredecessorHash = matcher.group("newPredecessorHash");
            String newPredecessorAddress = matcher.group("newPredecessorAddress");
            handleNewPredecessor(newPredecessorHash, newPredecessorAddress);
            return;
        }

        if (matcher.group("metadataUpdateAddCmd") != null) {
            String metadataAddHash = matcher.group("metadataAddHash");
            String metadataAddAddress = matcher.group("metadataAddAddress");
            server.getServerMetadata().add(metadataAddHash, metadataAddAddress);
            if (server.getServerMetadata().size() == 3) {
                replicateAll();
            } else if (server.getServerMetadata().allowedToRead(server.getAddressHash()).contains(metadataAddAddress)) {
                replicateAll(List.of(metadataAddAddress));
            }
            return;
        }

        if (matcher.group("releaseWriteLock") != null) {
            server.setState(ServerState.RUNNING);
            return;
        }

        if (matcher.group("metadataUpdateRemoveCmd") != null) {
            String metadataRemoveHash = matcher.group("metadataRemoveHash");
            handleMetadataUpdateRemove(metadataRemoveHash);
            return;
        }

        if (matcher.group("shutdownCmd") != null) {
            shutdown = true;
            synchronized (shutdownSync) {
                shutdownSync.notifyAll();
            }
            return;
        }

        throw new CloudDBServerException("Not implemented yet");
    }

    private void handleNewPredecessor(String newPredecessorHash, String newPredecessorAddress) {
        server.setState(ServerState.WRITE_LOCKED);

        KVClient newPredecessorClient = new KVClient();
        String[] newPredecessorAddressParts = newPredecessorAddress.split(":");
        newPredecessorClient.connectAndGetWelcome(newPredecessorAddressParts[0],
                Integer.parseInt(newPredecessorAddressParts[1]));

        server.getValueMetadata()
                .getValuesInKeyRange(server.getAddressHash(), false, newPredecessorHash, true)
                .forEach(key -> {
                    try {
                        String value = server.getCacheManager().get(key);
                        newPredecessorClient.put(key, value);
                    } catch (TupleDoesNotExistException e) {
                        log.severe("Could not transfer value to new predecessor: " + e.getMessage());
                    }
                });
        server.getNotificationService().getWatchedKeys(server.getAddressHash(), false, newPredecessorHash, true)
                .forEach(key -> server.getNotificationService().getSubscriberAddresses(key)
                        .forEach(address -> newPredecessorClient.subscribe(key, address)));
        newPredecessorClient.disconnect();

        dataTransferDone(newPredecessorAddress);
    }

    private void handleMetadataUpdateRemove(String metadataRemoveHash) {
        var replicasOfRemovedServer = server.getServerMetadata().allowedToRead(metadataRemoveHash);
        boolean isPredecessor = replicasOfRemovedServer.size() > 1
                && replicasOfRemovedServer.get(1).equals(server.getAddress());

        var allowedToRead = server.getServerMetadata().allowedToRead(server.getAddressHash());
        server.getServerMetadata().remove(metadataRemoveHash);
        List<String> newAllowedToRead = new ArrayList<>(
                server.getServerMetadata().allowedToRead(server.getAddressHash()));

        if (isPredecessor && newAllowedToRead.size() >= 3) {
            String predecessorHashOfRemovedServer = server.getServerMetadata().lowerKey(metadataRemoveHash);
            replicateKeys(List.of(newAllowedToRead.get(2)),
                    predecessorHashOfRemovedServer, false, metadataRemoveHash, true);
        }

        if (server.getServerMetadata().size() >= 3 && newAllowedToRead.removeAll(allowedToRead)) {
            replicateAll(newAllowedToRead);
        }
    }

    public void register(String address) {
        send("register " + address);
    }

    public void dataTransferDone(String toAddress) {
        send("data_transfer_done " + toAddress);
    }

    public void deregister() {
        send("deregister");

        synchronized (shutdownSync) {
            while (!shutdown) {
                try {
                    shutdownSync.wait();
                } catch (InterruptedException e) {
                    log.severe("Could not wait for shutdown: " + e.getMessage());
                    Thread.currentThread().interrupt();
                }
            }
        }
        log.info("Shutdown allowed by ECS.");
        disconnect();
    }

    private void replicateAll() {
        if (server.getServerMetadata().size() < 3) {
            return;
        }

        List<String> servers = server.getServerMetadata().allowedToRead(server.getAddressHash());
        replicateAll(servers.subList(1, servers.size()));
    }

    private void replicateAll(List<String> addresses) {
        String predecessorHash = server.getServerMetadata().lowerKey(server.getAddressHash());
        replicateKeys(addresses, predecessorHash, false, server.getAddressHash(), true);
    }

    private void replicateKeys(List<String> addresses, String fromKey, boolean fromInclusive, String toKey, boolean toInclusive) {
        var keys = server.getValueMetadata().getValuesInKeyRange(fromKey, fromInclusive, toKey, toInclusive);
        var watchedKeys = server.getNotificationService().getWatchedKeys(fromKey, fromInclusive, toKey, toInclusive);
        if (server.getServerMetadata().size() < 3 || addresses.isEmpty() || (keys.isEmpty() && watchedKeys.isEmpty())) {
            return;
        }

        List<Consumer<KVClient>> operations = keys.stream()
                .map(key -> {
                    try {
                        String value = server.getCacheManager().get(key);
                        return (Consumer<KVClient>) client -> client.putReplica(key, value);
                    } catch (TupleDoesNotExistException e) {
                        log.warning("Could not replicate value for key " + key + " to " + addresses + ": " + e);
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(ArrayList::new));
        watchedKeys.forEach(key ->
                server.getNotificationService().getSubscriberAddresses(key).forEach(address ->
                        operations.add(client -> client.subscribeReplica(key, address))));

        if (operations.isEmpty()) {
            return;
        }

        addresses.forEach(address -> {
            KVClient client = new KVClient();
            String[] addressParts = address.split(":");
            client.connectAndGetWelcome(addressParts[0], Integer.parseInt(addressParts[1]));
            operations.forEach(operation -> operation.accept(client));
            client.disconnect();
        });
    }
}
