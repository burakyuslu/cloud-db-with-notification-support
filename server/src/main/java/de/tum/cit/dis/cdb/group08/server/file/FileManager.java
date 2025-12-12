package de.tum.cit.dis.cdb.group08.server.file;

import de.tum.cit.dis.cdb.group08.common.log.LoggerConfig;
import de.tum.cit.dis.cdb.group08.server.exception.TupleDoesNotExistException;
import lombok.extern.java.Log;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.Comparator;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.locks.ReentrantReadWriteLock;

@Log(topic = LoggerConfig.LOG_TOPIC)
public class FileManager {

    private final String directory;
    private final Map<Path, ReentrantReadWriteLock> fileLocks = new WeakHashMap<>();
    private final ReentrantReadWriteLock fileLocksLock = new ReentrantReadWriteLock();

    public FileManager(String directory) {
        this.directory = directory;
    }

    public void write(String key, String value) {
        Path path = getFilePath(key);
        path.getParent().toFile().mkdirs();
        ReentrantReadWriteLock fileLock = getFileLock(path);
        try {
            fileLock.writeLock().lock();
            OutputStream outputStream = Files.newOutputStream(path);
            try (DataOutputStream dataOutputStream = new DataOutputStream(new BufferedOutputStream(outputStream))) {
                dataOutputStream.writeBytes(value);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        } finally {
            fileLock.writeLock().unlock();
        }
    }

    public String delete(String key, boolean returnDeletedValue) {
        log.info("Deleting tuple file with key " + key);
        Path path = getFilePath(key);
        if (!Files.isRegularFile(path)) {
            throw new TupleDoesNotExistException(key);
        }

        ReentrantReadWriteLock fileLock = getFileLock(path);
        try {
            fileLock.writeLock().lock();
            String value = null;
            if (returnDeletedValue) {
                value = readFile(path);
            }

            Files.delete(path);
            return value;
        } catch (IOException e) {
            throw new RuntimeException(e);
        } finally {
            fileLock.writeLock().unlock();
        }
    }

    public String read(String key) {
        Path path = getFilePath(key);
        if (!Files.isRegularFile(path)) {
            throw new TupleDoesNotExistException(key);
        }

        ReentrantReadWriteLock fileLock = getFileLock(path);
        try {
            fileLock.readLock().lock();
            return readFile(path);
        } finally {
            fileLock.readLock().unlock();
        }
    }

    private static String readFile(Path path) {
        try {
            InputStream inputStream = Files.newInputStream(path);
            try (DataInputStream dataInputStream = new DataInputStream(new BufferedInputStream(inputStream))) {
                return new String(dataInputStream.readAllBytes());
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public boolean exists(String key) {
        Path path = getFilePath(key);
        return Files.isRegularFile(path);
    }

    public void deleteAll() {
        Path path = Paths.get(directory);
        if (Files.exists(path)) {
            try (var files = Files.walk(path)) {
                files.sorted(Comparator.reverseOrder())
                        .map(Path::toFile)
                        .forEach(File::delete);
            } catch (IOException e) {
                log.warning("Failed to delete all files in directory " + directory + ": " + e);
            }
        } else {
            log.info("Data directory " + directory + " does not exist, nothing to delete");
        }
    }

    private ReentrantReadWriteLock getFileLock(Path file) {
        fileLocksLock.readLock().lock();
        try {
            if (fileLocks.containsKey(file)) {
                return fileLocks.get(file);
            }
        } finally {
            fileLocksLock.readLock().unlock();
        }

        fileLocksLock.writeLock().lock();
        try {
            if (fileLocks.containsKey(file)) {
                return fileLocks.get(file);
            }

            ReentrantReadWriteLock lock = new ReentrantReadWriteLock(true);
            fileLocks.put(file, lock);
            return lock;
        } finally {
            fileLocksLock.writeLock().unlock();
        }
    }

    private Path getFilePath(String key) {
        // TODO change to Base32? https://stackoverflow.com/questions/3945541/base64-encoding-safe-for-filenames
        String fileName = Base64.getEncoder().encodeToString(key.getBytes());
        return Paths.get(directory, fileName + ".kvdb");
    }

}
