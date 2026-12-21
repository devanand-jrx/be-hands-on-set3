package in.tdb.rooms.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiError(Instant timestamp, int status, String code, String message, String path,
                       List<FieldError> fieldErrors) {

    public record FieldError(String field, String message) {
    }
}
