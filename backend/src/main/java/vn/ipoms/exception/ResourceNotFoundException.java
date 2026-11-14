package vn.ipoms.exception;

/**
 * Record missing or outside the caller's data scope (MSG-CM-24).
 */
public class ResourceNotFoundException extends AppException {

    public ResourceNotFoundException() {
        super(ErrorCode.RESOURCE_NOT_FOUND);
    }
}
