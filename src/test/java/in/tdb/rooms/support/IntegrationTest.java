package in.tdb.rooms.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(IntegrationTest.ClockConfig.class)
public abstract class IntegrationTest {

    protected static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    protected static final OffsetDateTime NOW = OffsetDateTime.parse("2027-01-04T08:00:00+05:30");
    protected static final long ORION_CAPACITY_4 = 1;
    protected static final long LYRA_CAPACITY_6 = 2;
    protected static final long VEGA_CAPACITY_8 = 3;
    protected static final long DRACO_INACTIVE = 6;

    protected static final long SIRIUS_CAPACITY_12 = 4;
    protected static final long POLARIS_CAPACITY_20 = 5;

    private static final AtomicInteger DAYS_USED = new AtomicInteger();
    private static final AtomicInteger EMAILS_USED = new AtomicInteger();

    @Autowired
    protected TestRestTemplate http;

    @Autowired
    protected MutableClock clock;

    @Autowired
    protected JdbcTemplate jdbc;

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(NOW.toInstant(), IST);
        }
    }

    @BeforeEach
    void resetClock() {
        clock.set(NOW.toInstant());
    }

    protected static LocalDate unusedDay() {
        return NOW.toLocalDate().plusDays(DAYS_USED.incrementAndGet());
    }

    protected static Map<String, Object> bookingBody(long roomId, LocalDate day, String start, String end,
                                                     String organiser, String... attendees) {
        Map<String, Object> body = new HashMap<>();
        body.put("roomId", roomId);
        body.put("title", "Planning");
        body.put("organiserEmail", organiser);
        body.put("attendeeEmails", List.of(attendees));
        body.put("startTime", day + "T" + start);
        body.put("endTime", day + "T" + end);
        return body;
    }

    protected ResponseEntity<JsonNode> book(long roomId, LocalDate day, String start, String end) {
        return post("/api/bookings", bookingBody(roomId, day, start, end, "asha@example.com"));
    }

    protected long bookId(long roomId, LocalDate day, String start, String end, String organiser,
                          String... attendees) {
        ResponseEntity<JsonNode> response = post("/api/bookings",
                bookingBody(roomId, day, start, end, organiser, attendees));
        assertStatus(response, HttpStatus.CREATED);
        return response.getBody().get("id").asLong();
    }

    protected ResponseEntity<JsonNode> post(String path, Object body) {
        return http.postForEntity(path, body, JsonNode.class);
    }

    protected ResponseEntity<JsonNode> postWithKey(String path, Object body, String idempotencyKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Idempotency-Key", idempotencyKey);
        return http.exchange(path, HttpMethod.POST, new HttpEntity<>(body, headers), JsonNode.class);
    }

    protected static String uniqueEmail(String person) {
        return person + "-" + EMAILS_USED.incrementAndGet() + "@example.com";
    }

    protected static String uniqueKey() {
        return "retry-key-" + EMAILS_USED.incrementAndGet();
    }

    protected ResponseEntity<JsonNode> get(String path, Object... uriVariables) {
        return http.exchange(path, HttpMethod.GET, null, JsonNode.class, uriVariables);
    }

    protected static void assertStatus(ResponseEntity<JsonNode> response, HttpStatus expected) {
        assertThat(response.getStatusCode()).as("%s", response.getBody()).isEqualTo(expected);
    }

    protected List<ResponseEntity<JsonNode>> simultaneously(int requests, IntFunction<ResponseEntity<JsonNode>> call)
            throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(requests);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<ResponseEntity<JsonNode>>> futures = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                int n = i;
                futures.add(pool.submit(() -> {
                    start.await();
                    return call.apply(n);
                }));
            }
            start.countDown();
            List<ResponseEntity<JsonNode>> responses = new ArrayList<>();
            for (Future<ResponseEntity<JsonNode>> f : futures) {
                responses.add(f.get(30, TimeUnit.SECONDS));
            }
            return responses;
        } finally {
            pool.shutdownNow();
        }
    }
}
