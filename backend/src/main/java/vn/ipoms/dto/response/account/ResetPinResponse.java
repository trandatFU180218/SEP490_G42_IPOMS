package vn.ipoms.dto.response.account;

public record ResetPinResponse(String employeeCode, String pin) {
    @Override
    public String toString() {
        return "ResetPinResponse[pin=redacted]";
    }
}
