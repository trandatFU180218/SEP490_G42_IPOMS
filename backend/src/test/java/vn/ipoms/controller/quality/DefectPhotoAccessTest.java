package vn.ipoms.controller.quality;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import vn.ipoms.dto.response.order.OrderPhotoFile;
import vn.ipoms.service.quality.DefectReportService;

/** GET /defect-reports/{id}/photos/{photoId}: factory roles only, never anonymous. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DefectPhotoAccessTest {
    private static final String URL = "/api/v1/defect-reports/1/photos/2";

    @Autowired MockMvc mvc;
    @MockBean DefectReportService defectReportService;

    @Test
    @WithMockUser(roles = "QC")
    void qcReadsThePhoto() throws Exception {
        byte[] bytes = {1, 2, 3};
        when(defectReportService.getPhoto(1L, 2L))
                .thenReturn(new OrderPhotoFile(new ByteArrayResource(bytes), "lens.png", "image/png"));

        mvc.perform(get(URL)).andExpect(status().isOk())
                .andExpect(content().contentType("image/png")).andExpect(content().bytes(bytes));
    }

    @Test
    @WithMockUser(roles = "DEALER")
    void dealerIsRefused() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isForbidden());
    }

    @Test
    void anonymousIsRefused() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }
}
