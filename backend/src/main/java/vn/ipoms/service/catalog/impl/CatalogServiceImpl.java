package vn.ipoms.service.catalog.impl;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.catalog.Lens;
import vn.ipoms.entity.catalog.TechnicalLimit;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.catalog.AdditionalServiceRepository;
import vn.ipoms.repository.catalog.LensRepository;
import vn.ipoms.repository.catalog.TechnicalLimitRepository;
import vn.ipoms.service.catalog.CatalogService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CatalogServiceImpl implements CatalogService {

    private static final String ACTIVE = "ACTIVE";

    private final LensRepository lensRepository;
    private final AdditionalServiceRepository additionalServiceRepository;
    private final TechnicalLimitRepository technicalLimitRepository;

    @Override
    public Lens getLens(Long lensId) {
        return lensRepository.findById(lensId)
                .orElseThrow(() -> new ResourceNotFoundException("Lens", lensId));
    }

    @Override
    public List<AdditionalService> getActiveServices(Collection<Long> serviceIds) {
        Set<Long> uniqueIds = new HashSet<>(serviceIds);
        List<AdditionalService> services = additionalServiceRepository.findAllById(uniqueIds).stream()
                .filter(service -> ACTIVE.equals(service.getStatus()))
                .toList();
        if (services.size() != uniqueIds.size()) {
            throw new ResourceNotFoundException("Some additional services do not exist or are not active");
        }
        return services;
    }

    @Override
    public AdditionalService getActiveServiceByCode(String serviceCode) {
        return additionalServiceRepository.findByServiceCode(serviceCode)
                .filter(service -> ACTIVE.equals(service.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException("AdditionalService", serviceCode));
    }

    @Override
    public Optional<TechnicalLimit> findTechnicalLimit(Lens lens) {
        return technicalLimitRepository.findByRefractiveIndexIdAndLensTypeId(
                lens.getRefractiveIndex().getId(), lens.getLensType().getId());
    }
}
