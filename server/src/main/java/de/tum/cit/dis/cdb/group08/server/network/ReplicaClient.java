package de.tum.cit.dis.cdb.group08.server.network;

import de.tum.cit.dis.cdb.group08.common.network.KVClient;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class ReplicaClient {
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final KVClient kvClient = new KVClient();

    public void shutdown() throws InterruptedException {
        executorService.shutdown();
        while (!executorService.awaitTermination(10, TimeUnit.SECONDS)) ;
        if (kvClient.isConnected()) {
            kvClient.disconnect();
        }
    }

    public void connectAndExecute(String replicaAddress, int replicaPort, Consumer<KVClient> cmd) {
        executorService.execute(() -> {
            if (kvClient.isConnected() &&
                    (!replicaAddress.equals(kvClient.getAddress()) || replicaPort != kvClient.getPort())) {
                kvClient.disconnect();
            }
            if (!kvClient.isConnected()) {
                kvClient.connectAndGetWelcome(replicaAddress, replicaPort);
            }

            cmd.accept(kvClient);
        });
    }
}
