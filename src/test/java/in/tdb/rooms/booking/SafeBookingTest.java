package in.tdb.rooms.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.rooms.support.IntegrationTest;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class SafeBookingTest extends IntegrationTest {

    @Test
    void twentySimultaneousBookingsOfTheSameRoomAndTimeGiveOne201And19ConflictsAndOneRow() throws Exception {
        LocalDate day = unusedDay();

        List<ResponseEntity<JsonNode>> responses = simultaneously(20, n -> post("/api/bookings",
                bookingBody(VEGA_CAPACITY_8, day, "10:00", "11:00", uniqueEmail("organiser"))));

        assertThat(responses).filteredOn(r -> r.getStatusCode() == HttpStatus.CREATED).hasSize(1);
        assertThat(responses).filteredOn(r -> r.getStatusCode() == HttpStatus.CONFLICT)
                .as("%s", responses).hasSize(19);
        assertThat(bookingsInRoomOn(VEGA_CAPACITY_8, day)).isEqualTo(1);
    }

    @Test
    void retryingTheSameBookingRequestCreatesOnlyOneBooking() {
        LocalDate day = unusedDay();
        Map<String, Object> body = bookingBody(VEGA_CAPACITY_8, day, "10:00", "11:00", uniqueEmail("organiser"));
        String key = uniqueKey();

        ResponseEntity<JsonNode> first = postWithKey("/api/bookings", body, key);
        ResponseEntity<JsonNode> retry = postWithKey("/api/bookings", body, key);

        assertStatus(first, HttpStatus.CREATED);
        assertStatus(retry, HttpStatus.CREATED);
        assertThat(retry.getBody().get("id")).isEqualTo(first.getBody().get("id"));
        assertThat(first.getHeaders().getFirst("Idempotent-Replayed")).isEqualTo("false");
        assertThat(retry.getHeaders().getFirst("Idempotent-Replayed")).isEqualTo("true");
        assertThat(bookingsInRoomOn(VEGA_CAPACITY_8, day)).isEqualTo(1);
    }

    @Test
    void simultaneousRetriesWithOneKeyAllGetTheSameBooking() throws Exception {
        LocalDate day = unusedDay();
        Map<String, Object> body = bookingBody(VEGA_CAPACITY_8, day, "10:00", "11:00", uniqueEmail("organiser"));
        String key = uniqueKey();

        List<ResponseEntity<JsonNode>> responses = simultaneously(10, n -> postWithKey("/api/bookings", body, key));

        assertThat(responses).as("%s", responses).allMatch(r -> r.getStatusCode() == HttpStatus.CREATED);
        assertThat(responses).extracting(r -> r.getBody().get("id").asLong()).containsOnly(
                responses.get(0).getBody().get("id").asLong());
        assertThat(bookingsInRoomOn(VEGA_CAPACITY_8, day)).isEqualTo(1);
    }

    @Test
    void reusingAKeyForADifferentRequestIs422AndCreatesNothing() {
        LocalDate day = unusedDay();
        String key = uniqueKey();
        assertStatus(postWithKey("/api/bookings",
                bookingBody(VEGA_CAPACITY_8, day, "10:00", "11:00", uniqueEmail("organiser")), key), HttpStatus.CREATED);

        ResponseEntity<JsonNode> reused = postWithKey("/api/bookings",
                bookingBody(LYRA_CAPACITY_6, day, "10:00", "11:00", uniqueEmail("organiser")), key);

        assertStatus(reused, HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(reused.getBody().get("code").asText()).isEqualTo("IDEMPOTENCY_KEY_REUSED");
        assertThat(bookingsInRoomOn(LYRA_CAPACITY_6, day)).isZero();
    }

    private int bookingsInRoomOn(long roomId, LocalDate day) {
        return jdbc.queryForObject("""
                        select count(*) from booking
                        where room_id = ? and start_at >= ? and start_at < ?
                        """, Integer.class, roomId, day.atStartOfDay(IST).toOffsetDateTime(),
                day.plusDays(1).atStartOfDay(IST).toOffsetDateTime());
    }
}
