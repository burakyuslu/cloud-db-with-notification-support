package de.tum.cit.dis.cdb.group08.common.log;

import java.io.File;
import java.io.IOException;
import java.util.logging.FileHandler;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LoggerConfig {
    static {
        System.setProperty("java.util.logging.manager", CustomLogManager.class.getName());
    }

    public static final String LOG_TOPIC = "cloud-db-group08";

    private LoggerConfig() {
    }

    public static Logger configureLogger(String logLevel, String logFile) {
        Level level = Level.parse(logLevel);

        Logger logger = Logger.getLogger(LOG_TOPIC);
        logger.setLevel(level);
        try {
            File directory = new File(logFile).getParentFile();
            if (!directory.exists()) {
                directory.mkdirs();
            }
            logger.addHandler(new FileHandler(logFile));
        } catch (IOException | SecurityException e) {
            throw new RuntimeException(e);
        }

        while (logger != null) {
            final Handler[] loggerHandlers = logger.getHandlers();

            for (Handler handler : loggerHandlers) {
                handler.setLevel(level);
            }

            if (!logger.getUseParentHandlers()) {
                break;
            }

            logger = logger.getParent();
        }

        return Logger.getLogger(LOG_TOPIC);
    }
}
