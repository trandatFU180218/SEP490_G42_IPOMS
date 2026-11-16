package vn.ipoms.exception;

/**
 * Unique value already exists (MSG-CM-16): {0} field, {1} value.
 */
public class DuplicateResourceException extends AppException {

    public DuplicateResourceException(String field, Object value) {
        super(ErrorCode.DUPLICATE_RESOURCE, field, value);
    }
}
