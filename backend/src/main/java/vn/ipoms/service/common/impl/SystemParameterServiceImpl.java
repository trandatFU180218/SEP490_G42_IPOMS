package vn.ipoms.service.common.impl;

import java.math.BigDecimal;
import java.util.Optional;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.service.common.SystemParameterService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SystemParameterServiceImpl implements SystemParameterService {

    private final SystemParameterRepository systemParameterRepository;

    @Override
    public BigDecimal getRequiredDecimal(String key) {
        String value = systemParameterRepository.findByParamKey(key)
                .map(SystemParameter::getParamValue)
                .orElseThrow(() -> new AppException(ErrorCode.INTERNAL_ERROR,
                        new IllegalStateException("Missing system parameter: " + key)));

        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException exception) {
            throw new AppException(ErrorCode.INTERNAL_ERROR,
                    new IllegalStateException("Invalid numeric system parameter: " + key, exception));
        }
    }

    @Override
    public Optional<String> findText(String key) {
        return systemParameterRepository.findByParamKey(key)
                .map(SystemParameter::getParamValue)
                .map(String::strip)
                .filter(value -> !value.isEmpty());
    }
}
