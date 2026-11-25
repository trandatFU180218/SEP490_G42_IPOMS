package vn.ipoms.dto.response.account;

public record CreatedUserResponse(UserResponse account, String pin, String temporaryPassword) {
    @Override
    public String toString() {
        return "CreatedUserResponse[pin=redacted, temporaryPassword=redacted]";
    }
}
