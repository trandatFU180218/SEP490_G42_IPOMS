package vn.ipoms.controller;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verifyNoInteractions;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.ipoms.controller.delivery.DeliveryController;
import vn.ipoms.controller.order.LabOrderOperationController;
import vn.ipoms.controller.production.JobOperationController;
import vn.ipoms.controller.quality.DefectReportOperationController;
import vn.ipoms.controller.quality.LabDispositionController;
import vn.ipoms.dto.request.delivery.CreateShipmentRequest;
import vn.ipoms.dto.request.production.BatchCompleteRequest;
import vn.ipoms.dto.request.production.BatchStartRequest;
import vn.ipoms.dto.request.production.SaveProductionSetupRequest;
import vn.ipoms.dto.request.quality.DispositionRequest;
import vn.ipoms.dto.request.quality.QcJobPassRequest;
import vn.ipoms.dto.request.quality.RejectDispositionRequest;
import vn.ipoms.dto.request.quality.RemakeDispositionRequest;
import vn.ipoms.dto.request.quality.ReportDefectRequest;
import vn.ipoms.dto.request.quality.ReworkDispositionRequest;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.service.delivery.DeliveryService;
import vn.ipoms.service.order.OrderOperationService;
import vn.ipoms.service.order.OrderQueryService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.JobOperationService;
import vn.ipoms.service.production.LabOrderService;
import vn.ipoms.service.quality.DefectReportService;
import vn.ipoms.service.quality.LabDispositionService;

/**
 * Actions that record who did them refuse to run with nobody signed in, instead of recording a default account.
 * The controllers are called directly, past the security filter, as a job or a misconfigured route would.
 */
class SignedInUserRequiredTest {

    private static final JobOperationService JOBS = mock(JobOperationService.class);
    private static final DefectReportService DEFECTS = mock(DefectReportService.class);
    private static final LabOrderService LAB_ORDERS = mock(LabOrderService.class);
    private static final LabDispositionService DISPOSITIONS = mock(LabDispositionService.class);
    private static final DeliveryService DELIVERIES = mock(DeliveryService.class);

    @AfterEach
    void clearSignIn() {
        SecurityContextHolder.clearContext();
        reset(JOBS, DEFECTS, LAB_ORDERS, DISPOSITIONS, DELIVERIES);
    }

    static Stream<Arguments> actions() {
        JobOperationController jobs = new JobOperationController(JOBS, DEFECTS, new ObjectMapper());
        LabOrderOperationController labOrders = new LabOrderOperationController(mock(OrderStateMachineService.class),
                mock(OrderOperationService.class), mock(OrderQueryService.class), LAB_ORDERS);
        DefectReportOperationController defectReports = new DefectReportOperationController(DEFECTS, DISPOSITIONS);
        LabDispositionController dispositions = new LabDispositionController(DISPOSITIONS);
        DeliveryController deliveries = new DeliveryController(DELIVERIES);
        DispositionRequest reject = new DispositionRequest();
        reject.setDecision("REJECTED");
        return Stream.of(
                action("POST /jobs/{id}/start", () -> jobs.startJob(1L)),
                action("POST /jobs/{id}/complete", () -> jobs.completeJob(1L)),
                action("POST /jobs/{id}/qc-pass", () -> jobs.qcPass(1L, new QcJobPassRequest())),
                action("POST /jobs/{id}/defect-reports (JSON)", () -> jobs.reportDefectJson(1L, new ReportDefectRequest())),
                action("POST /jobs/batch-start", () -> jobs.batchStart(new BatchStartRequest())),
                action("POST /jobs/batch-complete", () -> jobs.batchComplete(new BatchCompleteRequest())),
                action("PUT /rx-orders/{id}/production-setup",
                        () -> labOrders.saveProductionSetup(1L, new SaveProductionSetupRequest())),
                action("POST /defect-reports/{id}/disposition", () -> defectReports.decideDisposition(1L, reject)),
                action("POST /qc/dispositions/rework", () -> dispositions.executeRework(new ReworkDispositionRequest())),
                action("POST /qc/dispositions/remake", () -> dispositions.executeRemake(new RemakeDispositionRequest())),
                action("POST /qc/dispositions/reject", () -> dispositions.executeReject(new RejectDispositionRequest())),
                action("POST /deliveries", () -> deliveries.createShipment(new CreateShipmentRequest())));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("actions")
    void refusesWithNobodySignedIn(String endpoint, ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.UNAUTHORIZED);

        verifyNoInteractions(JOBS, DEFECTS, LAB_ORDERS, DISPOSITIONS, DELIVERIES);
    }

    private static Arguments action(String endpoint, ThrowingCallable call) {
        return Arguments.of(endpoint, call);
    }
}
