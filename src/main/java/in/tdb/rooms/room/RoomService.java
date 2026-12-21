package in.tdb.rooms.room;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RoomService {

    private final RoomRepository rooms;

    public RoomService(RoomRepository rooms) {
        this.rooms = rooms;
    }

    @Transactional(readOnly = true)
    public List<RoomResponse> list() {
        return rooms.findAllByOrderByIdAsc().stream().map(RoomResponse::from).toList();
    }
}
