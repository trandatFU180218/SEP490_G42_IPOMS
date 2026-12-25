package vn.ipoms.controller.order;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** RX order photos: no Admin (decision 25/12); the factory roles that read the order still reach the file. */
class OrderPhotoAccessTest extends RoleDataFixture {

    // ----- Order photo -----

    @Test
    @DisplayName("ADMIN không tải được ảnh đơn RX: 403")
    void adminCannotReadOrderPhotos() throws Exception {
        mvc.perform(get("/api/v1/rx-orders/" + order.getId() + "/photos/999").with(user(staff("ADMIN"))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("LL vẫn qua được kiểm quyền ảnh đơn (ảnh không có: 404, không phải 403)")
    void labLeaderStillReachesOrderPhotos() throws Exception {
        mvc.perform(get("/api/v1/rx-orders/" + order.getId() + "/photos/999").with(user(staff("LAB_LEADER"))))
                .andExpect(status().isNotFound());
    }
}
