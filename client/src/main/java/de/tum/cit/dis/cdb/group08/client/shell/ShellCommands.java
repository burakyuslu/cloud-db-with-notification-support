package de.tum.cit.dis.cdb.group08.client.shell;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import de.tum.cit.dis.cdb.group08.client.config.ShellConfig;
import de.tum.cit.dis.cdb.group08.client.service.KVClientService;
import de.tum.cit.dis.cdb.group08.common.exception.AlreadyConnectedToServerException;
import de.tum.cit.dis.cdb.group08.common.exception.CloudDBException;
import de.tum.cit.dis.cdb.group08.common.exception.NotConnectedToServerException;
import de.tum.cit.dis.cdb.group08.common.model.PutTupleResult;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.LoggerFactory;
import org.springframework.shell.ExitRequest;
import org.springframework.shell.standard.ShellComponent;
import org.springframework.shell.standard.ShellMethod;
import org.springframework.shell.standard.ShellOption;

@ShellComponent
@Slf4j(topic = "de.tum.cit.dis.cdb.group08.clientlog")
@RequiredArgsConstructor
public class ShellCommands {

    private final KVClientService kvClientService;

    @PostConstruct
    private void init() {
        logLevel("warn");
    }

    @ShellMethod("Establishes connection to the given address at the specified port.")
    public String connect(@ShellOption(help = "Hostname or IP address of the echo server.") String addrs,
                          @ShellOption(help = "The port of the echo service on the respective server.") int port) {
        if (kvClientService.isConnected()) {
            throw new AlreadyConnectedToServerException();
        }

        kvClientService.connect(addrs, port);
        log.debug("Connection established. Waiting for server response");
        String response = kvClientService.receiveString();
        return ShellConfig.PROMPT + response;
    }

    @ShellMethod("Disconnects and terminates the currently established connection.")
    public String disconnect() {
        if (!kvClientService.isConnected()) {
            throw new NotConnectedToServerException();
        }

        String address = kvClientService.getAddress();
        int port = kvClientService.getPort();
        kvClientService.disconnect();
        return "Connection terminated :" + address + " / " + port;
    }


    @ShellMethod("Sends the message over established connection.")
    public String send(@ShellOption(help = "Sequence of UTF-8 encoded characters that correspond to the application-specific protocol.") String message) {
        if (!kvClientService.isConnected()) {
            throw new NotConnectedToServerException();
        }

        kvClientService.send(message);
        return kvClientService.receiveString();
    }

    @ShellMethod(value = "Sets the logger to the specified log level.", key = "logLevel")
    public String logLevel(@ShellOption(help = "one of the log levels") String level) {
        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        Logger logger = context.getLogger("de.tum.cit.dis.cdb.group08");
        Level newLevel = Level.toLevel(level, null);
        if (newLevel == null) {
            return "Invalid log level: " + level;
        }

        Level oldLevel = logger.getLevel();
        logger.setLevel(newLevel);
        return "loglevel set from " + oldLevel + " to " + level;
    }

    @ShellMethod("Terminates the connection and exits the program.")
    public String quit() {
        if (kvClientService.isConnected()) {
            log.debug("Terminate called while connected to the server. Disconnecting...");
            kvClientService.disconnect();
        }

        throw new ExitRequest();
    }

    @ShellMethod("Puts the key-value pair to the database.")
    public String put(@ShellOption(help = "UTF-8 encoded string. (No spaces and newline characters)") String key,
                      @ShellOption(help = "UTF-8 encoded string. (No newline characters)") String value) {
        if (!kvClientService.isConnected()) {
            throw new NotConnectedToServerException();
        }

        if (value != null) {
            PutTupleResult resultOfCommand;
            try {
                resultOfCommand = kvClientService.put(key, value);
            } catch (CloudDBException e) {
                return "Error while attempting to add to the database! The key-value pair could not be added.\nServer Response: " + e.getMessage();
            }

            if (resultOfCommand == PutTupleResult.CREATED) {
                return "The key-value pair has been successfully added to the database.\nServer Response: put_success " + key + " " + value;
            } else if (resultOfCommand == PutTupleResult.UPDATED) {
                return "The key-value pair has been updated successfully.\nServer Response: put_update " + key + " " + value;
            } else {
                log.warn("Put failed without throwing exceptions!");
                return "Server response timed out...";
            }

        } else {
            try {
                kvClientService.delete(key);
            } catch (CloudDBException e) {
                return "Error while attempting to delete the key-value pair from the database! Please check that you've entered the key correctly.\nServer Response: " + e.getMessage();
            }

            return "The corresponding key-value pair has been successfully deleted from the database.\nServer Response: delete_success " + key;
        }
    }

    @ShellMethod("Deletes the  key-value pair from the database.")
    public String delete(@ShellOption(help = "Command should be typed in the form: delete \"key\"") String userInput) {

        if (!kvClientService.isConnected()) {
            throw new NotConnectedToServerException();
        }

        try {
            kvClientService.delete(userInput);
        } catch (CloudDBException e) {
            return "Error while attempting to delete the key-value pair from the database! Please check that you've entered the key correctly.\nServer response: " + e.getMessage();
        }


        return "The corresponding key-value pair has been successfully deleted from the database.\nServer Response: delete_success " + userInput;
    }

    @ShellMethod("Gets the value corresponding to the key from the database.")
    public String get(@ShellOption(help = "Command should be typed in the form: get \"key\"") String userInput) {

        if (!kvClientService.isConnected()) {
            throw new NotConnectedToServerException();
        }

        String value;
        try {
            value = kvClientService.get(userInput);
        } catch (CloudDBException e) {
            return "Error while attempting to execute the get command. Please check that you've entered the key correctly.\nServer Response: " + e.getMessage();
        }
        return "The get command executed successfully. key: " + userInput + " value: " + value +
                "\nServer Response: get_success " + userInput + " " + value;
    }

    @ShellMethod("Subscribes given address to the key for updates.")
    public String subscribe(@ShellOption(help = "UTF-8 encoded string. (No spaces and newline characters)") String key,
                            @ShellOption(help = "The address which needs to be informed about updates") String address) {
        if (!kvClientService.isConnected()) {
            throw new NotConnectedToServerException();
        }

        try {
            kvClientService.subscribe(key, address);
            return "Subscription successful!";
        } catch (CloudDBException e) {
            return "Error while attempting to subscribe to the key: " + e.getMessage();
        }
    }

    @ShellMethod("Unsubscribes given address from the key for updates.")
    public String unsubscribe(@ShellOption(help = "UTF-8 encoded string. (No spaces and newline characters)") String key,
                              @ShellOption(help = "The address which was being informed about updates") String address) {
        if (!kvClientService.isConnected()) {
            throw new NotConnectedToServerException();
        }

        try {
            kvClientService.unsubscribe(key, address);
            return "Unsubscription successful!";
        } catch (CloudDBException e) {
            return "Error while attempting to unsubscribe from the key: " + e.getMessage();
        }
    }
}
