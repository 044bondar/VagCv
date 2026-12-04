package com.vagcv.garage.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.vagcv.garage.exception.RemoteNotFoundException;
import com.vagcv.garage.exception.RemoteUnavailableException;
import com.vagcv.garage.integration.http.HttpAnalyticsAdapter;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Справжній HTTP-сервер (JDK) імітує analytics-service: 200, 404, 500, 400, повільну відповідь. */
class HttpAnalyticsAdapterTest {

    private static final String PART_JSON = "{\"partNumber\":\"BRK-001\",\"name\":\"Brake pads set\",\"quantity\":12,\"unitPrice\":45.50}";

    private HttpServer server;
    private HttpAnalyticsAdapter adapter;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/api/analytics/parts/OK", ex -> respond(ex, 200, PART_JSON));
        server.createContext("/api/analytics/parts/MISSING", ex -> respond(ex, 404, ""));
        server.createContext("/api/analytics/parts/BOOM", ex -> respond(ex, 500, "{}"));
        server.createContext("/api/analytics/parts/BAD", ex -> respond(ex, 400, "{}"));
        server.createContext("/api/analytics/parts/SLOW", ex -> {
            sleep(1500);
            respond(ex, 200, PART_JSON);
        });
        server.createContext("/api/analytics/market-price", ex -> respond(ex, 200,
                "{\"brand\":\"Audi\",\"model\":\"A4\",\"year\":2015,\"price\":8200.00}"));
        server.createContext("/api/analytics/vin/GOOD", ex -> respond(ex, 200,
                "{\"vin\":\"GOOD\",\"accidents\":1,\"owners\":3,\"mileageRollbackSuspected\":true}"));
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        adapter = HttpAnalyticsAdapter.create("http://localhost:" + server.getAddress().getPort(),
                Duration.ofMillis(500), Duration.ofMillis(300));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void successfulResponseIsMapped() {
        var stock = adapter.findStock("OK");
        assertThat(stock.quantity()).isEqualTo(12);
        assertThat(stock.unitPrice()).isEqualByComparingTo("45.50");
    }

    @Test
    void marketPriceAndVinHistoryAreMapped() {
        assertThat(adapter.findPrice("Audi", "A4", 2015).price()).isEqualByComparingTo("8200.00");
        assertThat(adapter.findHistory("GOOD").mileageRollbackSuspected()).isTrue();
    }

    @Test
    void http404BecomesRemoteNotFound() {
        assertThatThrownBy(() -> adapter.findStock("MISSING")).isInstanceOf(RemoteNotFoundException.class);
    }

    @Test
    void http5xxBecomesUnavailable() {
        assertThatThrownBy(() -> adapter.findStock("BOOM")).isInstanceOf(RemoteUnavailableException.class);
    }

    @Test
    void otherClientErrorStatusBecomesUnavailable() {
        assertThatThrownBy(() -> adapter.findStock("BAD")).isInstanceOf(RemoteUnavailableException.class);
    }

    @Test
    void readTimeoutBecomesUnavailable() {
        long started = System.nanoTime();
        assertThatThrownBy(() -> adapter.findStock("SLOW")).isInstanceOf(RemoteUnavailableException.class);
        long millis = (System.nanoTime() - started) / 1_000_000;
        assertThat(millis).as("must give up near the 300 ms read timeout, not wait for the 1500 ms answer").isLessThan(1200);
    }

    @Test
    void connectionRefusedBecomesUnavailable() throws IOException {
        int freePort;
        try (ServerSocket socket = new ServerSocket(0)) {
            freePort = socket.getLocalPort();
        }
        HttpAnalyticsAdapter dead = HttpAnalyticsAdapter.create("http://localhost:" + freePort,
                Duration.ofMillis(500), Duration.ofMillis(300));
        assertThatThrownBy(() -> dead.findStock("OK")).isInstanceOf(RemoteUnavailableException.class);
    }

    @Test
    void nonPositiveTimeoutsAreRejected() {
        assertThatThrownBy(() -> HttpAnalyticsAdapter.create("http://localhost:1", Duration.ZERO, Duration.ofSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> HttpAnalyticsAdapter.create("http://localhost:1", Duration.ofSeconds(1), Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static void respond(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        if (bytes.length == 0) {
            ex.sendResponseHeaders(status, -1);
        } else {
            ex.sendResponseHeaders(status, bytes.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(bytes);
            }
        }
        ex.close();
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
