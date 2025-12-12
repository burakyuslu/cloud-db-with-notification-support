package de.tum.cit.dis.cdb.group08.client.config;

import de.tum.cit.dis.cdb.group08.client.exception.ShellExceptionHandler;
import de.tum.cit.dis.cdb.group08.client.shell.ShellCommands;
import lombok.extern.slf4j.Slf4j;
import org.jline.terminal.Terminal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.shell.Input;
import org.springframework.shell.ResultHandlerService;
import org.springframework.shell.Shell;
import org.springframework.shell.command.CommandCatalog;
import org.springframework.shell.command.CommandHandlingResult;
import org.springframework.shell.config.ShellConversionServiceSupplier;
import org.springframework.shell.context.ShellContext;
import org.springframework.shell.exit.ExitCodeMappings;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Primary
@Slf4j(topic = "de.tum.cit.dis.cdb.group08.clientlog")
public class CustomShell extends Shell {

    private final ShellCommands shellCommands;
    private final Terminal terminal;
    private final ShellExceptionHandler shellExceptionHandler;

    @Autowired
    public CustomShell(ResultHandlerService resultHandlerService, CommandCatalog commandRegistry, Terminal terminal,
                       ShellContext shellContext, ExitCodeMappings exitCodeMappings, ShellConversionServiceSupplier shellConversionServiceSupplier,
                       ShellCommands shellCommands, ShellExceptionHandler shellExceptionHandler) {
        super(resultHandlerService, commandRegistry, terminal, shellContext, exitCodeMappings);
        setConversionService(shellConversionServiceSupplier.get());

        this.shellCommands = shellCommands;
        this.terminal = terminal;
        this.shellExceptionHandler = shellExceptionHandler;
    }

    @Override
    protected Object evaluate(Input input) {
        String raw = input.rawText();
        if (raw.startsWith("put")) {
            Pattern pattern = Pattern.compile("put\\s+(?<key>\\S+)(\\s(?<value>[^\\r\\n]+))?");
            Matcher matcher = pattern.matcher(raw);
            if (!matcher.matches()) {
                return super.evaluate(input);
            }

            String key = matcher.group("key");
            String value = matcher.group("value");
            try {
                return shellCommands.put(key, value);
            } catch (Exception e) {
                CommandHandlingResult result = shellExceptionHandler.resolve(e);
                if (result == null) {
                    throw e;
                }
                terminal.writer().append(result.message());
                terminal.flush();
                return null;
            }
        }
        return super.evaluate(input);
    }
}
