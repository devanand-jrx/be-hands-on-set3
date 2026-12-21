package in.tdb.rooms.booking;

import in.tdb.rooms.common.ApiException;
import in.tdb.rooms.room.Room;
import in.tdb.rooms.room.RoomRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {

    private final BookingRepository bookings;
    private final RoomRepository rooms;
    private final BookingRules rules;
    private final Clock clock;
    private final ZoneId zone;

    public BookingService(BookingRepository bookings, RoomRepository rooms, BookingRules rules,
                          Clock clock, ZoneId businessZone) {
        this.bookings = bookings;
        this.rooms = rooms;
        this.rules = rules;
        this.clock = clock;
        this.zone = businessZone;
    }

    @Transactional
    public BookingResponse create(CreateBookingRequest request) {
        Room room = rooms.findById(request.roomId())
                .orElseThrow(() -> ApiException.notFound("Room", request.roomId()));
        if (!room.isActive()) {
            throw ApiException.unprocessable("ROOM_INACTIVE", "Room " + room.getName() + " is not active");
        }
        Set<String> attendees = attendeesIncludingOrganiser(request);
        rules.check(request.startTime(), request.endTime(), attendees.size(), room.getCapacity());

        Instant startAt = request.startTime().atZone(zone).toInstant();
        Instant endAt = request.endTime().atZone(zone).toInstant();
        rejectOverlap(room, startAt, endAt);

        Booking booking = new Booking(room, request.title(), request.organiserEmail(), attendees,
                startAt, endAt, clock.instant().truncatedTo(ChronoUnit.MICROS));
        return BookingResponse.from(bookings.save(booking), zone);
    }

    @Transactional(readOnly = true)
    public BookingResponse get(Long id) {
        return bookings.findWithDetails(id)
                .map(b -> BookingResponse.from(b, zone))
                .orElseThrow(() -> ApiException.notFound("Booking", id));
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> listForRoomOnDay(Long roomId, LocalDate date) {
        if (!rooms.existsById(roomId)) {
            throw ApiException.notFound("Room", roomId);
        }
        Instant dayStart = date.atStartOfDay(zone).toInstant();
        Instant nextDayStart = date.plusDays(1).atStartOfDay(zone).toInstant();
        return bookings.findForRoomOnDay(roomId, dayStart, nextDayStart, BookingStatus.ACTIVE).stream()
                .map(b -> BookingResponse.from(b, zone))
                .toList();
    }

    @Transactional
    public BookingResponse cancel(Long id) {
        if (!bookings.existsById(id)) {
            throw ApiException.notFound("Booking", id);
        }
        bookings.cancelIfActive(id, clock.instant().truncatedTo(ChronoUnit.MICROS),
                BookingStatus.ACTIVE, BookingStatus.CANCELLED);
        return get(id);
    }

    private void rejectOverlap(Room room, Instant startAt, Instant endAt) {
        List<Booking> clashes = bookings.findOverlapping(room.getId(), startAt, endAt, BookingStatus.ACTIVE);
        if (!clashes.isEmpty()) {
            Booking clash = clashes.get(0);
            throw new ApiException(HttpStatus.CONFLICT, "BOOKING_OVERLAP",
                    "Room " + room.getName() + " is already booked from " + local(clash.getStartAt()) + " to "
                            + local(clash.getEndAt()) + " by booking " + clash.getId()
                            + " (" + clash.getTitle() + ")");
        }
    }

    private LocalDateTime local(Instant instant) {
        return LocalDateTime.ofInstant(instant, zone);
    }

    private static Set<String> attendeesIncludingOrganiser(CreateBookingRequest request) {
        Set<String> attendees = new LinkedHashSet<>();
        attendees.add(request.organiserEmail());
        attendees.addAll(request.attendeeEmails());
        return attendees;
    }
}
