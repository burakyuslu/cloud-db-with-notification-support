package de.tum.cit.dis.cdb.group08.server;

import de.tum.cit.dis.cdb.group08.common.log.LoggerConfig;
import de.tum.cit.dis.cdb.group08.server.cache.*;
import de.tum.cit.dis.cdb.group08.server.file.FileManager;
import de.tum.cit.dis.cdb.group08.server.network.KVTCPServer;
import org.apache.commons.cli.*;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.logging.Logger;

public class KVServer {
    public static void main(String[] args) throws ParseException {
        Options options = new Options();
        options.addOption(Option.builder().option("p").hasArg().required().build());
        options.addOption(Option.builder().option("a").hasArg().build());
        options.addOption(Option.builder().option("d").hasArg().required().build());
        options.addOption(Option.builder().option("c").hasArg().required().build());
        options.addOption(Option.builder().option("s").hasArg().required().build());
        options.addOption(Option.builder().option("ll").hasArg().build());
        options.addOption(Option.builder().option("l").hasArg().build());
        options.addOption(Option.builder().option("b").hasArg().required().build());

        CommandLine cmd = new DefaultParser().parse(options, args);
        int port = Integer.parseInt(cmd.getOptionValue("p"));
        String directory = cmd.getOptionValue("d");
        int cacheSize = Integer.parseInt(cmd.getOptionValue("c"));
        DisplacementStrategy cacheStrategy = DisplacementStrategy.valueOf(cmd.getOptionValue("s"));

        String logLevel = cmd.hasOption("ll") ? cmd.getOptionValue("ll").toUpperCase() : "FINE";
        String logFile = cmd.hasOption("l") ? cmd.getOptionValue("l") : "./server.log";
        Logger log = LoggerConfig.configureLogger(logLevel, logFile);

        String addressStr = cmd.hasOption("a") ? cmd.getOptionValue("a") : "127.0.0.1";
        InetAddress address;
        try {
            address = InetAddress.getByName(addressStr);
        } catch (UnknownHostException e) {
            log.severe("Address configuration for host failed: " + e.getMessage());
            return;
        }

        String ecsAddress;
        int ecsPort;
        try {
            String[] ecsAddressParts = cmd.getOptionValue("b").split(":");
            ecsAddress = ecsAddressParts[0];
            ecsPort = Integer.parseInt(ecsAddressParts[1]);
        } catch (Exception e) {
            log.severe("ECS address configuration failed: " + e.getMessage());
            return;
        }

        FileManager fileManager = new FileManager(directory);
        CacheManager<?> cacheManager = switch (cacheStrategy) {
            case FIFO -> new FIFOCacheManager(cacheSize, fileManager);
            case LRU -> new LRUCacheManager(cacheSize, fileManager);
            case LFU -> new LFUCacheManager(cacheSize, fileManager);
        };

        try {
            new KVTCPServer(address, port, ecsAddress, ecsPort, cacheManager).run();
        } catch (IOException e) {
            log.severe("I/O error occurred while starting server: " + e.getMessage());
        }
    }
}
