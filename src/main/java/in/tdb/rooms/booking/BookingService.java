package in.tdb.rooms.booking;

import in.tdb.rooms.common.ApiError;
import in.tdb.rooms.common.ApiException;
import in.tdb.rooms.common.InvalidFieldsException;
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
import java.util.Optional;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class BookingService {

    public static final String IDEMPOTENCY_HEADER = "Idempotency-Key";
    private static final int MAX_KEY_LENGTH = 100;

    private final BookingRepository bookings;
    private final RoomRepository rooms;
    private final BookingRules rules;
    private final Clock clock;
    private final ZoneId zone;
    private final TransactionTemplate transaction;

    public BookingService(BookingRepository bookings, RoomRepository rooms, BookingRules rules,
                          Clock clock, ZoneId businessZone, PlatformTransactionManager transactionManager) {
        this.bookings = bookings;
        this.rooms = rooms;
        this.rules = rules;
        this.clock = clock;
        this.zone = businessZone;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public CreatedBooking create(CreateBookingRequest request, String idempotencyKey) {
        String key = validKey(idempotencyKey);
        try {
            return transaction.execute(status -> createLocked(request, key));
        } catch (DataIntegrityViolationException duplicateKey) {
            if (key == null) {
                throw duplicateKey;
            }
            return transaction.execute(status -> bookings.findByIdempotencyKey(key)
                    .map(existing -> replay(existing, fingerprint(request)))
                    .orElseThrow(() -> duplicateKey));
        }
    }

    private CreatedBooking createLocked(CreateBookingRequest request, String key) {
        Room room = rooms.findByIdForUpdate(request.roomId())
                .orElseThrow(() -> ApiException.notFound("Room", request.roomId()));
        String requestHash = fingerprint(request);
        if (key != null) {
            Optional<Booking> earlier = bookings.findByIdempotencyKey(key);
            if (earlier.isPresent()) {
                return replay(earlier.get(), requestHash);
            }
        }
        if (!room.isActive()) {
            throw ApiException.unprocessable("ROOM_INACTIVE", "Room " + room.getName() + " is not active");
        }
        Set<String> attendees = attendeesIncludingOrganiser(request);
        rules.check(request.startTime(), request.endTime(), attendees.size(), room.getCapacity());

        Instant startAt = request.startTime().atZone(zone).toInstant();
        Instant endAt = request.endTime().atZone(zone).toInstant();
        rejectOverlap(room, startAt, endAt);

        Booking booking = new Booking(room, request.title(), request.organiserEmail(), attendees,
                startAt, endAt, clock.instant().truncatedTo(ChronoUnit.MICROS), key, key == null ? null : requestHash);
        return new CreatedBooking(BookingResponse.from(bookings.saveAndFlush(booking), zone), false);
    }

    private CreatedBooking replay(Booking earlier, String requestHash) {
        if (!requestHash.equals(earlier.getRequestHash())) {
            throw ApiException.unprocessable("IDEMPOTENCY_KEY_REUSED",
                    "Idempotency-Key was already used for a different booking request");
        }
        return new CreatedBooking(BookingResponse.from(earlier, zone), true);
    }

    private static String fingerprint(CreateBookingRequest request) {
        return RequestFingerprint.of(request, attendeesIncludingOrganiser(request));
    }

    private static String validKey(String idempotencyKey) {
        if (idempotencyKey == null) {
            return null;
        }
        String key = idempotencyKey.strip();
        if (key.isEmpty() || key.length() > MAX_KEY_LENGTH) {
            throw new InvalidFieldsException(List.of(new ApiError.FieldError(IDEMPOTENCY_HEADER,
                    "must be 1 to " + MAX_KEY_LENGTH + " characters")));
        }
        return key;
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
