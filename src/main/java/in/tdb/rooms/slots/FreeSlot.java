package in.tdb.rooms.slots;

import in.tdb.rooms.room.RoomResponse;
import java.time.LocalDateTime;
import java.util.List;

public record FreeSlot(LocalDateTime start, LocalDateTime end, List<RoomResponse> rooms) {
}
