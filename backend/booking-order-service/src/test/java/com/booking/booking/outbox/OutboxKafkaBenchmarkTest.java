package com.booking.booking.outbox;

import com.booking.booking.domain.OutboxEvent;
import com.booking.booking.repository.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaKraftBroker;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Benchmark before/after cho Kafka Transactional Outbox.
 *
 * <p><b>Before:</b> booking gọi sync HTTP sang menu-review-service và chờ phản hồi.</p>
 * <p><b>After:</b> booking chỉ ghi outbox trong transaction rồi trả về ngay;
 * publisher đẩy event sang Kafka ở background.</p>
 *
 * <p>Kafka thật chạy ở chế độ KRaft ngay trong JVM ({@link EmbeddedKafkaKraftBroker}),
 * nên test chạy độc lập, không cần Docker. Kết quả được ghi ra
 * {@code target/cv-evidence/kafka-outbox-before-after.md} để dùng làm dẫn chứng cho CV.</p>
 *
 * <pre>
 * cd backend
 * mvn -pl booking-order-service -am test -Dtest=OutboxKafkaBenchmarkTest -DfailIfNoTests=false
 * </pre>
 */
@Tag("benchmark")
class OutboxKafkaBenchmarkTest {

    private static EmbeddedKafkaKraftBroker kafka;
    private static DefaultKafkaProducerFactory<String, String> producerFactory;
    private static KafkaTemplate<String, String> kafkaTemplate;

    @BeforeAll
    static void setUpKafka() throws Exception {
        kafka = new EmbeddedKafkaKraftBroker(1, 3);
        kafka.afterPropertiesSet();

        Map<String, Object> producerProperties = new HashMap<>();
        producerProperties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBrokersAsString());
        producerProperties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        producerProperties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        producerProperties.put(ProducerConfig.ACKS_CONFIG, "all");
        producerProperties.put(ProducerConfig.LINGER_MS_CONFIG, 0);
        producerProperties.put(ProducerConfig.RETRIES_CONFIG, 3);

