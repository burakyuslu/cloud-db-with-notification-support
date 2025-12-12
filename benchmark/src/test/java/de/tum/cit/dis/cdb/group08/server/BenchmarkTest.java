package de.tum.cit.dis.cdb.group08.server;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import de.tum.cit.dis.cdb.group08.client.service.KVClientService;
import de.tum.cit.dis.cdb.group08.common.log.LoggerConfig;
import de.tum.cit.dis.cdb.group08.common.model.PutTupleResult;
import de.tum.cit.dis.cdb.group08.server.cache.DisplacementStrategy;
import lombok.extern.slf4j.Slf4j;
import org.jline.terminal.impl.DumbTerminal;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Slf4j(topic = LoggerConfig.LOG_TOPIC)
class BenchmarkTest {

    public static final String ADDRESS = "127.0.0.1";

    private static final boolean ENABLE_LOGS = false;
    private static final int START_PORT = 19000;
    private static final String DATASET_DIRECTORY = "dataset";
    private static final int BENCHMARK_DATASET_SIZE = 100000;

    private static ArrayList<ExecutorService> executorServiceList;

    private static ArrayList<KVClientService> kvClientServiceList;

    private static int numberOfClients;
    private static final Map<String, String> data = new TreeMap<>();

    private static final List<String> dataKeysPut = new ArrayList<>();

    private static final List<String> dataKeysUpdate = new ArrayList<>();
    private static final List<String> dataKeysGet = new ArrayList<>();
    private static final List<String> dataKeysDelete = new ArrayList<>();


    private ECSInstance ecsInstance;
    private List<ServerInstance> servers;
    private KVClientService kvClientService;

    @BeforeAll
    static void initialize() {
        LoggerConfig.configureLogger("OFF", "./benchmark.log");

        if (!ENABLE_LOGS) {
            LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
            Logger logger = context.getLogger(LoggerConfig.LOG_TOPIC);
            logger.setLevel(Level.WARN);
        }

        loadDataIntoMemory();
        dataKeysUpdate.addAll(dataKeysPut);
        Collections.shuffle(dataKeysUpdate);
        dataKeysGet.addAll(dataKeysPut);
        Collections.shuffle(dataKeysGet);
        dataKeysDelete.addAll(dataKeysPut);
        Collections.shuffle(dataKeysDelete);
    }

