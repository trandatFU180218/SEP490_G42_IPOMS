package vn.ipoms.dto.response.account;

public record ResetPasswordResponse(String temporaryPassword) {

    @Override
    public String toString() {
        return "ResetPasswordResponse[temporaryPassword=redacted]";
    }
}
