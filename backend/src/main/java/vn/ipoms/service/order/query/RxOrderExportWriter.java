package vn.ipoms.service.order.query;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.excel.ExcelExporter;
import vn.ipoms.repository.order.CannotProduceReportRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.RecallRequestRepository;

/** Excel file of the RX order list; the order total column only outside the CS view. */
@Component
@RequiredArgsConstructor
public class RxOrderExportWriter {

    private final OrderItemRepository orderItemRepository;
    private final RecallRequestRepository recallRequestRepository;
    private final CannotProduceReportRepository cannotProduceReportRepository;
    private final ExcelExporter excelExporter;

    /** One row per order, with the "Recall requested" and "Cannot produce" labels. */
    public byte[] write(List<RxOrder> orders, boolean csView) {
        List<Long> orderIds = orders.stream().map(RxOrder::getId).toList();
        Map<Long, List<OrderItem>> itemsByOrder = orderItemRepository.findByRxOrderIdIn(orderIds)
                .stream()
                .collect(Collectors.groupingBy(item -> item.getRxOrder().getId()));
        Set<Long> pendingRecallIds = Set.copyOf(
                recallRequestRepository.findOrderIdsByStatus(orderIds, RecallRequestStatus.PENDING));
        Set<Long> cannotProduceIds = Set.copyOf(
                cannotProduceReportRepository.findReportedOrderIds(orderIds));

        List<String> headers = new ArrayList<>(List.of(
                "Order code", "Dealer", "Branch", "Order date", "Due date",
                "Lens products", "Item count", "Status", "Labels"));
        if (!csView) {
            headers.add("Order total");
        }
        List<List<Object>> rows = new ArrayList<>();
        for (RxOrder order : orders) {
            List<OrderItem> items = itemsByOrder.getOrDefault(order.getId(), List.of());
            String lensNames = items.stream()
                    .map(item -> item.getLensProduct().getNameDaisy())
                    .distinct()
                    .collect(Collectors.joining(", "));
            List<String> labels = new ArrayList<>();
            if (pendingRecallIds.contains(order.getId())) {
                labels.add("Recall requested");
            }
            if ((OrderStatusCode.RECEIVED.name().equals(order.getOrderStatus().getCode())
                    || OrderStatusCode.WAITING_BLANK.name().equals(order.getOrderStatus().getCode()))
                    && cannotProduceIds.contains(order.getId())) {
                labels.add("Cannot produce");
            }
            List<Object> row = new ArrayList<>(Arrays.asList(
                    order.getOrderCode(),
                    order.getDealer().getName(),
                    order.getBranch() == null ? null : order.getBranch().getName(),
                    order.getSubmittedAt() == null ? null : order.getSubmittedAt().toLocalDate(),
                    order.getExpectedDate() != null ? order.getExpectedDate() : order.getRequestedDate(),
                    lensNames,
                    items.size(),
                    order.getOrderStatus().getName(),
                    String.join(", ", labels)));
            if (!csView) {
                row.add(order.getTotalAmount());
            }
            rows.add(row);
        }
        try {
            return excelExporter.export("Orders", headers, rows);
        } catch (RuntimeException exception) {
            throw new AppException(ErrorCode.EXPORT_FILE_CREATION_FAILED, exception);
        }
    }
}
