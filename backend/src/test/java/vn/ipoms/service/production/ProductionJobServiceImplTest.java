package vn.ipoms.service.production;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.catalog.Coating;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.RxOrderStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.BlankRepository;
import vn.ipoms.repository.order.OrderEyeRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.RxOrderStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.impl.ProductionJobServiceImpl;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductionJobServiceImplTest {

    @Mock private ProductionJobRepository productionJobRepository;
    @Mock private JobLensRepository jobLensRepository;
    @Mock private StageExecutionRepository stageExecutionRepository;
    @Mock private ProductionStageRepository productionStageRepository;
    @Mock private RxOrderStageRepository rxOrderStageRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private OrderEyeRepository orderEyeRepository;
    @Mock private UserRepository userRepository;
    @Mock private BlankRepository blankRepository;
    @Mock private OrderStateMachineService orderStateMachineService;

    @InjectMocks
    private ProductionJobServiceImpl service;

    private ProductionStage stage(long id, int no) {
        return ProductionStage.builder().id(id).stageNo(no).name("Stage " + no).build();
    }

    private OrderItem itemWithOrder(long orderId, long itemId, boolean hasArCoat) {
        RxOrder order = RxOrder.builder().id(orderId).build();
        Coating coating = Coating.builder().id(1L).hasArCoat(hasArCoat).build();
        LensProduct lp = LensProduct.builder().id(10L).coating(coating).build();
        return OrderItem.builder().id(itemId).rxOrder(order).lensProduct(lp).build();
    }

    @Test
    @DisplayName("UTC001 approveAndCreateJob: custom stageIds creates ORIGINAL job, 2 lenses, sorted executions")
    void approveAndCreateJob_WithStageIds() {
        OrderItem item = itemWithOrder(100L, 10L, true);
        User labLead = User.builder().id(40L).build();
        Blank blank = Blank.builder().id(1L).blankCode("BLK-1").build();
        ProductionStage s1 = stage(1L, 1);
        ProductionStage s2 = stage(2L, 2);
        ProductionStage s3 = stage(3L, 3);
        ProductionStage s5 = stage(5L, 5);
        OrderEye eyeR = OrderEye.builder().id(1L).side(EyeSide.R).build();
        OrderEye eyeL = OrderEye.builder().id(2L).side(EyeSide.L).build();

        when(orderItemRepository.findById(10L)).thenReturn(Optional.of(item));
        when(userRepository.findById(40L)).thenReturn(Optional.of(labLead));
        when(blankRepository.findCompatibleBlanks(10L)).thenReturn(List.of(blank));
        when(productionJobRepository.save(any())).thenAnswer(inv -> {
            ProductionJob j = inv.getArgument(0);
            j.setId(500L);
            return j;
        });
        when(orderEyeRepository.findByOrderItemId(10L)).thenReturn(List.of(eyeR, eyeL));
        when(productionStageRepository.findById(5L)).thenReturn(Optional.of(s5));
        when(productionStageRepository.findById(1L)).thenReturn(Optional.of(s1));
        when(productionStageRepository.findById(3L)).thenReturn(Optional.of(s3));
        when(productionStageRepository.findById(2L)).thenReturn(Optional.of(s2));
        when(rxOrderStageRepository.existsByIdRxOrderId(100L)).thenReturn(false);

        ProductionJob job = service.approveAndCreateJob(10L, "J-2611-001", null, List.of(5L, 1L, 3L, 2L), 40L);

        assertThat(job.getAttemptType()).isEqualTo(AttemptType.ORIGINAL);
        assertThat(job.getAttemptNo()).isEqualTo(1);
        assertThat(job.isJobActive()).isTrue();
        verify(jobLensRepository, times(2)).save(any(JobLens.class));
        verify(rxOrderStageRepository, times(4)).save(any(RxOrderStage.class));
        ArgumentCaptor<StageExecution> execCaptor = ArgumentCaptor.forClass(StageExecution.class);
        verify(stageExecutionRepository, times(4)).save(execCaptor.capture());
        assertThat(execCaptor.getAllValues()).extracting(e -> e.getStage().getStageNo())
                .containsExactly(1, 2, 3, 5);
        verify(orderStateMachineService).transition(100L, OrderStatusCode.READY_FOR_PRODUCTION, "Job assigned: J-2611-001", 40L);
    }

    @Test
    @DisplayName("UTC002 approveAndCreateJob: null stageIds with AR coating creates default stages 1..5")
    void approveAndCreateJob_DefaultArStages() {
        OrderItem item = itemWithOrder(100L, 10L, true);
        when(orderItemRepository.findById(10L)).thenReturn(Optional.of(item));
        when(userRepository.findById(40L)).thenReturn(Optional.of(User.builder().id(40L).build()));
        when(blankRepository.findCompatibleBlanks(10L)).thenReturn(List.of(Blank.builder().id(1L).build()));
        when(productionJobRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(orderEyeRepository.findByOrderItemId(10L)).thenReturn(List.of());
        when(rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(100L)).thenReturn(List.of());
        for (int i = 1; i <= 5; i++) {
            when(productionStageRepository.findByStageNo(i)).thenReturn(Optional.of(stage(i, i)));
        }

        service.approveAndCreateJob(10L, "J-2611-001", null, null, null, 40L);

        verify(rxOrderStageRepository, times(5)).save(any(RxOrderStage.class));
        verify(stageExecutionRepository, times(5)).save(any(StageExecution.class));
    }

    @Test
    @DisplayName("UTC003 approveAndCreateJob: null stageIds without AR coating (or null coating) creates stages 1,2,3,5")
    void approveAndCreateJob_DefaultNoArStages() {
        OrderItem item = itemWithOrder(100L, 10L, false);
        item.getLensProduct().setCoating(null);
        when(orderItemRepository.findById(10L)).thenReturn(Optional.of(item));
        when(userRepository.findById(40L)).thenReturn(Optional.of(User.builder().id(40L).build()));
        when(blankRepository.findCompatibleBlanks(10L)).thenReturn(List.of(Blank.builder().id(1L).build()));
        when(productionJobRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(orderEyeRepository.findByOrderItemId(10L)).thenReturn(List.of());
        when(rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(100L)).thenReturn(List.of());
        for (int i : List.of(1, 2, 3, 5)) {
            when(productionStageRepository.findByStageNo(i)).thenReturn(Optional.of(stage(i, i)));
        }

        service.approveAndCreateJob(10L, "J-2611-001", null, null, List.of(), 40L);

        verify(stageExecutionRepository, times(4)).save(any(StageExecution.class));
    }

    @Test
    @DisplayName("UTC004 approveAndCreateJob: reuses existing rxOrderStages when stageIds is null")
    void approveAndCreateJob_ReusesExistingOrderStages() {
        OrderItem item = itemWithOrder(100L, 10L, false);
        RxOrder order = item.getRxOrder();
        when(orderItemRepository.findById(10L)).thenReturn(Optional.of(item));
        when(userRepository.findById(40L)).thenReturn(Optional.of(User.builder().id(40L).build()));
        when(blankRepository.findCompatibleBlanks(10L)).thenReturn(List.of(Blank.builder().id(1L).build()));
        when(productionJobRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(orderEyeRepository.findByOrderItemId(10L)).thenReturn(List.of());
        when(rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(100L)).thenReturn(List.of(
                RxOrderStage.builder().rxOrder(order).stage(stage(1L, 1)).build(),
                RxOrderStage.builder().rxOrder(order).stage(stage(2L, 2)).build(),
                RxOrderStage.builder().rxOrder(order).stage(stage(5L, 5)).build()));

        service.approveAndCreateJob(10L, "J-2611-001", null, null, null, 40L);

        verify(rxOrderStageRepository, never()).save(any());
        verify(stageExecutionRepository, times(3)).save(any(StageExecution.class));
    }

    @Test
    @DisplayName("UTC005 approveAndCreateJob: non-existent blankId throws BAD_REQUEST")
    void approveAndCreateJob_InvalidBlankId_ThrowsBadRequest() {
        OrderItem item = itemWithOrder(100L, 10L, false);
        when(orderItemRepository.findById(10L)).thenReturn(Optional.of(item));
        when(userRepository.findById(40L)).thenReturn(Optional.of(User.builder().id(40L).build()));
        when(blankRepository.findById(77L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.approveAndCreateJob(10L, "J", 77L, null, null, 40L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("UTC006 approveAndCreateJob: no compatible blank throws NO_SUGGESTED_BLANK")
    void approveAndCreateJob_NoCompatibleBlank_ThrowsNoSuggestedBlank() {
        OrderItem item = itemWithOrder(100L, 10L, false);
        when(orderItemRepository.findById(10L)).thenReturn(Optional.of(item));
        when(userRepository.findById(40L)).thenReturn(Optional.of(User.builder().id(40L).build()));
        when(blankRepository.findCompatibleBlanks(10L)).thenReturn(List.of());

        assertThatThrownBy(() -> service.approveAndCreateJob(10L, "J", null, null, null, 40L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.NO_SUGGESTED_BLANK);
    }

    @Test
    @DisplayName("UTC007 approveAndCreateJob: unknown stageId throws RESOURCE_NOT_FOUND")
    void approveAndCreateJob_UnknownStage_ThrowsNotFound() {
        OrderItem item = itemWithOrder(100L, 10L, false);
        when(orderItemRepository.findById(10L)).thenReturn(Optional.of(item));
        when(userRepository.findById(40L)).thenReturn(Optional.of(User.builder().id(40L).build()));
        when(blankRepository.findCompatibleBlanks(10L)).thenReturn(List.of(Blank.builder().id(1L).build()));
        when(productionJobRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(orderEyeRepository.findByOrderItemId(10L)).thenReturn(List.of());
        when(productionStageRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.approveAndCreateJob(10L, "J", null, null, List.of(99L), 40L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC014 approveAndCreateJob: missing orderItem or labLeader throws ResourceNotFoundException")
    void approveAndCreateJob_MissingItemOrLeader() {
        when(orderItemRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.approveAndCreateJob(999L, "J", null, null, 40L))
                .isInstanceOf(ResourceNotFoundException.class);

        OrderItem item = itemWithOrder(100L, 10L, false);
        when(orderItemRepository.findById(10L)).thenReturn(Optional.of(item));
        when(userRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.approveAndCreateJob(10L, "J", null, null, 999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("UTC008 createRemakeJob: 3-arg overload creates attempt 2, stops parent, restarts stages")
    void createRemakeJob_3Arg_StopsParentAndIncrementsAttempt() {
        OrderItem item = itemWithOrder(100L, 10L, false);
        ProductionJob parent = ProductionJob.builder()
                .id(100L).orderItem(item).attemptNo(1).jobActive(true).status(ProductionJobStatus.ACTIVE).build();
        ProductionJob oldStopped = ProductionJob.builder()
                .id(99L).orderItem(item).attemptNo(1).jobActive(false).status(ProductionJobStatus.STOPPED).build();
        ProductionStage s1 = stage(1L, 1);
        ProductionStage s2 = stage(2L, 2);

        when(productionJobRepository.findById(100L)).thenReturn(Optional.of(parent));
        when(productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(10L)).thenReturn(List.of(oldStopped, parent));
        when(userRepository.findById(40L)).thenReturn(Optional.of(User.builder().id(40L).build()));
        when(productionJobRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(jobLensRepository.findByProductionJobId(100L)).thenReturn(List.of());
        when(blankRepository.findCompatibleBlanks(10L)).thenReturn(List.of());
        when(orderEyeRepository.findByOrderItemId(10L)).thenReturn(List.of());
        when(rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(100L)).thenReturn(List.of());
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(100L)).thenReturn(List.of(
                StageExecution.builder().stage(s1).seq(1).status(StageExecutionStatus.FINISHED).build(),
                StageExecution.builder().stage(s2).seq(2).status(StageExecutionStatus.FINISHED).build(),
                StageExecution.builder().stage(null).seq(3).status(StageExecutionStatus.FINISHED).build()));

        ProductionJob remake = service.createRemakeJob(100L, "J-2611-050", 40L);

        assertThat(remake.getAttemptNo()).isEqualTo(2);
        assertThat(remake.getAttemptType()).isEqualTo(AttemptType.REMAKE);
        assertThat(parent.isJobActive()).isFalse();
        assertThat(parent.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);
        verify(stageExecutionRepository, times(2)).save(any(StageExecution.class));
    }

    @Test
    @DisplayName("UTC010 createRemakeJob: 5-arg overload with blankId and stageIds uses attempt max+1 and chosen blank")
    void createRemakeJob_5Arg_WithBlankAndStages() {
        OrderItem item = itemWithOrder(100L, 10L, false);
        ProductionJob attempt1 = ProductionJob.builder().id(100L).orderItem(item).attemptNo(1).jobActive(true).build();
        ProductionJob attempt2 = ProductionJob.builder().id(101L).orderItem(item).attemptNo(2).jobActive(false).build();
        Blank chosenBlank = Blank.builder().id(5L).build();
        OrderEye eyeR = OrderEye.builder().id(1L).side(EyeSide.R).build();

        when(productionJobRepository.findById(100L)).thenReturn(Optional.of(attempt1));
        when(productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(10L)).thenReturn(List.of(attempt1, attempt2));
        when(userRepository.findById(40L)).thenReturn(Optional.of(User.builder().id(40L).build()));
        when(productionJobRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(blankRepository.findById(5L)).thenReturn(Optional.of(chosenBlank));
        when(orderEyeRepository.findByOrderItemId(10L)).thenReturn(List.of(eyeR));
        when(productionStageRepository.findById(1L)).thenReturn(Optional.of(stage(1L, 1)));
        when(productionStageRepository.findById(2L)).thenReturn(Optional.of(stage(2L, 2)));
        when(productionStageRepository.findById(3L)).thenReturn(Optional.of(stage(3L, 3)));

        ProductionJob remake = service.createRemakeJob(100L, "J-2611-051", 5L, List.of(1L, 2L, 3L), 40L);

        assertThat(remake.getAttemptNo()).isEqualTo(3);
        ArgumentCaptor<JobLens> lensCaptor = ArgumentCaptor.forClass(JobLens.class);
        verify(jobLensRepository).save(lensCaptor.capture());
        assertThat(lensCaptor.getValue().getBlank()).isSameAs(chosenBlank);
        verify(stageExecutionRepository, times(3)).save(any(StageExecution.class));
    }

    @Test
    @DisplayName("UTC011 createRemakeJob: falls back to first parent blank, compatible blank, or all order eyes when target eye missing")
    void createRemakeJob_BlankAndEyeFallbacks() {
        OrderItem item = itemWithOrder(100L, 10L, false);
        ProductionJob parent = ProductionJob.builder().id(100L).orderItem(item).attemptNo(1).jobActive(true).build();
        Blank parentBlank = Blank.builder().id(5L).build();
        OrderEye eyeL = OrderEye.builder().id(2L).side(EyeSide.L).build();
        JobLens parentLensL = JobLens.builder().id(1L).orderEye(eyeL).blank(parentBlank).build();

        when(productionJobRepository.findById(100L)).thenReturn(Optional.of(parent));
        when(productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(10L)).thenReturn(List.of(parent));
        when(userRepository.findById(40L)).thenReturn(Optional.of(User.builder().id(40L).build()));
        when(productionJobRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(blankRepository.findById(99L)).thenReturn(Optional.empty());
        when(jobLensRepository.findByProductionJobId(100L)).thenReturn(List.of(parentLensL));
        when(orderEyeRepository.findByOrderItemId(10L)).thenReturn(List.of(eyeL));
        when(rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(100L)).thenReturn(List.of());
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(100L)).thenReturn(List.of());

        service.createRemakeJob(100L, "J-2611-052", 99L, List.of(), "R", false, 40L);

        ArgumentCaptor<JobLens> lensCaptor = ArgumentCaptor.forClass(JobLens.class);
        verify(jobLensRepository).save(lensCaptor.capture());
        assertThat(lensCaptor.getValue().getBlank()).isSameAs(parentBlank);

        // Fallback to blankRepository.findCompatibleBlanks when parent has no blank
        parentLensL.setBlank(null);
        Blank compatBlank = Blank.builder().id(8L).build();
        when(blankRepository.findCompatibleBlanks(10L)).thenReturn(List.of(compatBlank));
        service.createRemakeJob(100L, "J-2611-053", null, null, "R", true, 40L);
        verify(jobLensRepository, times(2)).save(lensCaptor.capture());
        assertThat(lensCaptor.getValue().getBlank()).isSameAs(compatBlank);
    }

    @Test
    @DisplayName("UTC013 createRemakeJob: missing parent JOB or labLeader throws ResourceNotFoundException")
    void createRemakeJob_MissingParentOrLeader() {
        when(productionJobRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.createRemakeJob(999L, "J", 40L))
                .isInstanceOf(ResourceNotFoundException.class);

        OrderItem item = itemWithOrder(100L, 10L, false);
        ProductionJob parent = ProductionJob.builder().id(100L).orderItem(item).attemptNo(1).jobActive(true).build();
        when(productionJobRepository.findById(100L)).thenReturn(Optional.of(parent));
        when(productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(10L)).thenReturn(List.of(parent));
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createRemakeJob(100L, "J", 999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("UTC015 getJobDetail: returns job when found and throws ResourceNotFoundException when missing")
    void getJobDetail_FoundAndNotFound() {
        ProductionJob job = ProductionJob.builder().id(100L).jobNo("J-100").build();
        when(productionJobRepository.findById(100L)).thenReturn(Optional.of(job));
        assertThat(service.getJobDetail(100L)).isSameAs(job);

        when(productionJobRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getJobDetail(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("UTC016 getJobLenses: returns lenses of the JOB")
    void getJobLenses_ReturnsList() {
        JobLens lens = JobLens.builder().id(1L).build();
        when(jobLensRepository.findByProductionJobId(100L)).thenReturn(List.of(lens));
        assertThat(service.getJobLenses(100L)).containsExactly(lens);
    }

    @Test
    @DisplayName("UTC017 getJobStageExecutions: returns ordered stage executions")
    void getJobStageExecutions_ReturnsList() {
        StageExecution exec = StageExecution.builder().id(1L).seq(1).build();
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(100L)).thenReturn(List.of(exec));
        assertThat(service.getJobStageExecutions(100L)).containsExactly(exec);
    }

    @Test
    @DisplayName("UTC018 getAllStages: returns all stages ordered by stageNo")
    void getAllStages_ReturnsList() {
        ProductionStage s1 = stage(1L, 1);
        when(productionStageRepository.findAllByOrderByStageNoAsc()).thenReturn(List.of(s1));
        assertThat(service.getAllStages()).containsExactly(s1);
    }

    @Test
    @DisplayName("UTC019 searchJobs: delegates specification and pageable to repository")
    void searchJobs_ReturnsPage() {
        @SuppressWarnings("unchecked")
        Specification<ProductionJob> spec = mock(Specification.class);
        Pageable pageable = PageRequest.of(0, 10);
        ProductionJob job = ProductionJob.builder().id(100L).build();
        Page<ProductionJob> page = new PageImpl<>(List.of(job), pageable, 1);
        when(productionJobRepository.findAll(spec, pageable)).thenReturn(page);

        Page<ProductionJob> result = service.searchJobs(spec, pageable);
        assertThat(result.getContent()).containsExactly(job);
    }
}
