package de.tum.cit.dis.cdb.group08.common.network;

import de.tum.cit.dis.cdb.group08.common.exception.*;
import de.tum.cit.dis.cdb.group08.common.log.LoggerConfig;
import lombok.extern.java.Log;

import java.io.*;
import java.net.Socket;

@Log(topic = LoggerConfig.LOG_TOPIC)
public class TCPClient {

    private Socket socket;
    private BufferedReader reader;
    private BufferedWriter writer;

    public void connect(String address, int port) {
        if (isConnected()) {
            log.fine("Attempted to establish connection to the server while already connected to one.");
            throw new AlreadyConnectedToServerException();
        }

        log.fine("Attempting to connect to the server.");

        try {
            socket = new Socket(address, port);
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));
        } catch (IOException e) {
            log.severe("Error while connecting to server: " + e.getMessage());
            throw new ConnectionException(e);
        }

        log.info("Connection to the server established.");
    }

    public void disconnect() {
        log.fine("Attempting to disconnect.");
        ensureConnected();

        try {
            reader.close();
            writer.close();
            socket.close();
        } catch (IOException e) {
            log.severe("I/O error occurred when closing the socket: " + e.getMessage());
            throw new DisconnectionException(e);
        }

        socket = null;
        log.info("Disconnected from the server");
    }

    public boolean isConnected() {
        return socket != null;
    }

    public String getAddress() {
        ensureConnected();
        return socket.getInetAddress().getHostAddress();
    }

    public int getPort() {
        ensureConnected();
        return socket.getPort();
    }

    public void send(String message) {
        ensureConnected();

        log.info("Sending message: " + message);
        try {
            writer.write(message + "\r\n");
            writer.flush();
        } catch (IOException e) {
            log.severe("Exception thrown when attempting to send message!");
            throw new MessagingException("Error while sending a message", e);
        }
    }

    public String receiveString() {
        ensureConnected();
        String message;
        try {
            message = reader.readLine();
        } catch (IOException e) {
            log.severe("Error occurred when reading from input stream: " + e.getMessage());
            throw new MessagingException("Error while receiving the message", e);
        }
        if (message == null) {
            log.severe("End of network stream has been reached during receive method");
            throw new MessagingException("End of the network stream has been reached");
        }

        log.info("Received message: " + message);
        return message;
    }

    private void ensureConnected() {
        if (!isConnected()) {
            throw new NotConnectedToServerException();
        }
    }
}
