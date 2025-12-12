package de.tum.cit.dis.cdb.group08.server.util;

import lombok.RequiredArgsConstructor;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

@RequiredArgsConstructor
public class TCPClientService {


    private Socket socket;
    private InputStream inputStream;
    private OutputStream outputStream;


    public void connect(String address, int port) {

        try {
            socket = new Socket(address, port);
            inputStream = socket.getInputStream();
            outputStream = socket.getOutputStream();
        } catch (IOException e) {
            e.getStackTrace();
        }

    }

    public void disconnect() {
        disconnectInternal();
    }

    private void disconnectInternal() {
        try {
            socket.close();
        } catch (IOException e) {
            System.out.println(e.getMessage());

        }

        socket = null;
    }


    public void send(String message) {
        send(message.getBytes(StandardCharsets.UTF_8));
    }

    private void send(byte[] message) {

        try {
            outputStream.write(message);
            outputStream.flush();
        } catch (IOException e) {
            System.out.println(e.getMessage());
        }
    }

    private byte[] receive() {

        byte[] bufferArray = new byte[4096];
        int bytesLength = 0;
        try {
            bytesLength = inputStream.read(bufferArray);
        } catch (IOException e) {
            System.out.println(e.getMessage());
        }

        if (bytesLength == -1) {
            return null;
        }

        return Arrays.copyOfRange(bufferArray, 0, bytesLength);
    }

    public String receiveString() {
        return new String(receive(), StandardCharsets.UTF_8);
    }


}
