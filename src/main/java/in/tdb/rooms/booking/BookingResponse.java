package in.tdb.rooms.booking;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Stream;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record BookingResponse(Long id, Long roomId, String roomName, String title, String organiserEmail,
                              List<String> attendeeEmails, LocalDateTime startTime, LocalDateTime endTime,
                              BookingStatus status, Instant createdAt, Instant cancelledAt) {

    public static BookingResponse from(Booking booking, ZoneId zone) {
        return new BookingResponse(booking.getId(), booking.getRoom().getId(), booking.getRoom().getName(),
                booking.getTitle(), booking.getOrganiserEmail(), organiserFirstThenSorted(booking),
                LocalDateTime.ofInstant(booking.getStartAt(), zone), LocalDateTime.ofInstant(booking.getEndAt(), zone),
                booking.getStatus(), booking.getCreatedAt(), booking.getCancelledAt());
    }

    private static List<String> organiserFirstThenSorted(Booking booking) {
        Stream<String> others = booking.getAttendees().stream()
                .filter(email -> !email.equals(booking.getOrganiserEmail()))
                .sorted();
        return Stream.concat(Stream.of(booking.getOrganiserEmail()), others).toList();
    }
}
