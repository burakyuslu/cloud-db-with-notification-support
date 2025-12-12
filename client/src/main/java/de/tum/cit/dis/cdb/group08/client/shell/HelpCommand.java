package de.tum.cit.dis.cdb.group08.client.shell;

import org.jline.utils.AttributedString;
import org.jline.utils.AttributedStringBuilder;
import org.jline.utils.AttributedStyle;
import org.springframework.shell.boot.SpringShellProperties;
import org.springframework.shell.standard.ShellComponent;
import org.springframework.shell.standard.commands.Help;
import org.springframework.shell.style.TemplateExecutor;

import java.io.IOException;
import java.util.Arrays;

@ShellComponent
public class HelpCommand extends Help implements Help.Command {

    public HelpCommand(TemplateExecutor templateExecutor, SpringShellProperties properties) {
        super(templateExecutor);

        setShowGroups(false);
        setCommandTemplate(properties.getCommand().getHelp().getCommandTemplate());
        setCommandsTemplate(properties.getCommand().getHelp().getCommandsTemplate());
    }

    @Override
    public AttributedString help(String[] command) throws IOException {
        AttributedStringBuilder builder = new AttributedStringBuilder();
        if (command == null || command.length == 0) {
            builder.append("With this application, you can connect to a server and send messages. ")
                    .append("The application then displays any answers received from the server. It is meant to be used as an echo-client.")
                    .append(System.lineSeparator())
                    .append(System.lineSeparator());
        }

        try {
            builder.append(super.help(command))
                    .append("Enter 'help <COMMAND>' for more information about a specific command.");
            return builder.toAttributedString();
        } catch (IllegalArgumentException e) {
            return new AttributedString("Command " + Arrays.toString(command) + " not found",
                    AttributedStyle.DEFAULT.foreground(AttributedStyle.RED));
        }
    }
}
