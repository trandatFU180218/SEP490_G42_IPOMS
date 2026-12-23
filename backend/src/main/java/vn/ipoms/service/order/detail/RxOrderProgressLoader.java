package vn.ipoms.service.order.detail;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.response.delivery.DeliveryResponse;
import vn.ipoms.dto.response.order.OrderItemResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.delivery.Delivery;
import vn.ipoms.entity.delivery.DeliveryItem;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.delivery.DeliveryItemRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.service.production.StageExecutionPolicy;

/** Production progress per item and deliveries of an RX order, shown on the order detail. */
@Component
@RequiredArgsConstructor
public class RxOrderProgressLoader {

    private final ProductionJobRepository productionJobRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final DeliveryItemRepository deliveryItemRepository;
    private final EmployeeRepository employeeRepository;
    private final AttachmentRepository attachmentRepository;

    /** Sets the job and the displayed stage of each item (the active job, then the latest attempt). */
    public void populateItemProgress(Long orderId, List<OrderItemResponse> items) {
        Comparator<ProductionJob> jobPriority = Comparator
                .comparing(ProductionJob::isJobActive)
                .thenComparing(ProductionJob::getAttemptNo)
                .thenComparing(ProductionJob::getId);
        Map<Long, ProductionJob> jobsByItem = productionJobRepository.findByRxOrderId(orderId)
                .stream()
                .collect(Collectors.toMap(
                        job -> job.getOrderItem().getId(),
                        Function.identity(),
                        (first, second) -> jobPriority.compare(first, second) >= 0 ? first : second));
        List<Long> jobIds = jobsByItem.values().stream()
                .map(ProductionJob::getId)
                .toList();
        Map<Long, List<StageExecution>> executionsByJob = jobIds.isEmpty()
                ? Map.of()
                : stageExecutionRepository.findByProductionJobIdInOrderBySeqAscIdAsc(jobIds)
                        .stream()
                        .collect(Collectors.groupingBy(execution -> execution.getProductionJob().getId()));
        for (OrderItemResponse item : items) {
            ProductionJob job = jobsByItem.get(item.getId());
            if (job != null) {
                item.setJobNo(job.getJobNo());
                item.setJobStatus(job.getStatus().name());
                StageExecution stage = selectDisplayedStage(
                        job, executionsByJob.getOrDefault(job.getId(), List.of()));
                if (stage != null) {
                    item.setStageName(stage.getStage().getName());
                    item.setStageStatus(stage.getStatus());
                }
            }
        }
    }

    /** Deliveries of the order, newest first, with staff names, delivered lines and proof photos. */
    public List<DeliveryResponse> loadDeliveries(Long orderId) {
        List<DeliveryItem> lines = deliveryItemRepository.findByOrderItemRxOrderId(orderId);
        if (lines.isEmpty()) {
            return List.of();
        }
        Map<Long, List<DeliveryItem>> linesByDelivery = lines.stream()
                .collect(Collectors.groupingBy(line -> line.getId().getDeliveryId()));
        List<Delivery> deliveries = linesByDelivery.values().stream()
                .map(group -> group.getFirst().getDelivery())
                .sorted(Comparator.comparing(Delivery::getShippedAt)
                        .thenComparing(Delivery::getId).reversed())
                .toList();
        List<Long> employeeUserIds = deliveries.stream()
                .flatMap(delivery -> Stream.of(
                        delivery.getCreatedBy(),
                        Optional.ofNullable(delivery.getConfirmedBy())
                                .map(User::getId)
                                .orElse(null)))
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, String> employeeNames = employeeRepository.findByUserIdIn(employeeUserIds).stream()
                .filter(employee -> employee.getFullName() != null)
                .collect(Collectors.toMap(
                        employee -> employee.getUser().getId(),
                        Employee::getFullName));
        Map<Long, List<DeliveryResponse.ProofPhoto>> photosByDelivery =
                attachmentRepository.findByDeliveryIdInOrderByIdAsc(
                                deliveries.stream().map(Delivery::getId).toList())
                        .stream()
                        .collect(Collectors.groupingBy(
                                photo -> photo.getDelivery().getId(),
                                Collectors.mapping(
                                        photo -> new DeliveryResponse.ProofPhoto(
                                                photo.getId(), photo.getFileName()),
                                        Collectors.toList())));
        return deliveries.stream().map(delivery -> {
            DeliveryResponse response = DeliveryResponse.from(delivery);
            response.setDispatchedByName(employeeNames.get(delivery.getCreatedBy()));
            response.setRecordedByName(employeeNames.get(response.getConfirmedById()));
            response.setItems(linesByDelivery.get(delivery.getId()).stream()
                    .map(line -> new DeliveryResponse.Item(
                            line.getId().getOrderItemId(), line.getPairQty()))
                    .toList());
            response.setProofPhotos(photosByDelivery.getOrDefault(delivery.getId(), List.of()));
            return response;
        }).toList();
    }

    /** The stage in process; else the stopped stage of a stopped job; else the next one; else the last. */
    private StageExecution selectDisplayedStage(
            ProductionJob job, List<StageExecution> executions) {
        List<StageExecution> latest = StageExecutionPolicy.latestBySeq(executions);
        return latest.stream()
                .filter(execution -> execution.getStatus() == StageExecutionStatus.IN_PROCESS)
                .findFirst()
                .or(() -> job.getStatus() == ProductionJobStatus.STOPPED
                        ? latest.stream()
                                .filter(execution -> execution.getStatus() == StageExecutionStatus.STOPPED)
                                .findFirst()
                        : Optional.empty())
                .or(() -> latest.stream()
                        .filter(execution -> execution.getStatus() == StageExecutionStatus.NOT_STARTED)
                        .findFirst())
                .orElse(latest.isEmpty() ? null : latest.getLast());
    }
}
