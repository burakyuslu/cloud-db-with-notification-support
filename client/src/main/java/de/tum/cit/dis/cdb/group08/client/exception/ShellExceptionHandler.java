package de.tum.cit.dis.cdb.group08.client.exception;

import de.tum.cit.dis.cdb.group08.common.exception.CloudDBException;
import org.jline.utils.AttributedString;
import org.jline.utils.AttributedStyle;
import org.springframework.core.convert.ConversionFailedException;
import org.springframework.shell.command.CommandExceptionResolver;
import org.springframework.shell.command.CommandHandlingResult;
import org.springframework.stereotype.Component;

@Component
public class ShellExceptionHandler implements CommandExceptionResolver {

    @Override
    public CommandHandlingResult resolve(Exception e) {
        if (e instanceof CloudDBException ex) {
            return handle(ex);
        }
        if (e instanceof ConversionFailedException ex) {
            return handle(ex);
        }
        return null;
    }

    private CommandHandlingResult handle(CloudDBException e) {
        return createRedResult(e.getMessage());
    }

    private CommandHandlingResult handle(ConversionFailedException e) {
        return createRedResult(e.getMessage());
    }

    private CommandHandlingResult createRedResult(String message) {
        return CommandHandlingResult.of(new AttributedString(message + System.lineSeparator(),
                AttributedStyle.DEFAULT.foreground(AttributedStyle.RED)).toAnsi());
    }

}
