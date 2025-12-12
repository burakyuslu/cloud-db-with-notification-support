package de.tum.cit.dis.cdb.group08.server;

import de.tum.cit.dis.cdb.group08.client.service.KVClientService;
import de.tum.cit.dis.cdb.group08.common.log.LoggerConfig;
import de.tum.cit.dis.cdb.group08.server.cache.DisplacementStrategy;
import lombok.extern.slf4j.Slf4j;
import org.jline.terminal.impl.DumbTerminal;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Slf4j(topic = LoggerConfig.LOG_TOPIC)
public class BenchmarkUtil {

    private BenchmarkUtil() {
    }

    public static List<ServerInstance> startServers(int count, DisplacementStrategy strategy, int cacheSize, int startPort, int ecsPort) {
        KVClientService kvClientService;
        try {
            kvClientService = new KVClientService(new DumbTerminal(System.in, System.out));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        List<ServerInstance> servers = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            servers.add(new ServerInstance(startPort + i, strategy, cacheSize, BenchmarkTest.ADDRESS, ecsPort));
            while (!kvClientService.isConnected()) {
                try {
                    kvClientService.connectAndGetWelcome(BenchmarkTest.ADDRESS, startPort + i);
                    kvClientService.keyrange();
                } catch (Exception e) {
                    log.info("Server #" + i + " is not up yet: " + e.getMessage());
                    if (kvClientService.isConnected()) {
                        kvClientService.disconnect();
                    }
                    try {
                        Thread.sleep(500);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
            log.info("Server #" + i + " is up");
            kvClientService.disconnect();
        }
        return servers;
    }

    public static void stopServers(List<ServerInstance> servers, ECSInstance ecsInstance) {
        for (int i = 0; i < servers.size(); i++) {
            servers.get(i).getKvTCPServer().shutdown();
            servers.get(i).deleteDirectory();
            log.info("Server #" + i + " shut down");
        }
        ecsInstance.getEcsTCPServer().shutdown();
        log.info("ECS shut down");
        for (var server : servers) {
            server.getThread().interrupt();
        }
        ecsInstance.getThread().interrupt();
    }
}