    private static void loadDataIntoMemory() {
        Path path = Paths.get(DATASET_DIRECTORY);
        try (var files = Files.walk(path)) {
            files
                    .filter(Files::isRegularFile)
                    .map(filePath -> {
                        try {
                            InputStream inputStream = Files.newInputStream(filePath);
                            try (DataInputStream dataInputStream = new DataInputStream(
                                    new BufferedInputStream(inputStream))) {
                                String key = filePath.toString().replace(DATASET_DIRECTORY + File.separator, "");
                                String content = new String(dataInputStream.readAllBytes());
                                String value = content.replaceAll("[\\r\\n]", "");
                                if (testEncoding(value)) {
                                    return new String[]{key, value};
                                } else {
                                    log.warn("Data with key {} could not be read", key);
                                }
                            }
                        } catch (IOException e) {
                            log.error("Error while reading file: {}", filePath, e);
                        }
                        return null;
                    })
                    .filter(Objects::nonNull)
                    .limit(BENCHMARK_DATASET_SIZE)
                    .forEach(pair -> {
                        data.put(pair[0], pair[1]);
                        dataKeysPut.add(pair[0]);
                    });
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static boolean testEncoding(String text) {
        try {
            Path path = Files.createTempFile("temp", "temp");
            OutputStream outputStream = Files.newOutputStream(path);
            try (DataOutputStream dataOutputStream = new DataOutputStream(new BufferedOutputStream(outputStream))) {
                dataOutputStream.writeBytes(text);
            }
            InputStream inputStream = Files.newInputStream(path);
            try (DataInputStream dataInputStream = new DataInputStream(new BufferedInputStream(inputStream))) {
                return new String(dataInputStream.readAllBytes()).equals(text);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static List<Arguments> testParameters() {
        List<Arguments> parameters = new ArrayList<>();
        for (int numOfServers : new int[]{1, 2, 4, 8}) {
            for (DisplacementStrategy strategy : DisplacementStrategy.values()) {
                for (double cachePercentage : new double[]{0.1, 0.2, 0.4, 0.8}) {
                    for (int numOfClients : new int[]{1, 2, 4, 8}) {
                        parameters.add(Arguments.of(numOfServers, strategy, cachePercentage, numOfClients));
                    }
                }
            }
        }
        //parameters.stream().skip(10).toList();
        return parameters;
    }

    @ParameterizedTest
    @MethodSource("testParameters")
    @Order(1)
    void test(int numOfServers, DisplacementStrategy strategy, double cachePercentage, int numOfClients) {
        int cacheSize = (int) (cachePercentage * BENCHMARK_DATASET_SIZE);
        log.info("Starting benchmark with {} servers, strategy {}, cache size {}, and {} clients", numOfServers,
                strategy, cacheSize, numOfClients);
        setupServers(numOfServers, strategy, cacheSize);
        numberOfClients = numOfClients;
        setupClients();

        double put = benchmarkPut();
        log.info("Put operations ended");

        double putUpdate = benchmarkPutUpdate();
        log.info("Update operations ended");

        double get = benchmarkGet();
        log.info("Get operations ended");

        double delete = benchmarkDelete();
        log.info("Delete operations ended");

        log.warn(String.format(
                "Servers: %2d, Strategy: %4s, Cache Size: %5d, Clients: %2d, Put: %15.2f, PutUpdate: %15.2f, Get: %15.2f, Delete: %15.2f",
                numOfServers, strategy, cacheSize, numOfClients, put, putUpdate, get, delete));

        teardownServers();
    }

    private void setupServers(int count, DisplacementStrategy strategy, int cacheSize) {
        ecsInstance = new ECSInstance(START_PORT);
        servers = BenchmarkUtil.startServers(count, strategy, cacheSize, START_PORT + 1, START_PORT);

        try {
            kvClientService = new KVClientService(new DumbTerminal(System.in, System.out));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        kvClientService.connectAndGetWelcome(ADDRESS, START_PORT + 1);
        log.info("ECS, KV Servers, and Client ready");
    }

    private void setupClients() {
        executorServiceList = new ArrayList<>();
        kvClientServiceList = new ArrayList<>();
        for (int i = 0; i < numberOfClients; i++) {
            executorServiceList.add(Executors.newSingleThreadExecutor());
            try {
                KVClientService kvClientService = new KVClientService(new DumbTerminal(System.in, System.out));
                kvClientService.connectAndGetWelcome(ADDRESS, START_PORT + 1);
                kvClientServiceList.add(kvClientService);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        log.info("ECS, KV Servers, and Client ready");
    }

    private void teardownServers() {
        log.info("ECS, KV Servers and client shutting down");
        kvClientService.disconnect();
        BenchmarkUtil.stopServers(servers, ecsInstance);
    }

    private double benchmarkPut() {
        long start = System.nanoTime();
        int count = 0;
        List<Future<PutTupleResult>> futures = new ArrayList<>();
        for (var key : dataKeysPut) {
            int executorIndex = count % numberOfClients;
            futures.add(executorServiceList.get(executorIndex).submit(
                    () -> kvClientServiceList.get(executorIndex).put(key, data.get(key))));
            count++;
        }
        List<PutTupleResult> results = new ArrayList<>();

        for (var future : futures) {
            try {
                results.add(future.get());
            } catch (InterruptedException e) {
                log.error("Interrupted while waiting for result", e);
                Thread.currentThread().interrupt();
            } catch (ExecutionException e) {
                throw new RuntimeException(e);
            }
        }

        long finish = System.nanoTime();
        for (var result : results) {
            assertEquals(PutTupleResult.CREATED, result);
        }

        long timeElapsed = finish - start;
        return (double) timeElapsed / data.size();
    }

    private double benchmarkPutUpdate() {
        long start = System.nanoTime();
        int count = 0;
        List<Future<PutTupleResult>> futures = new ArrayList<>();
        for (var key : dataKeysUpdate) {
            int executorIndex = count % numberOfClients;
            futures.add(executorServiceList.get(executorIndex).submit(
                    () -> kvClientServiceList.get(executorIndex).put(key, data.get(key))));
            count++;
        }
        List<PutTupleResult> results = new ArrayList<>();

        for (var future : futures) {
            try {
                results.add(future.get());
            } catch (InterruptedException e) {
                log.error("Interrupted while waiting for result", e);
                Thread.currentThread().interrupt();
            } catch (ExecutionException e) {
                throw new RuntimeException(e);
            }
        }

        long finish = System.nanoTime();
        for (var result : results) {
            assertEquals(PutTupleResult.UPDATED, result);
        }

        long timeElapsed = finish - start;
        return (double) timeElapsed / data.size();
    }

    private double benchmarkGet() {
        long start = System.nanoTime();
        int count = 0;
        List<Future<String[]>> futures = new ArrayList<>();
        for (var key : dataKeysGet) {
            int executorIndex = count % numberOfClients;
            futures.add(executorServiceList.get(executorIndex).submit(
                    () -> new String[]{key, kvClientServiceList.get(executorIndex).get(key)}));
            count++;
        }
        List<String[]> results = new ArrayList<>();
        for (var future : futures) {
            try {
                results.add(future.get());
            } catch (InterruptedException e) {
                log.error("Interrupted while waiting for result", e);
                Thread.currentThread().interrupt();
            } catch (ExecutionException e) {
                throw new RuntimeException(e);
            }
        }
        long finish = System.nanoTime();
        for (var result : results) {
            String key = result[0];
            String value = result[1];
            assertEquals(data.get(key), value);

        }

        long timeElapsed = finish - start;
        return (double) timeElapsed / data.size();
    }

    private double benchmarkDelete() {
        long start = System.nanoTime();
        int count = 0;
        List<Future<?>> futures = new ArrayList<>();
        for (var key : dataKeysDelete) {
            int executorIndex = count % numberOfClients;
            futures.add(executorServiceList.get(executorIndex).submit(
                    () -> kvClientServiceList.get(executorIndex).delete(key)));
            count++;
        }
        for (var future : futures) {
            try {
                future.get();
            } catch (InterruptedException e) {
                log.error("Interrupted while waiting for result", e);
                Thread.currentThread().interrupt();
            } catch (ExecutionException e) {
                throw new RuntimeException(e);
            }
        }
        long finish = System.nanoTime();

        long timeElapsed = finish - start;
        return (double) timeElapsed / data.size();
    }

}
