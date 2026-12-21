package in.tdb.rooms.booking;

import in.tdb.rooms.common.ApiError;
import in.tdb.rooms.common.InvalidFieldsException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class BookingRules {

    public static final LocalTime DAY_OPENS = LocalTime.of(9, 0);
    public static final LocalTime DAY_CLOSES = LocalTime.of(18, 0);
    static final int SLOT_STEP_MINUTES = 15;
    static final Duration LONGEST_BOOKING = Duration.ofHours(4);

    private final Clock clock;
    private final ZoneId zone;

    public BookingRules(Clock clock, ZoneId businessZone) {
        this.clock = clock;
        this.zone = businessZone;
    }

    public void check(LocalDateTime start, LocalDateTime end, int attendeeCount, int roomCapacity) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (!start.isBefore(end)) {
            errors.putIfAbsent("endTime", "must be after startTime");
        }
        if (!start.toLocalDate().equals(end.toLocalDate())) {
            errors.putIfAbsent("endTime", "must be on the same day as startTime");
        }
        if (start.toLocalTime().isBefore(DAY_OPENS)) {
            errors.putIfAbsent("startTime", "must be at or after " + DAY_OPENS);
        }
        if (end.toLocalTime().isAfter(DAY_CLOSES)) {
            errors.putIfAbsent("endTime", "must be at or before " + DAY_CLOSES);
        }
        if (!onStep(start)) {
            errors.putIfAbsent("startTime", "must be on a " + SLOT_STEP_MINUTES + "-minute step");
        }
        if (!onStep(end)) {
            errors.putIfAbsent("endTime", "must be on a " + SLOT_STEP_MINUTES + "-minute step");
        }
        if (Duration.between(start, end).compareTo(LONGEST_BOOKING) > 0) {
            errors.putIfAbsent("endTime", "booking can last at most " + LONGEST_BOOKING.toHours() + " hours");
        }
        if (start.atZone(zone).toInstant().isBefore(clock.instant())) {
            errors.putIfAbsent("startTime", "must not be in the past");
        }
        if (attendeeCount > roomCapacity) {
            errors.putIfAbsent("attendeeEmails",
                    attendeeCount + " attendees exceed the room capacity of " + roomCapacity);
        }
        if (!errors.isEmpty()) {
            List<ApiError.FieldError> fieldErrors = errors.entrySet().stream()
                    .map(e -> new ApiError.FieldError(e.getKey(), e.getValue()))
                    .toList();
            throw new InvalidFieldsException(fieldErrors);
        }
    }

    private static boolean onStep(LocalDateTime time) {
        return time.getMinute() % SLOT_STEP_MINUTES == 0 && time.getSecond() == 0 && time.getNano() == 0;
    }
}
