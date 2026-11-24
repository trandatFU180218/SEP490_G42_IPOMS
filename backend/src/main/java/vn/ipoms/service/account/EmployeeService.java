package vn.ipoms.service.account;

import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.account.EmployeeFilter;
import vn.ipoms.dto.request.account.SaveEmployeeRequest;
import vn.ipoms.dto.response.account.EmployeeResponse;

public interface EmployeeService {
    java.util.List<vn.ipoms.dto.response.account.EmployeeLookupResponse> lookupEmployees(String department);
    PageResponse<EmployeeResponse> getEmployees(EmployeeFilter filter, Pageable pageable);
    EmployeeResponse getEmployee(Long id);
    EmployeeResponse create(SaveEmployeeRequest request);
    EmployeeResponse update(Long id, SaveEmployeeRequest request);
}
