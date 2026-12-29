package vn.ipoms.service.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.catalog.BlankFilter;
import vn.ipoms.dto.response.catalog.BlankSuggestionResponse;
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.catalog.Brand;
import vn.ipoms.entity.catalog.LensMaterial;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.enums.BlankType;
import vn.ipoms.repository.catalog.BlankRepository;
import vn.ipoms.service.catalog.impl.BlankLookupServiceImpl;

/** Unit tests of BlankLookupServiceImpl; the UTC ids match its sheet in Report 5.1. */
@ExtendWith(MockitoExtension.class)
class BlankLookupServiceImplTest {

    private static final PageRequest SECOND_PAGE = PageRequest.of(1, 1);

    @Mock private BlankRepository repository;

    @InjectMocks private BlankLookupServiceImpl service;

    // ---------- suggestions ----------

    @Test
    @DisplayName("UTC001 suggestions: the lens has one blank")
    void returnsTheBlanksOfTheLens() {
        when(repository.findCompatibleBlanks(5L)).thenReturn(List.of(blank("B001")));

        List<BlankSuggestionResponse> blanks = service.suggestions(5L);

        assertThat(blanks).hasSize(1);
        assertThat(blanks.get(0).getBlankCode()).isEqualTo("B001");
        assertThat(blanks.get(0).getName()).isEqualTo("B001 - ZENOPTIC");
        assertThat(blanks.get(0).getBase()).isEqualTo(4.0);
        assertThat(blanks.get(0).getDia()).isEqualTo("70");
        assertThat(blanks.get(0).getRefractiveIndex()).isEqualTo(1.6);
        assertThat(blanks.get(0).getMaterial()).isEqualTo("MR-8");
        assertThat(blanks.get(0).getAddPower()).isNull();
        assertThat(blanks.get(0).getBlankType()).isEqualTo(BlankType.SV);
    }

    @Test
    @DisplayName("UTC002 suggestions: the lens has no blank")
    void returnsNothingForAnUnmappedLens() {
        when(repository.findCompatibleBlanks(6L)).thenReturn(List.of());

        assertThat(service.suggestions(6L)).isEmpty();
    }

    // ---------- search ----------

    @Test
    @DisplayName("UTC003 search: second page")
    void keepsThePageOfTheResult() {
        BlankFilter filter = new BlankFilter();
        filter.setKeyword("B0");
        when(repository.findAll(any(Specification.class), eq(SECOND_PAGE)))
                .thenReturn(new PageImpl<>(List.of(blank("B001")), SECOND_PAGE, 3));

        PageResponse<BlankSuggestionResponse> page = service.search(filter, SECOND_PAGE);

        assertThat(page.content()).extracting(BlankSuggestionResponse::getBlankCode).containsExactly("B001");
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.totalElements()).isEqualTo(3);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(page.last()).isFalse();
    }

    @Test
    @DisplayName("UTC004 search: no blank matches")
    void returnsAnEmptyPage() {
        when(repository.findAll(any(Specification.class), eq(SECOND_PAGE))).thenReturn(Page.empty());

        PageResponse<BlankSuggestionResponse> page = service.search(new BlankFilter(), SECOND_PAGE);

        assertThat(page.content()).isEmpty();
        assertThat(page.totalElements()).isZero();
    }

    // ---------- fixtures ----------

    private Blank blank(String code) {
        return Blank.builder().id(40L).blankCode(code).brand(Brand.builder().name("ZENOPTIC").build())
                .refractiveIndex(RefractiveIndex.builder().indexValue(new BigDecimal("1.60")).build())
                .lensMaterial(LensMaterial.builder().name("MR-8").build())
                .base(new BigDecimal("4.00")).dia(70).blankType(BlankType.SV).build();
    }
}
