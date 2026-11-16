package vn.ipoms.controller.catalog;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.catalog.LensProductResponse;
import vn.ipoms.service.catalog.LensProductService;
import vn.ipoms.util.AppConstants;

/** Any signed-in user; the whole list is returned without paging so the client can cache it. */
@RestController
@RequestMapping({AppConstants.API_V1 + "/lens-products", AppConstants.API_V1 + "/catalog/lenses"})
@RequiredArgsConstructor
public class LensProductController {

    private final LensProductService lensProductService;

    @GetMapping
    public ApiResponse<List<LensProductResponse>> getLensProducts() {
        return ApiResponse.ok(lensProductService.getLensProducts());
    }
}
