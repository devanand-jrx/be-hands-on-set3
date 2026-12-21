package in.tdb.rooms.slots;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import in.tdb.rooms.support.IntegrationTest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class FreeSlotsTest extends IntegrationTest {

    @Test
    void attendeesWithOverlappingOwnBookingsShareExactlyThreeSlotsOfThirtyMinutesOrMore() {
        LocalDate day = unusedDay();
        String a = uniqueEmail("a");
        String b = uniqueEmail("b");
        bookId(VEGA_CAPACITY_8, day, "10:00", "11:00", a);
        bookId(LYRA_CAPACITY_6, day, "09:30", "10:30", a);
        bookId(SIRIUS_CAPACITY_12, day, "13:00", "14:00", b);
        bookId(POLARIS_CAPACITY_20, day, "13:15", "13:45", b);

        ResponseEntity<JsonNode> response = freeSlots(day, 30, a, b);

        assertStatus(response, HttpStatus.OK);
        assertThat(spans(response.getBody())).containsExactly("09:00-09:30", "11:00-13:00", "14:00-18:00");
    }

    @Test
    void aBookingNestedInsideAnotherNeverOpensAFalseGap() {
        LocalDate day = unusedDay();
        String b = uniqueEmail("b");
        bookId(SIRIUS_CAPACITY_12, day, "13:00", "14:00", b);
        bookId(POLARIS_CAPACITY_20, day, "13:15", "13:45", b);

        assertThat(spans(freeSlots(day, 15, b).getBody())).containsExactly("09:00-13:00", "14:00-18:00");
    }

    @Test
    void gapsShorterThanTheDurationAreLeftOut() {
        LocalDate day = unusedDay();
        String a = uniqueEmail("a");
        bookId(VEGA_CAPACITY_8, day, "09:15", "13:15", "x@example.com", a);
        bookId(LYRA_CAPACITY_6, day, "13:15", "17:00", a);

        assertThat(spans(freeSlots(day, 30, a).getBody())).containsExactly("17:00-18:00");
        assertThat(spans(freeSlots(day, 15, a).getBody())).containsExactly("09:00-09:15", "17:00-18:00");
    }

    @Test
    void cancelledBookingsDoNotMakeAnAttendeeBusy() {
        LocalDate day = unusedDay();
        String a = uniqueEmail("a");
        long id = bookId(VEGA_CAPACITY_8, day, "10:00", "11:00", a);
        post("/api/bookings/" + id + "/cancel", null);

        assertThat(spans(freeSlots(day, 60, a).getBody())).containsExactly("09:00-18:00");
    }

    @Test
    void eachSlotListsOnlyActiveRoomsFreeForTheWholeSlotAndBigEnoughForTheGroup() {
        LocalDate day = unusedDay();
        String[] group = {uniqueEmail("a"), uniqueEmail("b"), uniqueEmail("c"), uniqueEmail("d"), uniqueEmail("e")};
        bookId(VEGA_CAPACITY_8, day, "12:00", "12:30", "outsider@example.com");

        JsonNode slots = freeSlots(day, 60, group).getBody();

        assertThat(spans(slots)).containsExactly("09:00-18:00");
        assertThat(slots.get(0).get("rooms")).extracting(r -> r.get("name").asText())
                .containsExactly("Lyra", "Sirius", "Polaris");
    }

    @Test
    void missingAttendeesOrDurationOutsideTheWorkingDayIs400() {
        LocalDate day = unusedDay();
        assertStatus(get("/api/free-slots?date={d}&durationMinutes=30", day), HttpStatus.BAD_REQUEST);
        assertStatus(freeSlots(day, 0, "a@example.com"), HttpStatus.BAD_REQUEST);
        assertStatus(freeSlots(day, 541, "a@example.com"), HttpStatus.BAD_REQUEST);
        assertStatus(freeSlots(day, 30, "not-an-email"), HttpStatus.BAD_REQUEST);
    }

    private ResponseEntity<JsonNode> freeSlots(LocalDate day, int minutes, String... attendees) {
        return get("/api/free-slots?date={d}&durationMinutes={m}&attendees={a}", day, minutes,
                String.join(",", attendees));
    }

    private static List<String> spans(JsonNode slots) {
        List<String> spans = new ArrayList<>();
        slots.forEach(s -> spans.add(s.get("start").asText().substring(11, 16) + "-"
                + s.get("end").asText().substring(11, 16)));
        return spans;
    }
}
