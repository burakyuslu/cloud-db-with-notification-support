package de.tum.cit.dis.cdb.group08.client.config;

import org.jline.utils.AttributedString;
import org.jline.utils.AttributedStyle;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.shell.jline.PromptProvider;

@Configuration
public class ShellConfig {

    public static final String PROMPT = "EchoClient> ";

    @Bean
    public PromptProvider promptProvider() {
        return () -> new AttributedString(PROMPT, AttributedStyle.DEFAULT.foreground(AttributedStyle.YELLOW));
    }

}
