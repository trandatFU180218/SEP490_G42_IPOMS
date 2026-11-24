package vn.ipoms.service.catalog.impl;

import java.util.List;
import java.util.function.Function;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.response.catalog.CatalogAttributesResponse;
import vn.ipoms.dto.response.catalog.CatalogAttributesResponse.CoatingRef;
import vn.ipoms.dto.response.catalog.CatalogAttributesResponse.LensTypeRef;
import vn.ipoms.dto.response.catalog.CatalogAttributesResponse.NamedRef;
import vn.ipoms.dto.response.catalog.CatalogAttributesResponse.RefractiveIndexRef;
import vn.ipoms.repository.catalog.BrandRepository;
import vn.ipoms.repository.catalog.CoatingRepository;
import vn.ipoms.repository.catalog.ColorFeatureRepository;
import vn.ipoms.repository.catalog.LensColorRepository;
import vn.ipoms.repository.catalog.LensDesignRepository;
import vn.ipoms.repository.catalog.LensMaterialRepository;
import vn.ipoms.repository.catalog.LensTypeRepository;
import vn.ipoms.repository.catalog.RefractiveIndexRepository;
import vn.ipoms.repository.catalog.ServiceGroupRepository;
import vn.ipoms.repository.catalog.VisionZoneRepository;
import vn.ipoms.service.catalog.CatalogAttributeService;

/** The lookup tables have no active / deleted flag: every declared value is returned. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CatalogAttributeServiceImpl implements CatalogAttributeService {

    private static final Sort BY_NAME = Sort.by("name");

    private final BrandRepository brandRepository;
    private final LensTypeRepository lensTypeRepository;
    private final LensDesignRepository lensDesignRepository;
    private final VisionZoneRepository visionZoneRepository;
    private final LensMaterialRepository lensMaterialRepository;
    private final LensColorRepository lensColorRepository;
    private final ColorFeatureRepository colorFeatureRepository;
    private final RefractiveIndexRepository refractiveIndexRepository;
    private final CoatingRepository coatingRepository;
    private final ServiceGroupRepository serviceGroupRepository;

    @Override
    public CatalogAttributesResponse getAttributes() {
        return new CatalogAttributesResponse(
                named(brandRepository, row -> new NamedRef(row.getId(), row.getName())),
                named(lensTypeRepository, row -> new LensTypeRef(row.getId(), row.getCode(), row.getName())),
                named(lensDesignRepository, row -> new NamedRef(row.getId(), row.getName())),
                named(visionZoneRepository, row -> new NamedRef(row.getId(), row.getName())),
                named(lensMaterialRepository, row -> new NamedRef(row.getId(), row.getName())),
                named(lensColorRepository, row -> new NamedRef(row.getId(), row.getName())),
                named(colorFeatureRepository, row -> new NamedRef(row.getId(), row.getName())),
                refractiveIndexRepository.findAll(Sort.by("indexValue")).stream()
                        .map(row -> new RefractiveIndexRef(row.getId(), row.getName(), row.getIndexValue()))
                        .toList(),
                named(coatingRepository, row -> new CoatingRef(row.getId(), row.getName(), row.isHasArCoat())),
                named(serviceGroupRepository, row -> new NamedRef(row.getId(), row.getName())));
    }

    private static <E, R> List<R> named(JpaRepository<E, Long> repository, Function<E, R> mapper) {
        return repository.findAll(BY_NAME).stream().map(mapper).toList();
    }
}
