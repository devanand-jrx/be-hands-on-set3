package in.tdb.rooms.slots;

import in.tdb.rooms.booking.Booking;
import in.tdb.rooms.booking.BookingRepository;
import in.tdb.rooms.booking.BookingRules;
import in.tdb.rooms.booking.BookingStatus;
import in.tdb.rooms.room.Room;
import in.tdb.rooms.room.RoomRepository;
import in.tdb.rooms.room.RoomResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FreeSlotService {

    private final BookingRepository bookings;
    private final RoomRepository rooms;
    private final ZoneId zone;

    public FreeSlotService(BookingRepository bookings, RoomRepository rooms, ZoneId businessZone) {
        this.bookings = bookings;
        this.rooms = rooms;
        this.zone = businessZone;
    }

    @Transactional(readOnly = true)
    public List<FreeSlot> commonFreeSlots(LocalDate date, int minimumMinutes, Set<String> attendees) {
        Instant dayOpens = date.atTime(BookingRules.DAY_OPENS).atZone(zone).toInstant();
        Instant dayCloses = date.atTime(BookingRules.DAY_CLOSES).atZone(zone).toInstant();
        Duration minimum = Duration.ofMinutes(minimumMinutes);

        List<Booking> busy = bookings.findAttendedBetween(attendees, dayOpens, dayCloses, BookingStatus.ACTIVE);
        List<Interval> gaps = gapsBetween(busy, dayOpens, dayCloses).stream()
                .filter(gap -> gap.length().compareTo(minimum) >= 0)
                .toList();
        if (gaps.isEmpty()) {
            return List.of();
        }

        List<Room> bigEnough = rooms.findByActiveTrueAndCapacityGreaterThanEqualOrderByCapacityAscIdAsc(attendees.size());
        Map<Long, List<Interval>> roomBusy = roomBookings(bigEnough, dayOpens, dayCloses);
        return gaps.stream()
                .map(gap -> new FreeSlot(local(gap.start()), local(gap.end()), roomsFreeFor(gap, bigEnough, roomBusy)))
                .toList();
    }

    private static List<Interval> gapsBetween(List<Booking> busy, Instant dayOpens, Instant dayCloses) {
        List<Booking> byStart = busy.stream().sorted(Comparator.comparing(Booking::getStartAt)).toList();
        List<Interval> gaps = new ArrayList<>();
        Instant freeFrom = dayOpens;
        for (Booking booking : byStart) {
            if (booking.getStartAt().isAfter(freeFrom)) {
                gaps.add(new Interval(freeFrom, booking.getStartAt()));
            }
            if (booking.getEndAt().isAfter(freeFrom)) {
                freeFrom = booking.getEndAt();
            }
        }
        if (dayCloses.isAfter(freeFrom)) {
            gaps.add(new Interval(freeFrom, dayCloses));
        }
        return gaps;
    }

    private Map<Long, List<Interval>> roomBookings(List<Room> candidates, Instant dayOpens, Instant dayCloses) {
        if (candidates.isEmpty()) {
            return Map.of();
        }
        List<Long> roomIds = candidates.stream().map(Room::getId).toList();
        return bookings.findInRoomsBetween(roomIds, dayOpens, dayCloses, BookingStatus.ACTIVE).stream()
                .collect(Collectors.groupingBy(b -> b.getRoom().getId(),
                        Collectors.mapping(b -> new Interval(b.getStartAt(), b.getEndAt()), Collectors.toList())));
    }

    private static List<RoomResponse> roomsFreeFor(Interval slot, List<Room> candidates,
                                                   Map<Long, List<Interval>> roomBusy) {
        return candidates.stream()
                .filter(room -> roomBusy.getOrDefault(room.getId(), List.of()).stream().noneMatch(slot::overlaps))
                .map(RoomResponse::from)
                .toList();
    }

    private LocalDateTime local(Instant instant) {
        return LocalDateTime.ofInstant(instant, zone);
    }

    private record Interval(Instant start, Instant end) {

        Duration length() {
            return Duration.between(start, end);
        }

        boolean overlaps(Interval other) {
            return start.isBefore(other.end) && end.isAfter(other.start);
        }
    }
}
