package in.tdb.rooms.booking;

import in.tdb.rooms.room.Room;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "booking")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id")
    private Room room;

    private String title;

    private String organiserEmail;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "booking_attendee", joinColumns = @JoinColumn(name = "booking_id"))
    @Column(name = "email")
    private Set<String> attendees = new LinkedHashSet<>();

    private Instant startAt;

    private Instant endAt;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private BookingStatus status;

    private Instant createdAt;

    private Instant cancelledAt;

    private String idempotencyKey;

    private String requestHash;

    protected Booking() {
    }

    public Booking(Room room, String title, String organiserEmail, Set<String> attendees,
                   Instant startAt, Instant endAt, Instant createdAt, String idempotencyKey,
                   String requestHash) {
        this.room = room;
        this.title = title;
        this.organiserEmail = organiserEmail;
        this.attendees = new LinkedHashSet<>(attendees);
        this.startAt = startAt;
        this.endAt = endAt;
        this.status = BookingStatus.ACTIVE;
        this.createdAt = createdAt;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
    }

    public Long getId() {
        return id;
    }

    public Room getRoom() {
        return room;
    }

    public String getTitle() {
        return title;
    }

    public String getOrganiserEmail() {
        return organiserEmail;
    }

    public Set<String> getAttendees() {
        return attendees;
    }

    public Instant getStartAt() {
        return startAt;
    }

    public Instant getEndAt() {
        return endAt;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public String getRequestHash() {
        return requestHash;
    }
}
