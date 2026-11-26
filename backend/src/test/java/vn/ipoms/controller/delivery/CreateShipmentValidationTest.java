package vn.ipoms.controller.delivery;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import vn.ipoms.service.delivery.DeliveryService;

/** UC-CS-08: a null order line is a validation error (400), never a lookup by a null id. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CreateShipmentValidationTest {

    @Autowired MockMvc mvc;
    @MockBean DeliveryService deliveryService;

    @ParameterizedTest
    @ValueSource(strings = {
            "\"items\": [null]",
            "\"items\": [{\"orderItemId\": null, \"pairQty\": 1}]",
            "\"orderItemIds\": [null]",
            "\"orderItemIds\": [5, null]"})
    @WithMockUser(roles = "CS")
    void nullOrderItemIsRejectedBeforeTheService(String lines) throws Exception {
        mvc.perform(post("/api/v1/deliveries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{" + lines + ", \"deliveryMethod\": \"COURIER\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        verify(deliveryService, never()).createShipment(anyList(), any(), any(), any(), any());
    }
}
