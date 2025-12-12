package de.tum.cit.dis.cdb.group08.common.log;

import lombok.Synchronized;

import java.util.logging.LogManager;

public class CustomLogManager extends LogManager {
    private static CustomLogManager instance;

    public CustomLogManager() {
        instance = this;
    }

    @Override
    public void reset() { /* don't reset yet. */ }

    private void realReset() {
        super.reset();
    }

    @Synchronized
    public static void resetFinally() {
        if (instance == null) {
            return;
        }

        instance.realReset();
        instance = null;
    }
}
