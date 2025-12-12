package de.tum.cit.dis.cdb.group08.client.service;

import de.tum.cit.dis.cdb.group08.common.exception.*;
import de.tum.cit.dis.cdb.group08.common.md5.MD5HashService;
import de.tum.cit.dis.cdb.group08.common.model.Metadata;
import de.tum.cit.dis.cdb.group08.common.model.PutTupleResult;
import de.tum.cit.dis.cdb.group08.common.network.KVClient;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jline.terminal.Terminal;
import org.springframework.stereotype.Service;

import java.util.Random;
import java.util.function.Supplier;

@RequiredArgsConstructor
@Slf4j(topic = "de.tum.cit.dis.cdb.group08.clientlog")
@Service
public class KVClientService extends KVClient {

    private static final int EBWJ_MAX_RETRIES = 5; // Maximum number of retries
    private static final int EBWJ_BASE_DELAY_MS = 1000; // Initial delay in milliseconds
    private static final double EBWJ_BACKOFF_MULTIPLIER = 2.0; // Back-off multiplier
    private static final double EBWJ_JITTER_FACTOR = 0.5; // Jitter factor (0.0 - 1.0)
    private static final Random random = new Random();

    private final Terminal terminal;

    private Metadata metadata = new Metadata();

    private final MD5HashService md5HashService = new MD5HashService();

    @PreDestroy
    private void shutdown() {
        log.trace("Shutdown method called.");
        terminal.writer().println("Shutting down the client...");
        terminal.flush();

        if (isConnected()) {
            disconnect();
        }
    }

    @Override
    public String get(String key) {
        return executeCommandWithReplicas(key, () -> super.get(key));
    }

    @Override
    public void delete(String key) {
        executeCommand(key, () -> {
            super.delete(key);
            return 0;
        });
    }

    @Override
    public void subscribe(String key, String value) {
        executeCommand(key, () -> {
            super.subscribe(key, value);
            return 0;
        });
    }

    @Override
    public void unsubscribe(String key, String value) {
        executeCommand(key, () -> {
            super.unsubscribe(key, value);
            return 0;
        });
    }

    @Override
    public PutTupleResult put(String key, String value) {
        return executeCommand(key, () -> super.put(key, value));
    }

    @Override
    public Metadata keyrange() {
        return executeCommand("", super::keyrange);
    }

    @Override
    public Metadata keyrangeRead() {
        return executeCommand("", super::keyrangeRead);
    }

    private <T> T executeCommand(String key, Supplier<T> command) {
        return executeCommand(key, command, false, 0);
    }

    private <T> T executeCommandWithReplicas(String key, Supplier<T> command) {
        return executeCommand(key, command, true, 0);
    }

    private <T> T executeCommand(String key, Supplier<T> command, boolean canUseReplica, int tries) {
        try {
            return command.get();
        } catch (ServerStoppedException | ServerWriteLockException e) {
            if (tries > EBWJ_MAX_RETRIES) {
                throw new CloudDBException("Max retries " + EBWJ_MAX_RETRIES + " exceeded");
            }

            tries++;
            long delay = calculateDelay(tries);

            try {
                Thread.sleep(delay);
            } catch (InterruptedException e1) {
                log.warn("Thread interrupted");
                Thread.currentThread().interrupt();
            }
            return executeCommand(key, command, canUseReplica, tries);
        } catch (ServerNotResponsibleException e) {
            metadata = keyrange();
            connectToResponsibleServer(key, canUseReplica);
            return executeCommand(key, command, canUseReplica, 0);
        } catch (MessagingException e) {
            connectToResponsibleServer(key, canUseReplica);
            return executeCommand(key, command, canUseReplica, 0);
        }
    }

    private static long calculateDelay(int retries) {
        double backoffTime = Math.pow(EBWJ_BACKOFF_MULTIPLIER, retries) * EBWJ_BASE_DELAY_MS;
        double jitter = EBWJ_JITTER_FACTOR * backoffTime;
        double minDelay = backoffTime - jitter;
        double maxDelay = backoffTime + jitter;
        return (long) (minDelay + random.nextDouble() * (maxDelay - minDelay));
    }

    private void connectToResponsibleServer(String key, boolean canUseReplica) {
        if (isConnected()) {
            disconnect();
        }
        String hash = md5HashService.hash(key);
        String serverData;
        if (canUseReplica) {
            var replicas = metadata.allowedToRead(hash);
            serverData = replicas.get(random.nextInt(replicas.size()));
        } else {
            serverData = metadata.ceilingValue(hash);
        }
        String serverAddress = serverData.split(":")[0];
        int port = Integer.parseInt(serverData.split(":")[1]);
        try {
            connectAndGetWelcome(serverAddress, port);
        } catch (ConnectionException e) {
            log.warn("Could not connect to server: " + e.getMessage());
            String serverHash = md5HashService.hash(serverData);
            metadata.remove(serverHash);
            connectToResponsibleServer(key, canUseReplica);
        }
    }

}
