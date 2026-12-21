package in.tdb.rooms.room;

public record RoomResponse(Long id, String name, int capacity, boolean active) {

    public static RoomResponse from(Room room) {
        return new RoomResponse(room.getId(), room.getName(), room.getCapacity(), room.isActive());
    }
}
