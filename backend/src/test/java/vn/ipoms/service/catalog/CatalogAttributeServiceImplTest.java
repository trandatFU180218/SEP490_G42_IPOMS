package vn.ipoms.service.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import vn.ipoms.dto.response.catalog.CatalogAttributesResponse;
import vn.ipoms.dto.response.catalog.CatalogAttributesResponse.CoatingRef;
import vn.ipoms.dto.response.catalog.CatalogAttributesResponse.LensTypeRef;
import vn.ipoms.dto.response.catalog.CatalogAttributesResponse.NamedRef;
import vn.ipoms.dto.response.catalog.CatalogAttributesResponse.RefractiveIndexRef;
import vn.ipoms.entity.catalog.Brand;
import vn.ipoms.entity.catalog.Coating;
import vn.ipoms.entity.catalog.ColorFeature;
import vn.ipoms.entity.catalog.LensColor;
import vn.ipoms.entity.catalog.LensDesign;
import vn.ipoms.entity.catalog.LensMaterial;
import vn.ipoms.entity.catalog.LensType;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.catalog.ServiceGroup;
import vn.ipoms.entity.catalog.VisionZone;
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
import vn.ipoms.service.catalog.impl.CatalogAttributeServiceImpl;

/** Unit tests of CatalogAttributeServiceImpl; the UTC ids match its sheet in Report 5.1. */
@ExtendWith(MockitoExtension.class)
class CatalogAttributeServiceImplTest {

    private static final Sort BY_NAME = Sort.by("name");

    @Mock private BrandRepository brandRepository;
    @Mock private LensTypeRepository lensTypeRepository;
    @Mock private LensDesignRepository lensDesignRepository;
    @Mock private VisionZoneRepository visionZoneRepository;
    @Mock private LensMaterialRepository lensMaterialRepository;
    @Mock private LensColorRepository lensColorRepository;
    @Mock private ColorFeatureRepository colorFeatureRepository;
    @Mock private RefractiveIndexRepository refractiveIndexRepository;
    @Mock private CoatingRepository coatingRepository;
    @Mock private ServiceGroupRepository serviceGroupRepository;

    @InjectMocks private CatalogAttributeServiceImpl service;

    // ---------- getAttributes ----------

    @Test
    @DisplayName("UTC001 getAttributes: every table has one row")
    void returnsTheTenLists() {
        when(brandRepository.findAll(BY_NAME)).thenReturn(List.of(Brand.builder().id(1L).name("ZENOPTIC").build()));
        when(lensTypeRepository.findAll(BY_NAME))
                .thenReturn(List.of(LensType.builder().id(2L).code("SV").name("Single vision").build()));
        when(lensDesignRepository.findAll(BY_NAME))
                .thenReturn(List.of(LensDesign.builder().id(3L).name("Aspheric").build()));
        when(visionZoneRepository.findAll(BY_NAME))
                .thenReturn(List.of(VisionZone.builder().id(4L).name("Far").build()));
        when(lensMaterialRepository.findAll(BY_NAME))
                .thenReturn(List.of(LensMaterial.builder().id(5L).name("MR-8").build()));
        when(lensColorRepository.findAll(BY_NAME)).thenReturn(List.of(LensColor.builder().id(6L).name("Grey").build()));
        when(colorFeatureRepository.findAll(BY_NAME))
                .thenReturn(List.of(ColorFeature.builder().id(7L).name("Photochromic").build()));
        BigDecimal indexValue = new BigDecimal("1.60");
        when(refractiveIndexRepository.findAll(Sort.by("indexValue")))
                .thenReturn(List.of(RefractiveIndex.builder().id(8L).name("1.60").indexValue(indexValue).build()));
        when(coatingRepository.findAll(BY_NAME))
                .thenReturn(List.of(Coating.builder().id(9L).name("Coat One").hasArCoat(false).build()));
        when(serviceGroupRepository.findAll(BY_NAME))
                .thenReturn(List.of(ServiceGroup.builder().id(10L).name("Tint").build()));

        assertThat(service.getAttributes()).isEqualTo(new CatalogAttributesResponse(
                named(1L, "ZENOPTIC"), List.of(new LensTypeRef(2L, "SV", "Single vision")), named(3L, "Aspheric"),
                named(4L, "Far"), named(5L, "MR-8"), named(6L, "Grey"), named(7L, "Photochromic"),
                List.of(new RefractiveIndexRef(8L, "1.60", indexValue)),
                List.of(new CoatingRef(9L, "Coat One", false)), named(10L, "Tint")));
    }

    @Test
    @DisplayName("UTC002 getAttributes: every table is empty")
    void returnsEmptyLists() {
        CatalogAttributesResponse attributes = service.getAttributes();

        assertThat(attributes.brands()).isEmpty();
        assertThat(attributes.lensTypes()).isEmpty();
        assertThat(attributes.designs()).isEmpty();
        assertThat(attributes.visionZones()).isEmpty();
        assertThat(attributes.materials()).isEmpty();
        assertThat(attributes.colors()).isEmpty();
        assertThat(attributes.colorFeatures()).isEmpty();
        assertThat(attributes.refractiveIndexes()).isEmpty();
        assertThat(attributes.coatings()).isEmpty();
        assertThat(attributes.serviceGroups()).isEmpty();
    }

    // ---------- fixtures ----------

    private List<NamedRef> named(Long id, String name) {
        return List.of(new NamedRef(id, name));
    }
}
