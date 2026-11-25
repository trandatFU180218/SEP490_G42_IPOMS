package vn.ipoms.dto.response.dealer;

/** Result of creating a dealer or branch account. */
public record CreatedAccountResponse<T>(T record, boolean emailSent, String temporaryPassword) {

    public CreatedAccountResponse(T record, boolean emailSent) {
        this(record, emailSent, null);
    }

    @Override
    public String toString() {
        return "CreatedAccountResponse[emailSent=" + emailSent + "]";
    }
}
