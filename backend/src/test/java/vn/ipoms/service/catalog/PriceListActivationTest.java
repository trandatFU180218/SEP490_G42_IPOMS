package vn.ipoms.service.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.PriceList;
import vn.ipoms.entity.catalog.PriceListItem;
import vn.ipoms.entity.enums.PriceListStatus;
import vn.ipoms.repository.catalog.AdditionalServiceRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.repository.catalog.PriceListRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.service.catalog.impl.PriceListServiceImpl;

/**
 * The nightly job applies a published price list with nobody signed in: the new prices are recorded as changed
 * by the person who published the list, and the job still runs when the list has no publisher.
 */
@ExtendWith(MockitoExtension.class)
class PriceListActivationTest {

    @Mock private PriceListRepository repository;
    @Mock private LensProductRepository lensProductRepository;
    @Mock private AdditionalServiceRepository additionalServiceRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private PriceListServiceImpl service;

    @AfterEach
    void clearSignIn() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void theJobRecordsThePublisherAsTheOneWhoChangedThePrice() {
        LensProduct lens = LensProduct.builder().daisyCode("L1").build();
        dueList(User.builder().id(7L).username("admin-pricing").build(), lens);

        service.activateDuePriceLists();

        assertThat(lens.getRetailPricePair()).isEqualByComparingTo("500000");
        assertThat(lens.getUpdatedBy()).isEqualTo(7L);
    }

    @Test
    void theJobStillAppliesTheListWhenNobodyPublishedIt() {
        LensProduct lens = LensProduct.builder().daisyCode("L1").updatedBy(3L).build();
        dueList(null, lens);

        service.activateDuePriceLists();

        assertThat(lens.getRetailPricePair()).isEqualByComparingTo("500000");
        assertThat(lens.getUpdatedBy()).isNull();
    }

    private void dueList(User publisher, LensProduct lens) {
        PriceList list = PriceList.builder().id(1L).status(PriceListStatus.PUBLISHED)
                .effectiveFrom(LocalDate.now()).publishedBy(publisher).items(new ArrayList<>()).build();
        list.getItems().add(PriceListItem.builder().priceList(list).lensProduct(lens)
                .retailPricePair(new BigDecimal("500000")).retailPricePiece(new BigDecimal("260000")).build());
        when(repository.findByStatusAndEffectiveFromLessThanEqualOrderByEffectiveFromAsc(
                any(PriceListStatus.class), any(LocalDate.class))).thenReturn(List.of(list));
        when(lensProductRepository.save(any(LensProduct.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(repository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
    }
}
