package vn.ipoms.config;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.repository.order.OrderStatusRepository;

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

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedOrderStatuses();
    }

    private void seedOrderStatuses() {
        Set<Long> existingIds = orderStatusRepository.findAll().stream()
                .map(OrderStatus::getId)
                .collect(Collectors.toSet());
        List<OrderStatus> missing = Arrays.stream(OrderStatusCode.values())
                .filter(code -> !existingIds.contains(code.getId()))
                .map(code -> OrderStatus.builder()
                        .id(code.getId())
                        .nameStatus(code.getDisplayName())
                        .build())
                .toList();
        if (!missing.isEmpty()) {
            orderStatusRepository.saveAll(missing);
            log.info("Seeded {} order_status rows", missing.size());
        }
    }
}
