package in.tdb.rooms.booking;

import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BookingController {

    static final String REPLAYED_HEADER = "Idempotent-Replayed";

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping("/api/bookings")
    public ResponseEntity<BookingResponse> create(
            @Valid @RequestBody CreateBookingRequest request,
            @RequestHeader(value = BookingService.IDEMPOTENCY_HEADER, required = false) String idempotencyKey) {
        CreatedBooking created = bookingService.create(request, idempotencyKey);
        return ResponseEntity.created(URI.create("/api/bookings/" + created.booking().id()))
                .header(REPLAYED_HEADER, String.valueOf(created.replayed()))
                .body(created.booking());
    }

    @GetMapping("/api/bookings/{id}")
    public BookingResponse get(@PathVariable Long id) {
        return bookingService.get(id);
    }

    @PostMapping("/api/bookings/{id}/cancel")
    public BookingResponse cancel(@PathVariable Long id) {
        return bookingService.cancel(id);
    }

    @GetMapping("/api/rooms/{roomId}/bookings")
    public List<BookingResponse> listForRoomOnDay(@PathVariable Long roomId,
                                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return bookingService.listForRoomOnDay(roomId, date);
    }
}
