package de.tum.cit.dis.cdb.group08.client.config;

import lombok.extern.slf4j.Slf4j;
import org.jline.terminal.Terminal;
import org.jline.utils.AttributedStringBuilder;
import org.jline.utils.AttributedStyle;
import org.springframework.shell.CommandNotFound;
import org.springframework.shell.result.TerminalAwareResultHandler;
import org.springframework.shell.standard.commands.Help;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j(topic = "de.tum.cit.dis.cdb.group08.clientlog")
@Component
public class CommandNotFoundHandler extends TerminalAwareResultHandler<CommandNotFound> {

    private final Help help;

    public CommandNotFoundHandler(Help help, Terminal terminal) {
        super(terminal);
        this.help = help;
    }

    @Override
    public void doHandleResult(CommandNotFound result) {
        log.debug("Command not found: {}", result.getWords().get(0));

        AttributedStringBuilder builder = new AttributedStringBuilder()
                .append("Command not found: ", AttributedStyle.DEFAULT.foreground(AttributedStyle.RED))
                .append(result.getWords().get(0), AttributedStyle.DEFAULT.foreground(AttributedStyle.CYAN))
                .append(System.lineSeparator())
                .append(System.lineSeparator());

        try {
            builder.append(help.help(null));
            terminal.writer().println(builder.toAnsi(terminal));
        } catch (IOException e) {
            log.error("Could not print help text after invalid input command", e);
            throw new RuntimeException("Could not print help text after invalid input command", e);
        }
    }

}
