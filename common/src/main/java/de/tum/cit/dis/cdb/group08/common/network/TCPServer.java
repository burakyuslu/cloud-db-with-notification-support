package de.tum.cit.dis.cdb.group08.common.network;

import de.tum.cit.dis.cdb.group08.common.log.LoggerConfig;
import lombok.Synchronized;
import lombok.extern.java.Log;

import java.io.*;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketAddress;
import java.util.*;

@Log(topic = LoggerConfig.LOG_TOPIC)
public abstract class TCPServer {

    private final ServerSocket serverSocket;
    private final Map<SocketAddress, BufferedWriter> socketAddrToWriterMap = Collections.synchronizedMap(
            new HashMap<>());
    private final List<Thread> connectionThreads = Collections.synchronizedList(new ArrayList<>());

    protected TCPServer(InetAddress address, int port) throws IOException {
        this.serverSocket = new ServerSocket(port, 50, address);
    }

    public void shutdown() {
        try {
            serverSocket.close();
        } catch (IOException e) {
            log.warning("Could not close server socket: " + e.getMessage());
        }
        connectionThreads.forEach(Thread::interrupt);
        connectionThreads.clear();
        socketAddrToWriterMap.clear();
    }

    public void run() {
        log.info("Server listening for connections...");
        while (true) {
            Socket socket;
            try {
                socket = serverSocket.accept();
            } catch (IOException e) {
                break;
            }
            log.info("New client connected: " + socket.getRemoteSocketAddress());

            Thread connectionThread = new Thread(() -> listenForMessages(socket));
            connectionThread.start();
            connectionThreads.add(connectionThread);
        }
    }

    private void listenForMessages(Socket socket) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()))) {
            socketAddrToWriterMap.put(socket.getRemoteSocketAddress(), writer);
            handleConnection(socket);
            log.fine("Listening for messages from " + socket.getRemoteSocketAddress());
            while (true) {
                String line;
                try {
                    line = reader.readLine();
                } catch (IOException e) {
                    return;
                }
                if (line == null) {
                    return;
                }
                log.info("Received message from " + socket.getRemoteSocketAddress() + ": " + line);

                String response = handleMessage(socket, line);
                if (response != null) {
                    log.fine("Sending response message to " + socket.getRemoteSocketAddress() + ": " + response);
                    writeMessage(writer, response);
                }
            }
        } catch (IOException e) {
            log.fine("Could not open socket streams: " + e.getMessage());
        } finally {
            socketAddrToWriterMap.remove(socket.getRemoteSocketAddress());
            log.info("Client disconnected: " + socket.getRemoteSocketAddress());
            handleDisconnection(socket);
        }
    }

    public void sendMessage(Socket socket, String message) {
        BufferedWriter writer = socketAddrToWriterMap.get(socket.getRemoteSocketAddress());
        if (writer == null) {
            log.warning(
                    "Could not send message " + message + " to " + socket.getRemoteSocketAddress() + ": no connection");
            return;
        }

        writeMessage(writer, message);
    }

    @Synchronized
    private static void writeMessage(BufferedWriter writer, String response) {
        try {
            log.info("Sending message: " + response);
            writer.write(response + "\r\n");
            writer.flush();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public abstract void handleConnection(Socket socket);

    public abstract String handleMessage(Socket socket, String message);

    public abstract void handleDisconnection(Socket socket);

}
