package in.tdb.rooms.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.rooms.support.IntegrationTest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class RoomBookingTest extends IntegrationTest {

    @Test
    void tenToElevenThenTenThirtyToElevenThirtyIs409AndElevenToTwelveIs201() {
        LocalDate day = unusedDay();
        ResponseEntity<JsonNode> first = book(VEGA_CAPACITY_8, day, "10:00", "11:00");
        assertStatus(first, HttpStatus.CREATED);
        long firstId = first.getBody().get("id").asLong();

        ResponseEntity<JsonNode> overlapping = book(VEGA_CAPACITY_8, day, "10:30", "11:30");
        assertStatus(overlapping, HttpStatus.CONFLICT);
        assertThat(overlapping.getBody().get("code").asText()).isEqualTo("BOOKING_OVERLAP");
        assertThat(overlapping.getBody().get("message").asText()).contains("booking " + firstId);

        assertStatus(book(VEGA_CAPACITY_8, day, "11:00", "12:00"), HttpStatus.CREATED);
    }

    @Test
    void bookingThatCompletelyCoversAnExistingOneIsRejected() {
        LocalDate day = unusedDay();
        assertStatus(book(VEGA_CAPACITY_8, day, "10:00", "10:30"), HttpStatus.CREATED);

        assertStatus(book(VEGA_CAPACITY_8, day, "09:00", "12:00"), HttpStatus.CONFLICT);
    }

    @Test
    void sameTimeInAnotherRoomIsAllowed() {
        LocalDate day = unusedDay();
        assertStatus(book(VEGA_CAPACITY_8, day, "10:00", "11:00"), HttpStatus.CREATED);

        assertStatus(book(LYRA_CAPACITY_6, day, "10:00", "11:00"), HttpStatus.CREATED);
    }

    @Test
    void cancelledBookingNoLongerBlocksTheRoomAndASecondCancelChangesNothing() {
        LocalDate day = unusedDay();
        long id = bookId(VEGA_CAPACITY_8, day, "10:00", "11:00", "asha@example.com");

        ResponseEntity<JsonNode> cancelled = post("/api/bookings/" + id + "/cancel", null);
        assertStatus(cancelled, HttpStatus.OK);
        assertThat(cancelled.getBody().get("status").asText()).isEqualTo("CANCELLED");
        String cancelledAt = cancelled.getBody().get("cancelledAt").asText();

        ResponseEntity<JsonNode> again = post("/api/bookings/" + id + "/cancel", null);
        assertStatus(again, HttpStatus.OK);
        assertThat(again.getBody().get("cancelledAt").asText()).isEqualTo(cancelledAt);

        assertStatus(book(VEGA_CAPACITY_8, day, "10:00", "11:00"), HttpStatus.CREATED);
    }

    @Test
    void roomBookingsForADateAreListedInTimeOrderWithoutCancelledOnes() {
        LocalDate day = unusedDay();
        long afternoon = bookId(VEGA_CAPACITY_8, day, "14:00", "15:00", "asha@example.com");
        long morning = bookId(VEGA_CAPACITY_8, day, "09:00", "09:30", "asha@example.com");
        long cancelled = bookId(VEGA_CAPACITY_8, day, "11:00", "12:00", "asha@example.com");
        post("/api/bookings/" + cancelled + "/cancel", null);
        bookId(VEGA_CAPACITY_8, unusedDay(), "09:00", "10:00", "asha@example.com");

        ResponseEntity<JsonNode> list = get("/api/rooms/{room}/bookings?date={date}", VEGA_CAPACITY_8, day);

        assertStatus(list, HttpStatus.OK);
        assertThat(ids(list.getBody())).containsExactly(morning, afternoon);
    }

    @Test
    void organiserIsAlwaysAnAttendeeAndEmailsAreNormalised() {
        LocalDate day = unusedDay();
        long id = bookId(VEGA_CAPACITY_8, day, "10:00", "11:00", " Asha@Example.com ",
                "ravi@example.com", "ASHA@example.com");

        JsonNode booking = get("/api/bookings/" + id).getBody();

        assertThat(booking.get("organiserEmail").asText()).isEqualTo("asha@example.com");
        assertThat(booking.get("attendeeEmails")).extracting(JsonNode::asText)
                .containsExactly("asha@example.com", "ravi@example.com");
        assertThat(booking.get("startTime").asText()).isEqualTo(day + "T10:00:00");
    }

    @Test
    void ruleBreakingTimesGetOneMessagePerInvalidField() {
        LocalDate day = unusedDay();
        ResponseEntity<JsonNode> response = book(VEGA_CAPACITY_8, day, "08:50", "18:30");

        assertStatus(response, HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().get("code").asText()).isEqualTo("VALIDATION_FAILED");
        assertThat(fieldErrors(response.getBody()))
                .containsOnlyKeys("startTime", "endTime")
                .containsEntry("startTime", "must be at or after 09:00")
                .containsEntry("endTime", "must be at or before 18:00");
    }

    @Test
    void bookingLongerThanFourHoursOffStepOrEndingFirstIsRejected() {
        LocalDate day = unusedDay();
        assertThat(fieldErrors(book(VEGA_CAPACITY_8, day, "09:00", "13:15").getBody()))
                .containsEntry("endTime", "booking can last at most 4 hours");
        assertThat(fieldErrors(book(VEGA_CAPACITY_8, day, "09:10", "10:00").getBody()))
                .containsEntry("startTime", "must be on a 15-minute step");
        assertThat(fieldErrors(book(VEGA_CAPACITY_8, day, "11:00", "10:00").getBody()))
                .containsEntry("endTime", "must be after startTime");
        assertStatus(book(VEGA_CAPACITY_8, day, "09:00", "13:00"), HttpStatus.CREATED);
    }

    @Test
    void bookingInThePastIsRejectedButStartingNowIsAllowed() {
        LocalDate today = NOW.toLocalDate();
        clock.set(today.atTime(10, 0).atZone(IST).toInstant());

        assertThat(fieldErrors(book(VEGA_CAPACITY_8, today, "09:45", "10:30").getBody()))
                .containsEntry("startTime", "must not be in the past");
        assertStatus(book(VEGA_CAPACITY_8, today, "10:00", "10:15"), HttpStatus.CREATED);
    }

    @Test
    void attendeesBeyondRoomCapacityAreRejected() {
        ResponseEntity<JsonNode> response = post("/api/bookings", bookingBody(ORION_CAPACITY_4, unusedDay(),
                "10:00", "11:00", "a@example.com", "b@example.com", "c@example.com", "d@example.com",
                "e@example.com"));

        assertStatus(response, HttpStatus.BAD_REQUEST);
        assertThat(fieldErrors(response.getBody()))
                .containsEntry("attendeeEmails", "5 attendees exceed the room capacity of 4");
    }

    @Test
    void missingAndMalformedFieldsAreEachNamed() {
        Map<String, Object> body = bookingBody(VEGA_CAPACITY_8, unusedDay(), "10:00", "11:00", "not-an-email");
        body.put("title", " ");
        body.remove("startTime");

        ResponseEntity<JsonNode> response = post("/api/bookings", body);

        assertStatus(response, HttpStatus.BAD_REQUEST);
        assertThat(fieldErrors(response.getBody())).containsOnlyKeys("title", "organiserEmail", "startTime");
    }

    @Test
    void unknownRoomOrBookingIs404AndInactiveRoomIs422() {
        LocalDate day = unusedDay();
        assertStatus(book(999, day, "10:00", "11:00"), HttpStatus.NOT_FOUND);
        assertStatus(get("/api/bookings/999999"), HttpStatus.NOT_FOUND);
        assertStatus(post("/api/bookings/999999/cancel", null), HttpStatus.NOT_FOUND);
        assertStatus(get("/api/rooms/999/bookings?date={date}", day), HttpStatus.NOT_FOUND);
        assertStatus(book(DRACO_INACTIVE, day, "10:00", "11:00"), HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void fiveOrMoreRoomsAreSeeded() {
        ResponseEntity<JsonNode> rooms = get("/api/rooms");

        assertStatus(rooms, HttpStatus.OK);
        assertThat(rooms.getBody().size()).isGreaterThanOrEqualTo(5);
    }

    private static List<Long> ids(JsonNode array) {
        List<Long> ids = new ArrayList<>();
        array.forEach(n -> ids.add(n.get("id").asLong()));
        return ids;
    }

    private static Map<String, String> fieldErrors(JsonNode body) {
        Map<String, String> errors = new java.util.LinkedHashMap<>();
        body.path("fieldErrors").forEach(e -> errors.putIfAbsent(e.get("field").asText(), e.get("message").asText()));
        return errors;
    }
}
