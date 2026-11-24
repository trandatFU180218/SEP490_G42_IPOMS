package vn.ipoms.service.account.impl;

import java.util.Locale;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.audit.AuditAction;
import vn.ipoms.audit.Auditable;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.account.EmployeeFilter;
import vn.ipoms.dto.request.account.SaveEmployeeRequest;
import vn.ipoms.dto.response.account.EmployeeResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.DuplicateResourceException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.mapper.account.EmployeeMapper;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.EmployeeSpecification;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.account.EmployeeService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EmployeeServiceImpl implements EmployeeService {
    @Override
    public java.util.List<vn.ipoms.dto.response.account.EmployeeLookupResponse> lookupEmployees(String department) {
        if (department == null) {
            if (!SecurityUtils.hasRole("CS")) {
                throw new AppException(ErrorCode.FORBIDDEN);
            }
            return repository.findActiveSalesForDelivery();
        }
        if ("PRODUCTION".equals(department)) {
            if (!SecurityUtils.hasRole("QC") && !SecurityUtils.hasRole("WORKER") && !SecurityUtils.hasRole("LAB_LEADER")) {
                throw new AppException(ErrorCode.FORBIDDEN);
            }
            return repository.findActiveProductionForLookup();
        }
        throw new AppException(ErrorCode.VALIDATION_FAILED);
    }
    private final EmployeeRepository repository;
    private final EmployeeMapper mapper;

    @Override
    public PageResponse<EmployeeResponse> getEmployees(EmployeeFilter filter, Pageable pageable) {
        boolean includeLinkedUser = SecurityUtils.hasAuthority("EMPLOYEE_MANAGE");
        return PageResponse.from(repository.findAll(EmployeeSpecification.from(filter), pageable),
                employee -> mapper.toResponse(employee, includeLinkedUser));
    }

    @Override
    public EmployeeResponse getEmployee(Long id) {
        Employee employee = repository.findById(id).orElseThrow(ResourceNotFoundException::new);
        return mapper.toResponse(employee, true);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.CREATE, entity = "Employee", reasonArgument = 0, reasonRequired = false)
    public EmployeeResponse create(SaveEmployeeRequest request) {
        normalize(request);
        validateUnique(request, null);
        Employee employee = mapper.toEntity(request);
        employee.setCreatedBy(currentUserId());
        return mapper.toResponse(repository.saveAndFlush(employee), true);
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.UPDATE, entity = "Employee", reasonArgument = 1, reasonRequired = false)
    public EmployeeResponse update(Long id, SaveEmployeeRequest request) {
        Employee employee = repository.findById(id).orElseThrow(ResourceNotFoundException::new);
        if (request.getVersion() == null || !request.getVersion().equals(employee.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }
        normalize(request);
        validateUnique(request, id);
        mapper.updateEntity(request, employee);
        employee.setUpdatedBy(currentUserId());
        return mapper.toResponse(repository.saveAndFlush(employee), true);
    }

    private void normalize(SaveEmployeeRequest request) {
        request.setEmployeeCode(request.getEmployeeCode().trim().toUpperCase(Locale.ROOT));
        if (request.getSalesCode() != null && request.getSalesCode().isBlank()) request.setSalesCode(null);
        if (request.getSalesCode() != null) request.setSalesCode(request.getSalesCode().trim().toUpperCase(Locale.ROOT));
        request.setFullName(request.getFullName().trim());
        request.setDepartment(request.getDepartment().trim().toUpperCase(Locale.ROOT));
    }

    private void validateUnique(SaveEmployeeRequest request, Long id) {
        boolean duplicateCode = id == null ? repository.existsByEmployeeCodeIgnoreCase(request.getEmployeeCode())
                : repository.existsByEmployeeCodeIgnoreCaseAndIdNot(request.getEmployeeCode(), id);
        if (duplicateCode) throw new DuplicateResourceException("employeeCode", request.getEmployeeCode());
        if (request.getSalesCode() != null && repository.existsBySalesCodeIgnoreCaseAndIdNot(
                request.getSalesCode(), id == null ? -1L : id)) {
            throw new DuplicateResourceException("salesCode", request.getSalesCode());
        }
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId().orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }
}
