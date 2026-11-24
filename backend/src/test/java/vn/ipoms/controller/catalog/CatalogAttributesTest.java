package vn.ipoms.controller.catalog;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.catalog.Brand;
import vn.ipoms.entity.catalog.Coating;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.repository.catalog.BrandRepository;
import vn.ipoms.repository.catalog.CoatingRepository;
import vn.ipoms.repository.catalog.RefractiveIndexRepository;

/** UC-SA-11 step 4 / 6.1: the product form can pick every declared value, also one no product uses yet. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CatalogAttributesTest {
    @Autowired MockMvc mvc;
    @Autowired BrandRepository brands;
    @Autowired RefractiveIndexRepository indexes;
    @Autowired CoatingRepository coatings;

    @Test
    @WithMockUser
    void returnsEveryLookupGroupIncludingABrandWithoutProducts() throws Exception {
        Brand unused = brands.saveAndFlush(Brand.builder().name("T Unused Brand").build());
        indexes.saveAndFlush(RefractiveIndex.builder().name("T 1.99").indexValue(new BigDecimal("1.99")).build());
        coatings.saveAndFlush(Coating.builder().name("T Coat One").hasArCoat(false).build());

        var result = mvc.perform(get("/api/v1/catalog/attributes")).andExpect(status().isOk());
        for (String group : new String[] {"brands", "lensTypes", "designs", "visionZones", "materials", "colors",
                "colorFeatures", "refractiveIndexes", "coatings", "serviceGroups"}) {
            result.andExpect(jsonPath("$.data." + group).isArray());
        }
        result.andExpect(jsonPath("$.data.brands[?(@.id == %d)].name", unused.getId()).value(contains("T Unused Brand")))
                .andExpect(jsonPath("$.data.refractiveIndexes[?(@.name == 'T 1.99')].value").value(hasItem(1.99)))
                .andExpect(jsonPath("$.data.coatings[?(@.name == 'T Coat One')].hasArCoat").value(contains(false)));
    }
}
