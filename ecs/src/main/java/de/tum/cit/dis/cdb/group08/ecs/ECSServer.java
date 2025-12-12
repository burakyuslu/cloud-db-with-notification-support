package de.tum.cit.dis.cdb.group08.ecs;

import de.tum.cit.dis.cdb.group08.common.log.LoggerConfig;
import de.tum.cit.dis.cdb.group08.ecs.network.ECSTCPServer;
import org.apache.commons.cli.*;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.logging.Logger;

public class ECSServer {
    public static void main(String[] args) throws ParseException {
        Options options = new Options();
        options.addOption(Option.builder().option("p").hasArg().required().build());
        options.addOption(Option.builder().option("a").hasArg().build());
        options.addOption(Option.builder().option("ll").hasArg().build());
        options.addOption(Option.builder().option("l").hasArg().build());

        CommandLine cmd = new DefaultParser().parse(options, args);
        int port = Integer.parseInt(cmd.getOptionValue("p"));

        String logLevel = cmd.hasOption("ll") ? cmd.getOptionValue("ll").toUpperCase() : "FINE";
        String logFile = cmd.hasOption("l") ? cmd.getOptionValue("l") : "./ecs-server.log";
        Logger log = LoggerConfig.configureLogger(logLevel, logFile);

        String addressStr = cmd.hasOption("a") ? cmd.getOptionValue("a") : "127.0.0.1";
        InetAddress address;
        try {
            address = InetAddress.getByName(addressStr);
        } catch (UnknownHostException e) {
            log.severe("Address configuration for host failed: " + e.getMessage());
            return;
        }

        // Start server
        try {
            new ECSTCPServer(address, port).run();
        } catch (IOException e) {
            log.severe("I/O error occurred while starting server: " + e.getMessage());
        }
    }
}
