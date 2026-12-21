package in.tdb.rooms.booking;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

public record CreateBookingRequest(
        @NotNull Long roomId,
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Email @Size(max = 254) String organiserEmail,
        @Size(max = 500) List<@NotBlank @Email @Size(max = 254) String> attendeeEmails,
        @NotNull LocalDateTime startTime,
        @NotNull LocalDateTime endTime) {

    public CreateBookingRequest {
        title = title == null ? null : title.strip();
        organiserEmail = normaliseEmail(organiserEmail);
        attendeeEmails = attendeeEmails == null
                ? List.of()
                : attendeeEmails.stream().map(CreateBookingRequest::normaliseEmail).toList();
    }

    private static String normaliseEmail(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}
