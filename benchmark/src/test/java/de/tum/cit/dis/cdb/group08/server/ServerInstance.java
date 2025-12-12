package de.tum.cit.dis.cdb.group08.server;

import de.tum.cit.dis.cdb.group08.server.cache.*;
import de.tum.cit.dis.cdb.group08.server.file.FileManager;
import de.tum.cit.dis.cdb.group08.server.network.KVTCPServer;
import lombok.Data;
import org.springframework.util.FileSystemUtils;

import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;

@Data
public class ServerInstance {

    private final String address;
    private final int port;
    private final KVTCPServer kvTCPServer;
    private final Thread thread;
    private final Path dataPath;

    public ServerInstance(int port, DisplacementStrategy strategy, int cacheSize, String ecsAddress, int ecsPort) {
        this(BenchmarkTest.ADDRESS, port, strategy, cacheSize, ecsAddress, ecsPort);
    }

    public ServerInstance(String address, int port, DisplacementStrategy strategy, int cacheSize, String ecsAddress, int ecsPort) {
        this.address = address;
        this.port = port;

        try {
            dataPath = Files.createTempDirectory("server_data_" + port);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        FileManager fileManager = new FileManager(dataPath.toString());
        CacheManager<?> cacheManager = switch (strategy) {
            case FIFO -> new FIFOCacheManager(cacheSize, fileManager);
            case LRU -> new LRUCacheManager(cacheSize, fileManager);
            case LFU -> new LFUCacheManager(cacheSize, fileManager);
        };
        try {
            kvTCPServer = new KVTCPServer(InetAddress.getByName(address), port, ecsAddress, ecsPort, cacheManager);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        thread = new Thread(kvTCPServer::run);
        thread.start();
    }

    public void deleteDirectory() {
        FileSystemUtils.deleteRecursively(dataPath.toFile());
    }
}
