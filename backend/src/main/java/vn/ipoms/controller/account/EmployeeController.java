package vn.ipoms.controller.account;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.account.EmployeeFilter;
import vn.ipoms.dto.request.account.SaveEmployeeRequest;
import vn.ipoms.dto.response.account.EmployeeResponse;
import vn.ipoms.service.account.EmployeeService;
import vn.ipoms.util.AppConstants;

@RestController
@RequestMapping(AppConstants.API_V1 + "/employees")
@RequiredArgsConstructor
public class EmployeeController {
    private final EmployeeService service;

    @GetMapping("/lookup")
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<java.util.List<vn.ipoms.dto.response.account.EmployeeLookupResponse>> salesForDelivery() {
        return ApiResponse.ok(service.getSalesForDelivery());
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('EMPLOYEE_MANAGE','DEALER_FINANCE_MANAGE')")
    public ApiResponse<PageResponse<EmployeeResponse>> list(@Valid EmployeeFilter filter,
            @PageableDefault(size = 50, sort = "employeeCode", direction = Sort.Direction.ASC) Pageable pageable) {
        return ApiResponse.ok(service.getEmployees(filter, pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('EMPLOYEE_MANAGE')")
    public ApiResponse<EmployeeResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(service.getEmployee(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('EMPLOYEE_MANAGE')")
    public ApiResponse<EmployeeResponse> create(@Valid @RequestBody SaveEmployeeRequest request) {
        return ApiResponse.ok(service.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('EMPLOYEE_MANAGE')")
    public ApiResponse<EmployeeResponse> update(@PathVariable Long id,
            @Valid @RequestBody SaveEmployeeRequest request) {
        return ApiResponse.ok(service.update(id, request));
    }
}
