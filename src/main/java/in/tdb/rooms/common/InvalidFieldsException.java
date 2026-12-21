package in.tdb.rooms.common;

import java.util.List;

public class InvalidFieldsException extends RuntimeException {

    private final List<ApiError.FieldError> fieldErrors;

    public InvalidFieldsException(List<ApiError.FieldError> fieldErrors) {
        super("Request has invalid fields");
        this.fieldErrors = List.copyOf(fieldErrors);
    }

    public List<ApiError.FieldError> fieldErrors() {
        return fieldErrors;
    }
}
