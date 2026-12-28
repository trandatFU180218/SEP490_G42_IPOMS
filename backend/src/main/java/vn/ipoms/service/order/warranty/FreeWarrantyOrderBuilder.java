package vn.ipoms.service.order.warranty;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.PairType;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderItemService;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.RxOrderStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.util.DateTimeUtils;

/**
 * Parts of a free warranty "-BH" order (file 00 §5, update 03/12/2026): the copied line at 0 VND,
 * the stages of the original order and the Lab setup draft prefilled from the newest job.
 */
@Component
@RequiredArgsConstructor
public class FreeWarrantyOrderBuilder {

    private final RxOrderStageRepository rxOrderStageRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final JobLensRepository jobLensRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    /** The original line with only the eyes of the request (R/L → SINGLE, BOTH → PAIR), every price 0. */
    public OrderItem copyItem(OrderItem original, WarrantyEye claimEye) {
        List<OrderEye> eyes = original.getEyes().stream()
                .filter(eye -> claimEye == WarrantyEye.BOTH
                        || (claimEye == WarrantyEye.R && eye.getSide() == EyeSide.R)
                        || (claimEye == WarrantyEye.L && eye.getSide() == EyeSide.L))
                .toList();
        if (eyes.size() != (claimEye == WarrantyEye.BOTH ? 2 : 1)) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        OrderItem item = OrderItem.builder()
                .lensProduct(original.getLensProduct())
                .pairType(claimEye == WarrantyEye.BOTH ? PairType.PAIR : PairType.SINGLE)
                .quantity(original.getQuantity())
                .unitPrice(BigDecimal.ZERO)
                .lineTotal(BigDecimal.ZERO)
                .corridorMm(original.getCorridorMm())
                .tintType(original.getTintType())
                .tintColor(original.getTintColor())
                .tintDensity(original.getTintDensity())
                .mirrorColor(original.getMirrorColor())
                .frameType(original.getFrameType())
                .frameShape(original.getFrameShape())
                .frameA(original.getFrameA())
                .frameB(original.getFrameB())
                .frameC(original.getFrameC())
                .frameD(original.getFrameD())
                .bvd(original.getBvd())
                .pantoscopicTilt(original.getPantoscopicTilt())
                .zTilt(original.getZTilt())
                .note(original.getNote())
                .build();
        for (OrderEye eye : eyes) {
            item.addEye(OrderEye.builder()
                    .side(eye.getSide())
                    .sph(eye.getSph())
                    .cyl(eye.getCyl())
                    .axis(eye.getAxis())
                    .addPower(eye.getAddPower())
                    .pdFar(eye.getPdFar())
                    .pdNear(eye.getPdNear())
                    .decentration(eye.getDecentration())
                    .fittingHeight(eye.getFittingHeight())
                    .prism(eye.getPrism())
                    .prismBaseIn(eye.getPrismBaseIn())
                    .prismBaseOut(eye.getPrismBaseOut())
                    .prismBaseUp(eye.getPrismBaseUp())
                    .prismBaseDown(eye.getPrismBaseDown())
                    .base(eye.getBase())
                    .dia(eye.getDia())
                    .overLimit(eye.isOverLimit())
                    .build());
        }
        for (OrderItemService service : original.getServices()) {
            item.addService(OrderItemService.builder()
                    .additionalService(service.getAdditionalService())
                    .quantity(service.getQuantity())
                    .unitPrice(BigDecimal.ZERO)
                    .build());
        }
        return item;
    }

    /** Stages of the original order; when it has none, the route of the newest job of the lens. */
    public List<Long> originalStageIds(Long originalOrderId, List<ProductionJob> lineage) {
        List<Long> stageIds = rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(originalOrderId)
                .stream()
                .map(stage -> stage.getStage().getId())
                .toList();
        if (!stageIds.isEmpty() || lineage.isEmpty()) {
            return stageIds;
        }
        return stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(lineage.get(0).getId()).stream()
                .map(execution -> execution.getStage().getId())
                .distinct()
                .toList();
    }

    /**
     * Setup draft as the Lab Setup screen saves it: the JOB number and blank of the newest job of the
     * same lens (the Lab Leader may keep the number or type a new one), base and diameter of the order.
     */
    public String prefilledSetupDraft(
            OrderItem item, List<Long> stageIds, List<ProductionJob> lineage, boolean keepJobNumber, Long actorUserId) {
        ProductionJob latest = lineage.stream()
                .filter(job -> job.getStatus() == ProductionJobStatus.COMPLETED)
                .findFirst()
                .orElse(lineage.isEmpty() ? null : lineage.get(0));
        Long blankId = latest == null ? null : jobLensRepository.findByProductionJobId(latest.getId()).stream()
                .filter(lens -> lens.getBlank() != null)
                .map(lens -> lens.getBlank().getId())
                .findFirst()
                .orElse(null);
        OrderEye eye = item.getEyes().get(0);

        Map<String, Object> draftItem = new LinkedHashMap<>();
        draftItem.put("itemId", item.getId());
        draftItem.put("jobNumber", latest == null || !keepJobNumber ? "" : latest.getJobNo());
        draftItem.put("blankId", blankId);
        draftItem.put("base", eye.getBase() == null ? null : eye.getBase().doubleValue());
        draftItem.put("baseChangeReason", "");
        draftItem.put("dia", eye.getDia() == null ? null : eye.getDia().doubleValue());
        draftItem.put("diaSpecial", false);
        draftItem.put("diaReason", "");

        Map<String, Object> draft = new LinkedHashMap<>();
        draft.put("stageIds", stageIds);
        draft.put("items", List.of(draftItem));
        draft.put("savedAt", DateTimeUtils.now().withNano(0).toString());
        draft.put("savedBy", userRepository.findById(actorUserId).map(User::getUsername).orElse("QC"));
        try {
            return objectMapper.writeValueAsString(draft);
        } catch (JsonProcessingException exception) {
            throw new AppException(ErrorCode.INTERNAL_ERROR);
        }
    }
}
