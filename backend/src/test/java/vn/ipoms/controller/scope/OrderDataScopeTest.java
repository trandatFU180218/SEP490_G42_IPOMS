package vn.ipoms.controller.scope;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.security.UserPrincipal;

/**
 * GBR-CM-23 on the order API: a Branch sees its own branch, a Head Office every branch of its dealer, a Sales the
 * dealers currently assigned. Out of scope: detail and photo answer 404 (MSG-CM-24); a list filter outside the scope
 * answers 403 (MSG-CM-23).
 */
class OrderDataScopeTest extends DataScopeFixture {

    // ----- GET /rx-orders/{id} -----

    @Test
    @DisplayName("Branch: mở được đơn của chi nhánh mình, đơn chi nhánh khác cùng đại lý và đơn đại lý khác: 404")
    void branchOpensItsOwnBranchOnly() throws Exception {
        expectDetail(branchA1Account(), orderA1, 200);
        expectDetail(branchA1Account(), orderA2, 404);
        expectDetail(branchA1Account(), orderB1, 404);
    }

    @Test
    @DisplayName("Head Office: mở được đơn mọi chi nhánh của mình, đơn đại lý khác: 404")
    void headOfficeOpensEveryBranchOfItsDealer() throws Exception {
        expectDetail(headOfficeOfA(), orderA1, 200);
        expectDetail(headOfficeOfA(), orderA2, 200);
        expectDetail(headOfficeOfA(), orderB1, 404);
    }

    @Test
    @DisplayName("Sales: mở được đơn đại lý đang được giao, đơn đại lý khác: 404")
    void salesOpensAssignedDealersOnly() throws Exception {
        expectDetail(salesOfA(), orderA1, 200);
        expectDetail(salesOfA(), orderB1, 404);
    }

    @Test
    @DisplayName("Sales đã hết phân công (end_at): không mở được đơn đại lý cũ nữa, 404")
    void salesWhoseAssignmentEndedLosesTheDealer() throws Exception {
        expectDetail(salesWhoLeftA(), orderA1, 404);
        expectDetail(salesWhoLeftA(), orderB1, 200);
    }

    // ----- GET /rx-orders -----

    @Test
    @DisplayName("Danh sách: Branch 1 đơn, Head Office 2 đơn, Sales đại lý được giao 2 đơn")
    void listFollowsTheScope() throws Exception {
        expectListCodes(branchA1Account(), "70001-RX-0001");
        expectListCodes(headOfficeOfA(), "70001-RX-0001", "70001-RX-0002");
        expectListCodes(salesOfA(), "70001-RX-0001", "70001-RX-0002");
        expectListCodes(salesWhoLeftA(), "70002-RX-0001");
    }

    @Test
    @DisplayName("Danh sách: lọc branchId / dealerId ngoài phạm vi trả 403")
    void filterOutsideTheScopeIsRefused() throws Exception {
        mvc.perform(get("/api/v1/rx-orders").param("branchId", branchA2.getId().toString())
                        .with(user(branchA1Account())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/rx-orders").param("dealerId", dealerB.getId().toString())
                        .with(user(headOfficeOfA())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/rx-orders").param("branchId", branchB1.getId().toString())
                        .with(user(headOfficeOfA())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/rx-orders").param("dealerId", dealerB.getId().toString())
                        .with(user(salesOfA())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/rx-orders").param("dealerId", dealerA.getId().toString())
                        .with(user(salesWhoLeftA())))
                .andExpect(status().isForbidden());
    }

    // ----- GET /rx-orders/export -----

    @Test
    @DisplayName("Xuất Excel của Sales chỉ có đơn đại lý đang được giao")
    void salesExportHasAssignedDealersOnly() throws Exception {
        assertThat(exportedCodes(salesOfA())).containsExactlyInAnyOrder("70001-RX-0001", "70001-RX-0002");
        assertThat(exportedCodes(salesWhoLeftA())).containsExactly("70002-RX-0001");
    }

    // ----- GET /rx-orders/{id}/photos/{photoId} -----

    @Test
    @DisplayName("Ảnh đơn: trong phạm vi 200, ngoài phạm vi 404")
    void photoFollowsTheOrderScope() throws Exception {
        expectPhoto(branchA1Account(), orderA1, photoA1.getId(), 200);
        expectPhoto(headOfficeOfA(), orderA1, photoA1.getId(), 200);
        expectPhoto(salesOfA(), orderA1, photoA1.getId(), 200);
        expectPhoto(branchA1Account(), orderB1, photoB1.getId(), 404);
        expectPhoto(headOfficeOfA(), orderB1, photoB1.getId(), 404);
        expectPhoto(salesOfA(), orderB1, photoB1.getId(), 404);
        expectPhoto(salesWhoLeftA(), orderA1, photoA1.getId(), 404);
    }

    @Test
    @DisplayName("Ảnh đơn: ảnh của đơn khác ghép vào đơn mình: 404")
    void photoOfAnotherOrderIsNotFound() throws Exception {
        expectPhoto(headOfficeOfA(), orderA1, photoB1.getId(), 404);
    }

    // ----- helpers -----

    private void expectDetail(UserPrincipal principal, RxOrder order, int expected) throws Exception {
        mvc.perform(get("/api/v1/rx-orders/" + order.getId()).with(user(principal)))
                .andExpect(status().is(expected));
    }

    private void expectPhoto(UserPrincipal principal, RxOrder order, Long photoId, int expected) throws Exception {
        mvc.perform(get("/api/v1/rx-orders/" + order.getId() + "/photos/" + photoId).with(user(principal)))
                .andExpect(status().is(expected));
    }

    private void expectListCodes(UserPrincipal principal, String... codes) throws Exception {
        var result = mvc.perform(get("/api/v1/rx-orders").with(user(principal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(codes.length))
                .andReturn();
        List<String> listed = com.jayway.jsonpath.JsonPath.read(
                result.getResponse().getContentAsString(), "$.data.content[*].orderCode");
        assertThat(listed).containsExactlyInAnyOrder(codes);
    }

    /** Order codes found in the exported workbook (every cell that looks like one of the fixture codes). */
    private List<String> exportedCodes(UserPrincipal principal) throws Exception {
        byte[] file = mvc.perform(get("/api/v1/rx-orders/export").with(user(principal)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        List<String> codes = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(file))) {
            for (Sheet sheet : workbook) {
                for (Row row : sheet) {
                    for (Cell cell : row) {
                        boolean orderCode = cell.getCellType() == CellType.STRING
                                && cell.getStringCellValue().matches("7000\\d-RX-\\d+");
                        if (orderCode) {
                            codes.add(cell.getStringCellValue());
                        }
                    }
                }
            }
        }
        return codes;
    }
}
