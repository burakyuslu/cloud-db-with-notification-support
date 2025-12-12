package de.tum.cit.dis.cdb.group08.server;

import de.tum.cit.dis.cdb.group08.ecs.network.ECSTCPServer;
import lombok.Data;

import java.io.IOException;
import java.net.InetAddress;

@Data
public class ECSInstance {

    private final String address;
    private final int port;
    private final ECSTCPServer ecsTCPServer;
    private final Thread thread;

    public ECSInstance(int port) {
        this(BenchmarkTest.ADDRESS, port);
    }

    public ECSInstance(String address, int port) {
        this.address = address;
        this.port = port;
        try {
            ecsTCPServer = new ECSTCPServer(InetAddress.getByName(address), port);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        thread = new Thread(ecsTCPServer::run);
        thread.start();
    }

}
