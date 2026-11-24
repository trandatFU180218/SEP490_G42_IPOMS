package vn.ipoms.service.account.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.audit.AuditAction;
import vn.ipoms.audit.Auditable;
import vn.ipoms.dto.request.account.UpdateSystemParameterRequest;
import vn.ipoms.dto.response.account.SystemParameterResponse;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.entity.enums.ParameterValueType;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.account.SystemParameterService;
import vn.ipoms.mapper.account.SystemParameterMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminSystemParameterServiceImpl implements SystemParameterService {

    private static final String MIN_CREDIT_LIMIT = "MIN_CREDIT_LIMIT";
    private static final String MAX_CREDIT_LIMIT = "MAX_CREDIT_LIMIT";

    private final SystemParameterRepository repository;
    private final DealerRepository dealerRepository;
    private final UserRepository userRepository;
    private final SystemParameterMapper systemParameterMapper;

    @Override
    public List<SystemParameterResponse> getParameters() {
        List<SystemParameter> parameters = repository.findAllByOrderByParamKeyAsc();
        Map<Long, String> usernames = usernames(parameters);
        return parameters.stream()
                .map(parameter -> systemParameterMapper.toResponse(parameter, usernames))
                .toList();
    }

    @Override
    public SystemParameterResponse getParameter(String key) {
        return repository.findByParamKey(key.trim().toUpperCase(Locale.ROOT))
                .map(this::toResponse)
                .orElseGet(() -> defaultParameter(key));
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.UPDATE, entity = "SystemParameter", reasonArgument = 1)
    public SystemParameterResponse updateParameter(String key, UpdateSystemParameterRequest request) {
        SystemParameter parameter = repository.findByParamKey(key.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(ResourceNotFoundException::new);
        if (!request.getVersion().equals(parameter.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }
        String normalized = normalize(parameter, request.getValue());
        validateCrossParameterRule(parameter.getParamKey(), normalized);
        validateAffectedDealers(parameter.getParamKey(), normalized, request.isConfirmAffectedDealers());
        parameter.setParamValue(normalized);
        parameter.setUpdatedBy(SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED)));
        return toResponse(repository.saveAndFlush(parameter));
    }

    private SystemParameterResponse toResponse(SystemParameter parameter) {
        return systemParameterMapper.toResponse(parameter, usernames(List.of(parameter)));
    }

    /** Usernames of the last editors, in one query (no N+1 over the parameter list). */
    private Map<Long, String> usernames(List<SystemParameter> parameters) {
        Set<Long> ids = parameters.stream().map(SystemParameter::getUpdatedBy)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(User::getId, User::getUsername));
    }

    private String normalize(SystemParameter parameter, String rawValue) {
        String value = rawValue == null ? "" : rawValue.trim();
        try {
            return switch (parameter.getValueType()) {
                case INT -> normalizeInteger(parameter, value);
                case DECIMAL -> normalizeDecimal(parameter, value);
                case BOOLEAN -> normalizeBoolean(value);
                case STRING -> value;
            };
        } catch (NumberFormatException ex) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
    }

    private String normalizeInteger(SystemParameter parameter, String value) {
        if (!value.matches("^-?[0-9]+$")) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
        BigDecimal number = new BigDecimal(value);
        validateRange(parameter, number);
        return number.toBigIntegerExact().toString();
    }

    private String normalizeDecimal(SystemParameter parameter, String value) {
        BigDecimal number = new BigDecimal(value).stripTrailingZeros();
        validateRange(parameter, number);
        return number.toPlainString();
    }

    private String normalizeBoolean(String value) {
        if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
        return value.toLowerCase(Locale.ROOT);
    }

    private void validateRange(SystemParameter parameter, BigDecimal number) {
        if (parameter.getMinValue() != null
                && number.compareTo(new BigDecimal(parameter.getMinValue())) < 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
        if (parameter.getMaxValue() != null
                && number.compareTo(new BigDecimal(parameter.getMaxValue())) > 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE);
        }
    }

    private void validateCrossParameterRule(String key, String newValue) {
        if (!MIN_CREDIT_LIMIT.equals(key) && !MAX_CREDIT_LIMIT.equals(key)) {
            return;
        }
        BigDecimal min = new BigDecimal(MIN_CREDIT_LIMIT.equals(key) ? newValue
                : currentValue(MIN_CREDIT_LIMIT));
        BigDecimal max = new BigDecimal(MAX_CREDIT_LIMIT.equals(key) ? newValue
                : currentValue(MAX_CREDIT_LIMIT));
        if (max.compareTo(min) < 0) {
            throw new AppException(ErrorCode.INVALID_CREDIT_LIMIT_RANGE);
        }
    }

    private String currentValue(String key) {
        return repository.findByParamKey(key)
                .map(SystemParameter::getParamValue)
                .orElseThrow(ResourceNotFoundException::new);
    }

    private void validateAffectedDealers(String key, String newValue, boolean confirmed) {
        long affected;
        if (MIN_CREDIT_LIMIT.equals(key)) {
            affected = dealerRepository.countByCreditLimitLessThan(new BigDecimal(newValue));
        } else if (MAX_CREDIT_LIMIT.equals(key)) {
            affected = dealerRepository.countByCreditLimitGreaterThan(new BigDecimal(newValue));
        } else {
            return;
        }

        if (affected > 0 && !confirmed) {
            throw new AppException(
                    ErrorCode.PARAMETER_AFFECTED_DEALERS_CONFIRMATION_REQUIRED, affected);
        }
    }

    private SystemParameterResponse defaultParameter(String rawKey) {
        String key = rawKey.trim().toUpperCase(Locale.ROOT);
        String value = switch (key) {
            case "DIA_MAX" -> "75";
            case "STATION_IDLE_MINUTES", "IDLE" -> "5";
            case "MAX_DISCOUNT_PERCENT" -> "65";
            case "CREDIT_WARNING_PERCENT" -> "80";
            case "DUE_SOON_DAYS" -> "1";
            case "DUE_SOON_PAYMENT_DAYS" -> "5";
            case "DEFAULT_PAYMENT_TERM_DAYS" -> "30";
            default -> "0";
        };
        return new SystemParameterResponse(null, key, value, null, null, null,
                null, "Fallback used when the parameter has not been seeded", null, null, null, null);
    }
}
