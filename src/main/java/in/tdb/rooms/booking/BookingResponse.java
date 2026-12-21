package in.tdb.rooms.booking;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record BookingResponse(Long id, Long roomId, String roomName, String title, String organiserEmail,
                              List<String> attendeeEmails, LocalDateTime startTime, LocalDateTime endTime,
                              BookingStatus status, Instant createdAt, Instant cancelledAt) {

    public static BookingResponse from(Booking booking, ZoneId zone) {
        return new BookingResponse(booking.getId(), booking.getRoom().getId(), booking.getRoom().getName(),
                booking.getTitle(), booking.getOrganiserEmail(), List.copyOf(booking.getAttendees()),
                LocalDateTime.ofInstant(booking.getStartAt(), zone), LocalDateTime.ofInstant(booking.getEndAt(), zone),
                booking.getStatus(), booking.getCreatedAt(), booking.getCancelledAt());
    }
}
