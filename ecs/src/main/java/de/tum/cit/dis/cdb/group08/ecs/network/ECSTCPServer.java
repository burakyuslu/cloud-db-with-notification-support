package de.tum.cit.dis.cdb.group08.ecs.network;

import de.tum.cit.dis.cdb.group08.common.log.CustomLogManager;
import de.tum.cit.dis.cdb.group08.common.log.LoggerConfig;
import de.tum.cit.dis.cdb.group08.common.md5.MD5HashService;
import de.tum.cit.dis.cdb.group08.common.model.Metadata;
import de.tum.cit.dis.cdb.group08.common.network.TCPServer;
import lombok.extern.java.Log;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Log(topic = LoggerConfig.LOG_TOPIC)
public class ECSTCPServer extends TCPServer {

    private static final UnaryOperator<String> ADDRESS_REGEX = groupPrefix -> "(?<" + groupPrefix + "Address>\\S+)";
    private static final String REGEX = "(?<registerCmd>register\\s+" + ADDRESS_REGEX.apply("register") + ")|" +
            "(?<dataTransferDoneCmd>data_transfer_done\\s+" + ADDRESS_REGEX.apply("dataTransferTo") + ")|" +
            "(?<deregisterCmd>deregister)";
    private static final Pattern PATTERN = Pattern.compile(REGEX);

    private final MD5HashService md5HashService = new MD5HashService();
    private final Metadata metadata = new Metadata();
    private final Object serverLeaveNotifier = new Object();
    private final Semaphore serverJoinLeaveSemaphore = new Semaphore(1, true);
    private final Map<String, Socket> serverAddrToSocketMap = new HashMap<>();
    private final Map<Socket, String> socketToServerAddrMap = new HashMap<>();

    public ECSTCPServer(InetAddress address, int port) throws IOException {
        super(address, port);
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
        log.info("Waiting for all servers to disconnect to shut down ECS.");
        while (!serverAddrToSocketMap.isEmpty()) {
            synchronized (serverLeaveNotifier) {
                try {
                    if (serverAddrToSocketMap.isEmpty()) {
                        break;
                    }
                    serverLeaveNotifier.wait();
                } catch (InterruptedException e) {
                    log.severe("Interrupted while waiting for all servers to disconnect: " + e.getMessage());
                    Thread.currentThread().interrupt();
                }
            }
        }
        log.info("All servers disconnected. Shutting down ECS.");
        super.shutdown();
    }

    @Override
    public void handleConnection(Socket socket) {
        // Do nothing
    }

    @Override
    public void handleDisconnection(Socket socket) {
        if (!socketToServerAddrMap.containsKey(socket)) {
            return;
        }

        log.warning("Server " + socketToServerAddrMap.get(socket) + " disconnected unexpectedly.");
        handleDeregister(socket, true);
    }

    @Override
    public String handleMessage(Socket socket, String message) {
        if (message == null || message.isBlank()) {
            log.fine("Message is blank. Send error.");
            return "error: message is blank";
        }

        Matcher matcher = PATTERN.matcher(message);
        if (!matcher.matches()) {
            log.fine("Message is not a valid command. Sending error.");
            return "error: message is not a valid command";
        }

        new Thread(() -> handleMessageInternal(matcher, socket)).start();
        return null;
    }

    private void handleMessageInternal(Matcher matcher, Socket socket) {
        if (matcher.group("registerCmd") != null) {
            String address = matcher.group("registerAddress");
            handleRegister(address, socket);
            return;
        }

        if (matcher.group("dataTransferDoneCmd") != null) {
            String toAddress = matcher.group("dataTransferToAddress");
            handleDataTransferDone(toAddress, socket);
            return;
        }

        // deregisterCmd
        handleDeregister(socket, false);
    }

    private void handleRegister(String address, Socket socket) {
        try {
            serverJoinLeaveSemaphore.acquire();
        } catch (InterruptedException e) {
            log.severe("ECS Thread interrupted");
            Thread.currentThread().interrupt();
        }

        // Update Metadata
        String hash = md5HashService.hash(address);
        metadata.add(hash, address);
        serverAddrToSocketMap.put(address, socket);
        socketToServerAddrMap.put(socket, address);

        // Send Metadata to new server
        sendMessage(socket, "metadata " + metadata);

        String successorAddress = metadata.higherValue(hash);
        if (successorAddress != null && !successorAddress.equals(address)) {
            // Update successor
            Socket successorSocket = serverAddrToSocketMap.get(successorAddress);
            sendMessage(successorSocket, "new_predecessor " + hash + " " + address);
        } else {
            serverJoinLeaveSemaphore.release();
        }
    }

    private void handleDataTransferDone(String toAddress, Socket socket) {
        String toHash = md5HashService.hash(toAddress);
        // Send Metadata update to all
        serverAddrToSocketMap.forEach((serverAddress, server) -> {
            if (serverAddress.equals(toAddress)) {
                return;
            }
            sendMessage(server, "metadata_update_add " + toHash + " " + toAddress);
        });

        // Release write lock
        sendMessage(socket, "release_write_lock");
        serverJoinLeaveSemaphore.release();
    }

    private void handleDeregister(Socket socket, boolean isUnexpected) {
        try {
            serverJoinLeaveSemaphore.acquire();
        } catch (InterruptedException e) {
            log.severe("ECS Thread interrupted");
            Thread.currentThread().interrupt();
        }

        // Update Metadata
        String address = socketToServerAddrMap.get(socket);
        String hash = md5HashService.hash(address);
        metadata.remove(hash);
        serverAddrToSocketMap.remove(address);
        socketToServerAddrMap.remove(socket);

        String successorAddress = metadata.higherValue(hash);
        if (successorAddress != null) {
            // Update successor first
            sendMessage(serverAddrToSocketMap.get(successorAddress), "metadata_update_remove " + hash);
        }

        serverAddrToSocketMap.forEach((serverAddress, server) -> {
            if (!serverAddress.equals(successorAddress)) {
                sendMessage(server, "metadata_update_remove " + hash);
            }
        });

        if (!isUnexpected) {
            sendMessage(socket, "shutdown");
        }
        serverJoinLeaveSemaphore.release();
        synchronized (serverLeaveNotifier) {
            serverLeaveNotifier.notifyAll();
        }
    }
}
