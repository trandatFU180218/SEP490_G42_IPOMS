package vn.ipoms.service.catalog.impl;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.response.catalog.TechnicalLimitResponse;
import vn.ipoms.mapper.catalog.TechnicalLimitMapper;
import vn.ipoms.repository.catalog.TechnicalLimitRepository;
import vn.ipoms.service.catalog.TechnicalLimitService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TechnicalLimitServiceImpl implements TechnicalLimitService {

    private final TechnicalLimitRepository technicalLimitRepository;
    private final TechnicalLimitMapper technicalLimitMapper;

    @Override
    public List<TechnicalLimitResponse> getActiveLimits() {
        return technicalLimitRepository.findAllActive().stream()
                .map(technicalLimitMapper::toResponse)
                .toList();
    }
}
