package vn.ipoms.service.catalog.impl;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.response.catalog.AdditionalServiceResponse;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.mapper.catalog.AdditionalServiceMapper;
import vn.ipoms.repository.catalog.AdditionalServiceRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.service.catalog.AdditionalServiceService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdditionalServiceServiceImpl implements AdditionalServiceService {

    private final AdditionalServiceRepository additionalServiceRepository;
    private final LensProductRepository lensProductRepository;
    private final AdditionalServiceMapper additionalServiceMapper;

    @Override
    public List<AdditionalServiceResponse> getAdditionalServices(Long lensProductId) {
        List<AdditionalService> services;
        if (lensProductId == null) {
            services = additionalServiceRepository.findByStatusOrderByServiceGroupNameAscNameAsc(ActiveStatus.ACTIVE);
        } else {
            // The lens attributes are read from the database, never taken from the client.
            LensProduct lens = lensProductRepository.findByIdAndStatus(lensProductId, LensProductStatus.ACTIVE)
                    .orElseThrow(ResourceNotFoundException::new);
            services = additionalServiceRepository.findSelectableForLens(ActiveStatus.ACTIVE,
                    lens.getLensType().getId(), lens.getRefractiveIndex().getIndexValue());
        }
        return services.stream()
                .map(additionalServiceMapper::toResponse)
                .toList();
    }
}
