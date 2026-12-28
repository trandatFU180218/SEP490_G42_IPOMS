package vn.ipoms.service.dealer;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.ipoms.dto.response.dealer.DealerResponse;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.mapper.dealer.DealerMapper;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.dealer.impl.DealerServiceImpl;

/** UC-DE-01 flows 1.1 and 1.3: Sales finds the dealer of an order by its code. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DealerByCodeLookupTest {

    private static final long SALES_USER_ID = 5L;
    private static final long DEALER_ID = 7L;
    private static final String CODE = "DL001";

    @Mock private DealerRepository dealerRepository;
    @Mock private SalesAssignmentRepository salesAssignmentRepository;
    @Spy private DealerMapper dealerMapper = Mappers.getMapper(DealerMapper.class);

    @InjectMocks private DealerServiceImpl service;

    private final Dealer dealer = Dealer.builder().id(DEALER_ID).dealerCode(CODE).name("Mắt Kính Sài Gòn")
            .taxCode("0100000000").status(DealerStatus.ACTIVE).defaultDiscountPct(new BigDecimal("15.00")).build();

    @BeforeEach
    void setUp() {
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_SALES"));
        var principal = UserPrincipal.builder().id(SALES_USER_ID).authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));

        Mockito.when(dealerRepository.findByDealerCodeIgnoreCase(CODE)).thenReturn(Optional.of(dealer));
        assigned(true);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("A1 [Normal]: Đại lý active được giao cho Sales: trả tên, MST và chiết khấu mặc định")
    void assignedActiveDealerIsFound() {
        DealerResponse response = service.getDealerByCode(" " + CODE + " ");

        Assertions.assertThat(response.getDealerCode()).isEqualTo(CODE);
        Assertions.assertThat(response.getName()).isEqualTo("Mắt Kính Sài Gòn");
        Assertions.assertThat(response.getTaxCode()).isEqualTo("0100000000");
        Assertions.assertThat(response.getDefaultDiscountPct()).isEqualByComparingTo("15.00");
    }

    @Test
    @DisplayName("A2 [Abnormal]: Mã không tồn tại: không tìm thấy")
    void unknownCodeIsNotFound() {
        assertNotFound("DL999");
    }

    @Test
    @DisplayName("A3 [Abnormal]: Đại lý không active: không tìm thấy")
    void inactiveDealerIsNotFound() {
        dealer.setStatus(DealerStatus.INACTIVE);

        assertNotFound(CODE);
    }

    @Test
    @DisplayName("A4 [Abnormal]: Đại lý của Sales khác: không tìm thấy")
    void dealerOfAnotherSalesIsNotFound() {
        assigned(false);

        assertNotFound(CODE);
    }

    private void assertNotFound(String code) {
        Assertions.assertThatThrownBy(() -> service.getDealerByCode(code))
                .isInstanceOfSatisfying(AppException.class, error ->
                        Assertions.assertThat(error.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private void assigned(boolean assigned) {
        Mockito.when(salesAssignmentRepository
                .existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(DEALER_ID, SALES_USER_ID)).thenReturn(assigned);
    }
}
