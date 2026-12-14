package org.connecthub;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

/** Bounded local load smoke: 8 clients, 40 requests each, against a temporary test schema. */
@EnabledIfEnvironmentVariable(named = "RUN_INTEGRATION_TESTS", matches = "true")
class ConnectHubLoadTest {
    @Test
    void concurrentReadsRemainAvailable() throws Exception {
        try (var database = TestDatabase.open(); var app = ConnectHubApplication.start(database.settings())) {
            var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
            var workers = Executors.newFixedThreadPool(8);
            var start = new CountDownLatch(1);
            List<Future<List<Long>>> results = new ArrayList<>();
            try {
                for (int worker = 0; worker < 8; worker++) {
                    results.add(workers.submit(() -> {
                        start.await();
                        List<Long> times = new ArrayList<>();
                        for (int i = 0; i < 40; i++) {
                            String path = switch (i % 3) {
                                case 0 -> "/api/me/friends";
                                case 1 -> "/api/me/friend-requests/incoming";
                                default -> "/api/me/referrals";
                            };
                            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + app.port() + path))
                                    .header("X-User-Id", "U1").timeout(Duration.ofSeconds(15)).GET().build();
                            long before = System.nanoTime();
                            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
                            assertEquals(200, response.statusCode(), response.body());
                            times.add(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - before));
                        }
                        return times;
                    }));
                }
                long before = System.nanoTime();
                start.countDown();
                List<Long> times = new ArrayList<>();
                for (var result : results) times.addAll(result.get(90, TimeUnit.SECONDS));
                double seconds = (System.nanoTime() - before) / 1_000_000_000.0;
                times.sort(Long::compareTo);
                assertEquals(320, times.size());
                System.out.printf("Load smoke: %d requests, %.2f RPS, p95=%d ms, max=%d ms%n",
                        times.size(), times.size() / seconds, times.get((int) Math.ceil(times.size() * .95) - 1), times.get(times.size() - 1));
            } finally {
                workers.shutdownNow();
                workers.awaitTermination(15, TimeUnit.SECONDS);
            }
        }
    }
}
