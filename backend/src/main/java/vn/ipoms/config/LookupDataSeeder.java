package vn.ipoms.config;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.PriorityOrderCode;
import vn.ipoms.entity.enums.RequestStatusCode;
import vn.ipoms.entity.enums.RequestTypeCode;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.PriorityOrder;
import vn.ipoms.entity.order.RequestStatus;
import vn.ipoms.entity.order.RequestType;
import vn.ipoms.repository.order.OrderStatusRepository;
import vn.ipoms.repository.order.PriorityOrderRepository;
import vn.ipoms.repository.order.RequestStatusRepository;
import vn.ipoms.repository.order.RequestTypeRepository;

/**
 * Inserts the fixed lookup rows that code refers to (see entity/enums) when they are
 * missing. Runs at every startup and on every database (MySQL, PostgreSQL, H2); rows that
 * already exist are never updated, so a renamed display name is kept.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LookupDataSeeder implements ApplicationRunner {

    private final OrderStatusRepository orderStatusRepository;
    private final PriorityOrderRepository priorityOrderRepository;
    private final RequestTypeRepository requestTypeRepository;
    private final RequestStatusRepository requestStatusRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedMissing("order_status", orderStatusRepository, OrderStatus::getId,
                OrderStatusCode.values(), OrderStatusCode::getId,
                code -> OrderStatus.builder().id(code.getId()).nameStatus(code.getDisplayName()).build());
        seedMissing("priority_order", priorityOrderRepository, PriorityOrder::getId,
                PriorityOrderCode.values(), PriorityOrderCode::getId,
                code -> PriorityOrder.builder().id(code.getId()).priorityName(code.getDisplayName()).build());
        seedMissing("request_type", requestTypeRepository, RequestType::getId,
                RequestTypeCode.values(), RequestTypeCode::getId,
                code -> RequestType.builder().id(code.getId()).nameType(code.getDisplayName()).build());
        seedMissing("request_status", requestStatusRepository, RequestStatus::getId,
                RequestStatusCode.values(), RequestStatusCode::getId,
                code -> RequestStatus.builder().id(code.getId()).nameStatus(code.getDisplayName()).build());
    }

    private <T, C> void seedMissing(String table, JpaRepository<T, Long> repository, Function<T, Long> entityId,
                                    C[] codes, Function<C, Long> codeId, Function<C, T> toEntity) {
        Set<Long> existingIds = repository.findAll().stream()
                .map(entityId)
                .collect(Collectors.toSet());
        List<T> missing = Arrays.stream(codes)
                .filter(code -> !existingIds.contains(codeId.apply(code)))
                .map(toEntity)
                .toList();
        if (!missing.isEmpty()) {
            repository.saveAll(missing);
            log.info("Seeded {} {} rows", missing.size(), table);
        }
    }
}
