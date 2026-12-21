package in.tdb.rooms.booking;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @Query("""
            select b from Booking b
            where b.room.id = :roomId and b.status = :status
              and b.startAt < :endAt and b.endAt > :startAt
            order by b.startAt, b.id
            """)
    List<Booking> findOverlapping(@Param("roomId") Long roomId, @Param("startAt") Instant startAt,
                                  @Param("endAt") Instant endAt, @Param("status") BookingStatus status);

    @Query("""
            select distinct b from Booking b join fetch b.room left join fetch b.attendees
            where b.room.id = :roomId and b.status = :status
              and b.startAt >= :dayStart and b.startAt < :nextDayStart
            order by b.startAt, b.id
            """)
    List<Booking> findForRoomOnDay(@Param("roomId") Long roomId, @Param("dayStart") Instant dayStart,
                                   @Param("nextDayStart") Instant nextDayStart,
                                   @Param("status") BookingStatus status);

    @Query("select b from Booking b join fetch b.room left join fetch b.attendees where b.idempotencyKey = :key")
    Optional<Booking> findByIdempotencyKey(@Param("key") String key);

    @Query("""
            select distinct b from Booking b join b.attendees a
            where a in :emails and b.status = :status
              and b.startAt < :to and b.endAt > :from
            """)
    List<Booking> findAttendedBetween(@Param("emails") Collection<String> emails, @Param("from") Instant from,
                                      @Param("to") Instant to, @Param("status") BookingStatus status);

    @Query("""
            select b from Booking b
            where b.room.id in :roomIds and b.status = :status
              and b.startAt < :to and b.endAt > :from
            """)
    List<Booking> findInRoomsBetween(@Param("roomIds") Collection<Long> roomIds, @Param("from") Instant from,
                                     @Param("to") Instant to, @Param("status") BookingStatus status);

    @Query("select b from Booking b join fetch b.room left join fetch b.attendees where b.id = :id")
    Optional<Booking> findWithDetails(@Param("id") Long id);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Booking b set b.status = :cancelled, b.cancelledAt = :now
            where b.id = :id and b.status = :active
            """)
    int cancelIfActive(@Param("id") Long id, @Param("now") Instant now,
                       @Param("active") BookingStatus active, @Param("cancelled") BookingStatus cancelled);
}
