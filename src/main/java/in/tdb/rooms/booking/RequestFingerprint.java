package in.tdb.rooms.booking;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import java.util.TreeSet;

final class RequestFingerprint {

    private RequestFingerprint() {
    }

    static String of(CreateBookingRequest request, Set<String> attendees) {
        String canonical = String.join("\n", String.valueOf(request.roomId()), request.title(),
                request.organiserEmail(), String.join(",", new TreeSet<>(attendees)),
                request.startTime().toString(), request.endTime().toString());
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by every JVM", e);
        }
    }
}
