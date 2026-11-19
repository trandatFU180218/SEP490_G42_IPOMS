package vn.ipoms.dto.response.dealer;

/** Result of creating a dealer or branch account. */
public record CreatedAccountResponse<T>(T record, boolean emailSent) {
}
