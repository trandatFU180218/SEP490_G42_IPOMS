package vn.ipoms.exception;

public class BusinessRuleException extends AppException {

    public BusinessRuleException(String message) {
        super(ErrorCode.BUSINESS_RULE_VIOLATION, message);
    }
}
