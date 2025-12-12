package de.tum.cit.dis.cdb.group08.server.notification;

import de.tum.cit.dis.cdb.group08.common.exception.InvalidAddressException;
import de.tum.cit.dis.cdb.group08.common.log.LoggerConfig;
import de.tum.cit.dis.cdb.group08.common.network.TCPClient;
import de.tum.cit.dis.cdb.group08.server.exception.TupleDoesNotExistException;
import de.tum.cit.dis.cdb.group08.server.network.KVTCPServer;
import lombok.Data;
import lombok.extern.java.Log;

import java.util.Arrays;
import java.util.Collections;
import java.util.NavigableMap;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Log(topic = LoggerConfig.LOG_TOPIC)
public class NotificationService {

    private static final int THREAD_POOL_SIZE = 4;
    public static final String SUBSCRIPTION_METADATA_KEY = "__subscription_metadata";

    private final KVTCPServer server;
    private final NavigableMap<String, Set<AddressWrapper>> subscriptionMetadata = new ConcurrentSkipListMap<>();
    private final ExecutorService executor = Executors.newFixedThreadPool(THREAD_POOL_SIZE);

    public NotificationService(KVTCPServer server) {
        this.server = server;

        String metadata;
        try {
            metadata = server.getCacheManager().get(SUBSCRIPTION_METADATA_KEY);
        } catch (TupleDoesNotExistException e) {
            metadata = null;
        }

        if (metadata != null) {
            Arrays.stream(metadata.split("\r\n"))
                    .forEach(line -> {
                        String[] parts = line.split(" ");
                        Set<AddressWrapper> subscribers = Arrays.stream(parts)
                                .skip(1)
                                .map(AddressWrapper::new)
                                .collect(Collectors.toCollection(
                                        () -> Collections.newSetFromMap(new ConcurrentHashMap<>())));
                        subscriptionMetadata.put(parts[0], subscribers);
                    });
        }
    }

    public void subscribe(String key, String subscriber) {
        AddressWrapper address = new AddressWrapper(subscriber);
        subscriptionMetadata.compute(key, (k, v) -> {
            if (v == null) {
                v = Collections.newSetFromMap(new ConcurrentHashMap<>());
            }
            v.add(address);
            return v;
        });
        updateMetadataFile();
    }

    public void unsubscribe(String key, String subscriber) {
        AddressWrapper address = new AddressWrapper(subscriber);
        subscriptionMetadata.compute(key, (k, v) -> {
            if (v == null) {
                return null;
            }
            v.remove(address);
            if (v.isEmpty()) {
                return null;
            }
            return v;
        });
        updateMetadataFile();
    }

    public void publish(String operation, String key, String value) {
        subscriptionMetadata.getOrDefault(key, Set.of()).forEach(subscriber ->
                executor.execute(() -> {
                    TCPClient client = new TCPClient();
                    client.connect(subscriber.address, subscriber.port);
                    client.send("notification " + operation + " " + key + (value == null ? "" : " " + value));
                    client.disconnect();
                }));
    }

    public Set<String> getWatchedKeys(String fromHash, boolean fromInclusive, String toHash, boolean toInclusive) {
        return subscriptionMetadata.keySet().stream()
                .filter(key -> {
                    String keyHash = server.getMd5HashService().hash(key);
                    int compareFrom = keyHash.compareTo(fromHash);
                    int compareTo = keyHash.compareTo(toHash);

                    if (fromHash.compareTo(toHash) < 0) {
                        return (compareFrom >= 0 && (fromInclusive || compareFrom != 0)) &&
                                (compareTo <= 0 && (toInclusive || compareTo != 0));
                    } else {
                        return (compareFrom >= 0 && (fromInclusive || compareFrom != 0)) ||
                                (compareTo <= 0 && (toInclusive || compareTo != 0));
                    }
                })
                .collect(Collectors.toSet());
    }

    public Stream<String> getSubscriberAddresses(String key) {
        return subscriptionMetadata.getOrDefault(key, Set.of()).stream().map(AddressWrapper::toString);
    }

    private void updateMetadataFile() {
        String metadata = subscriptionMetadata.entrySet().stream()
                .map(entry -> entry.getKey() + " " + String.join(" ",
                        (Iterable<String>) () -> entry.getValue().stream().map(AddressWrapper::toString).iterator()))
                .collect(Collectors.joining("\r\n"));
        server.getCacheManager().put(SUBSCRIPTION_METADATA_KEY, metadata);
        log.info("Updated subscription metadata file with: " + metadata);
    }

    @Data
    private static class AddressWrapper {
        private final String address;
        private final int port;

        public AddressWrapper(String address) {
            String[] parts = address.split(":");
            if (parts.length > 2) {
                throw new InvalidAddressException(address);
            }

            this.address = parts[0];
            try {
                port = Integer.parseInt(parts[1]);
            } catch (NumberFormatException e) {
                throw new InvalidAddressException(address);
            }
        }

        @Override
        public String toString() {
            return address + ":" + port;
        }
    }

}