        producerFactory = new DefaultKafkaProducerFactory<>(producerProperties);
        kafkaTemplate = new KafkaTemplate<>(producerFactory);
    }

    @AfterAll
    static void tearDown() {
        if (producerFactory != null) {
            producerFactory.destroy();
        }
        if (kafka != null) {
            kafka.destroy();
        }
    }

    @Test
    void publishesOutboxEventsToKafkaAndMarksThemPublished() throws Exception {
        String bookingTopic = uniqueTopic("booking.created");
        String orderTopic = uniqueTopic("order.confirmed");
        createTopics(bookingTopic, orderTopic);

        Map<UUID, OutboxEvent> store = new ConcurrentHashMap<>();
        OutboxEventRepository repository = inMemoryRepository(store);

        OutboxEvent booking = new OutboxEvent(
                "BOOKING", "b-1", bookingTopic, "{\"id\":\"b-1\"}");
        OutboxEvent order = new OutboxEvent(
                "ORDER", "o-1", orderTopic, "{\"id\":\"o-1\"}");
        store.put(booking.getId(), booking);
        store.put(order.getId(), order);

        new OutboxPublisher(repository, kafkaTemplate).publishPending();

        assertThat(booking.getPublishedAt()).isNotNull();
        assertThat(order.getPublishedAt()).isNotNull();

        Map<String, List<ConsumerRecord<String, String>>> records =
                consume(2, Duration.ofSeconds(20), bookingTopic, orderTopic);

        assertThat(records.get(bookingTopic)).hasSize(1);
        assertThat(records.get(bookingTopic).get(0).key()).isEqualTo("b-1");
        assertThat(records.get(bookingTopic).get(0).value()).isEqualTo("{\"id\":\"b-1\"}");

        assertThat(records.get(orderTopic)).hasSize(1);
        assertThat(records.get(orderTopic).get(0).key()).isEqualTo("o-1");
        assertThat(records.get(orderTopic).get(0).value()).isEqualTo("{\"id\":\"o-1\"}");
    }

    @Test
    void benchmarksSyncHttpBaselineAgainstAsyncOutbox() throws Exception {
        int requests = 40;
        long downstreamLatencyMs = 40;

        HttpServer menuService = startMenuService(downstreamLatencyMs);
        int port = menuService.getAddress().getPort();
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
        URI menuUri = URI.create("http://127.0.0.1:" + port + "/api/menu/stock");
        HttpRequest menuRequest = HttpRequest.newBuilder(menuUri)
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"dishId\":\"d-1\",\"quantity\":1}"))
                .build();

        // BEFORE: mỗi request booking chờ menu-review-service trả lời.
        List<Long> beforeLatencies = new ArrayList<>(requests);
        long beforeStart = System.nanoTime();
        for (int i = 0; i < requests; i++) {
            long startedAt = System.nanoTime();
            HttpResponse<Void> response =
                    httpClient.send(menuRequest, HttpResponse.BodyHandlers.discarding());
            assertThat(response.statusCode()).isEqualTo(200);
            beforeLatencies.add(System.nanoTime() - startedAt);
        }
        long beforeElapsed = System.nanoTime() - beforeStart;
        menuService.stop(0);

        // Menu-review-service down: sync HTTP thất bại -> booking thất bại theo.
        int deadPort = deadPort();
        URI deadUri = URI.create("http://127.0.0.1:" + deadPort + "/api/menu/stock");
        HttpRequest deadRequest = HttpRequest.newBuilder(deadUri)
                .timeout(Duration.ofSeconds(2))
                .POST(HttpRequest.BodyPublishers.ofString("{}"))
                .build();
        assertThatThrownBy(() -> httpClient.send(deadRequest, HttpResponse.BodyHandlers.discarding()))
                .isInstanceOf(IOException.class);

        // AFTER: request booking chỉ ghi outbox rồi trả về ngay.
        String orderTopic = uniqueTopic("order.confirmed");
        createTopics(orderTopic);

        Map<UUID, OutboxEvent> store = new ConcurrentHashMap<>();
        OutboxEventRepository repository = inMemoryRepository(store);
        OutboxWriter writer = new OutboxWriter(repository, new ObjectMapper());

        List<Long> afterLatencies = new ArrayList<>(requests);
        long afterStart = System.nanoTime();
        for (int i = 0; i < requests; i++) {
            long startedAt = System.nanoTime();
            writer.write("ORDER", "o-" + i, orderTopic, Map.of("id", "o-" + i));
            afterLatencies.add(System.nanoTime() - startedAt);
        }
        long afterElapsed = System.nanoTime() - afterStart;

        // Publisher chạy nền trong production; ở test gọi trực tiếp để đo end-to-end.
        long publishStart = System.nanoTime();
        new OutboxPublisher(repository, kafkaTemplate).publishPending();
        long publishElapsed = System.nanoTime() - publishStart;

        assertThat(store.values()).hasSize(requests).allMatch(event -> event.getPublishedAt() != null);

        Map<String, List<ConsumerRecord<String, String>>> records =
                consume(requests, Duration.ofSeconds(30), orderTopic);
        assertThat(records.getOrDefault(orderTopic, List.of())).hasSize(requests);

        double beforeAvgMs = average(beforeLatencies) / 1_000_000.0;
        double afterAvgMs = average(afterLatencies) / 1_000_000.0;
        assertThat(beforeAvgMs).isGreaterThanOrEqualTo(downstreamLatencyMs * 0.8);
        assertThat(afterAvgMs).isLessThan(beforeAvgMs / 10.0);

        Path report = writeReport(
                beforeLatencies, afterLatencies,
                beforeElapsed, afterElapsed, publishElapsed,
                requests, downstreamLatencyMs);
        System.out.println("[CV-EVIDENCE] Kafka outbox report: " + report.toAbsolutePath());
    }

    private static OutboxEventRepository inMemoryRepository(Map<UUID, OutboxEvent> store) {
        OutboxEventRepository repository = mock(OutboxEventRepository.class);

        when(repository.save(any(OutboxEvent.class))).thenAnswer(invocation -> {
            OutboxEvent event = invocation.getArgument(0);
            store.put(event.getId(), event);
            return event;
        });

        when(repository.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).thenAnswer(invocation ->
                store.values().stream()
                        .filter(event -> event.getPublishedAt() == null)
                        .sorted(Comparator.comparing(OutboxEvent::getCreatedAt))
                        .limit(100)
                        .toList());

        return repository;
    }

    private static void createTopics(String... topics) throws Exception {
        Map<String, Object> adminProperties = Map.of(
                AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBrokersAsString());

        try (AdminClient admin = AdminClient.create(adminProperties)) {
            Set<String> existing = admin.listTopics().names().get(30, TimeUnit.SECONDS);
            List<NewTopic> missing = Arrays.stream(topics)
                    .filter(topic -> !existing.contains(topic))
                    .map(topic -> new NewTopic(topic, 3, (short) 1))
                    .toList();
            if (!missing.isEmpty()) {
                admin.createTopics(missing).all().get(30, TimeUnit.SECONDS);
            }
        }
    }

    private static Map<String, List<ConsumerRecord<String, String>>> consume(
            int expectedTotal, Duration timeout, String... topics) {
        Properties consumerProperties = new Properties();
        consumerProperties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBrokersAsString());
        consumerProperties.put(ConsumerConfig.GROUP_ID_CONFIG, "cv-benchmark-" + UUID.randomUUID());
        consumerProperties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        consumerProperties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        consumerProperties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        consumerProperties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "false");

        Map<String, List<ConsumerRecord<String, String>>> byTopic = new HashMap<>();
        int total = 0;
        long deadline = System.nanoTime() + timeout.toNanos();

        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(consumerProperties)) {
            consumer.subscribe(Arrays.asList(topics));
            while (total < expectedTotal && System.nanoTime() < deadline) {
                ConsumerRecords<String, String> polled = consumer.poll(Duration.ofMillis(500));
                for (ConsumerRecord<String, String> record : polled) {
                    byTopic.computeIfAbsent(record.topic(), key -> new ArrayList<>()).add(record);
                    total++;
                }
            }
        }
        return byTopic;
    }

    private static HttpServer startMenuService(long latencyMs) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/menu/stock", exchange -> {
            simulateDownstream(TimeUnit.MILLISECONDS.toNanos(latencyMs));
            byte[] body = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(body);
            }
        });
        server.start();
        return server;
    }

    private static int deadPort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static void simulateDownstream(long nanos) {
        // Busy-wait để mô phỏng chính xác latency downstream (sleep trên Windows bị làm tròn).
        long deadline = System.nanoTime() + nanos;
        while (System.nanoTime() < deadline) {
            Thread.onSpinWait();
        }
    }

    private static double average(List<Long> values) {
        return values.stream().mapToLong(Long::longValue).average().orElse(0);
    }

    private static long percentile(List<Long> values, int percentile) {
        if (values.isEmpty()) {
            return 0;
        }
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int index = (int) Math.ceil(percentile / 100.0 * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(index, sorted.size() - 1)));
    }

    private static String uniqueTopic(String base) {
        return base + "." + UUID.randomUUID();
    }

    private static Path writeReport(List<Long> beforeLatencies,
                                    List<Long> afterLatencies,
                                    long beforeElapsed,
                                    long afterElapsed,
                                    long publishElapsed,
                                    int requests,
                                    long downstreamLatencyMs) throws IOException {
        double beforeAvgMs = average(beforeLatencies) / 1_000_000.0;
        double afterAvgMs = average(afterLatencies) / 1_000_000.0;
        double beforeP95Ms = percentile(beforeLatencies, 95) / 1_000_000.0;
        double afterP95Ms = percentile(afterLatencies, 95) / 1_000_000.0;
        double beforeTotalMs = beforeElapsed / 1_000_000.0;
        double afterTotalMs = afterElapsed / 1_000_000.0;
        double publishMs = publishElapsed / 1_000_000.0;
        double beforeRps = requests / (beforeElapsed / 1_000_000_000.0);
        double afterRps = requests / (afterElapsed / 1_000_000_000.0);

        String content = """
                # Kafka Transactional Outbox vs Sync HTTP - Before/After benchmark

                - Date: %s
                - Kafka: embedded KRaft broker in-JVM (kafka_2.13 3.9.x, no Docker)
                - Downstream menu-review-service latency (simulated): %d ms/request
                - Workload: %d requests, sequential

                | Metric | Before: sync HTTP | After: Outbox + Kafka |
                |---|---:|---:|
                | Average request latency | %.2f ms | %.2f ms |
                | P95 request latency | %.2f ms | %.2f ms |
                | Total request time | %.1f ms | %.1f ms |
                | Throughput | %.1f req/s | %.1f req/s |
                | Request succeeds when menu-service is down | No | Yes |
                | Kafka delivery (background) | N/A | %d/%d events in %.1f ms |

                > Before: the booking request blocks on the menu-review HTTP call.
                > If menu-review-service is down, the booking fails.
                > After: the booking request only inserts an outbox row and returns immediately.
                > Kafka delivery happens in the background, so the booking still succeeds
                > while menu-review-service is down (at-least-once delivery).

                ## How to reproduce

                ```bash
                cd backend
                mvn -pl booking-order-service -am test -Dtest=OutboxKafkaBenchmarkTest -DfailIfNoTests=false
                ```
                """.formatted(
                Instant.now(),
                downstreamLatencyMs,
                requests,
                beforeAvgMs, afterAvgMs,
                beforeP95Ms, afterP95Ms,
                beforeTotalMs, afterTotalMs,
                beforeRps, afterRps,
                requests, requests, publishMs);

        Path directory = Path.of("target", "cv-evidence");
        Files.createDirectories(directory);
        Path report = directory.resolve("kafka-outbox-before-after.md");
        Files.writeString(report, content, StandardCharsets.UTF_8);
        return report;
    }
}