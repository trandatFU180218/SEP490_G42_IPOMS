package vn.ipoms.service.catalog.impl;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.response.catalog.AdditionalServiceResponse;
import vn.ipoms.dto.response.catalog.LensProductResponse;
import vn.ipoms.dto.response.catalog.ServiceRuleResponse;
import vn.ipoms.dto.response.catalog.TechnicalLimitResponse;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.mapper.catalog.CatalogMapper;
import vn.ipoms.repository.catalog.AdditionalServiceRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.repository.catalog.ServiceRuleRepository;
import vn.ipoms.repository.catalog.TechnicalLimitRepository;
import vn.ipoms.service.catalog.CatalogService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CatalogServiceImpl implements CatalogService {

    private final LensProductRepository lensProductRepository;
    private final TechnicalLimitRepository technicalLimitRepository;
    private final AdditionalServiceRepository additionalServiceRepository;
    private final ServiceRuleRepository serviceRuleRepository;
    private final CatalogMapper catalogMapper;

    @Override
    public List<LensProductResponse> getLensProducts() {
        return lensProductRepository.findByStatusOrderByNameDaisyAsc(LensProductStatus.ACTIVE).stream()
                .map(catalogMapper::toLensProductResponse)
                .toList();
    }

    @Override
    public List<TechnicalLimitResponse> getTechnicalLimits() {
        return technicalLimitRepository.findByActiveTrue().stream()
                .map(catalogMapper::toTechnicalLimitResponse)
                .toList();
    }

    /** Two queries in total: every rule of the ACTIVE services, then the services with their group. */
    @Override
    public List<AdditionalServiceResponse> getAdditionalServices() {
        Map<Long, List<ServiceRuleResponse>> rulesByService =
                serviceRuleRepository.findByAdditionalServiceStatus(ActiveStatus.ACTIVE).stream()
                        .collect(Collectors.groupingBy(
                                rule -> rule.getAdditionalService().getId(),
                                Collectors.mapping(catalogMapper::toServiceRuleResponse, Collectors.toList())));

        return additionalServiceRepository.findByStatusOrderByServiceGroupNameAscNameAsc(ActiveStatus.ACTIVE)
                .stream()
                .map(service -> catalogMapper.toAdditionalServiceResponse(
                        service, rulesByService.getOrDefault(service.getId(), List.of())))
                .toList();
    }
}
