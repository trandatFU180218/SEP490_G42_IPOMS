package vn.ipoms.controller.catalog;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.quality.SaveDefectCodeRequest;
import vn.ipoms.dto.response.account.EmployeeResponse;
import vn.ipoms.dto.response.catalog.BlankSuggestionResponse;
import vn.ipoms.dto.response.catalog.ReasonCategoryResponse;
import vn.ipoms.dto.response.production.ProductionRouteResponse;
import vn.ipoms.dto.response.production.ProductionStageResponse;
import vn.ipoms.dto.response.production.ProductionStepResponse;
import vn.ipoms.dto.response.quality.DefectCodeResponse;
import vn.ipoms.dto.response.quality.DefectGroupResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.catalog.Coating;
import vn.ipoms.entity.order.ReasonCategory;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.ProductionStep;
import vn.ipoms.entity.quality.DefectCode;
import vn.ipoms.entity.quality.DefectGroup;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.catalog.BlankRepository;
import vn.ipoms.repository.catalog.CoatingRepository;
import vn.ipoms.repository.order.ReasonCategoryRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.ProductionStepRepository;
import vn.ipoms.repository.quality.DefectCodeRepository;
import vn.ipoms.repository.quality.DefectGroupRepository;
import vn.ipoms.util.AppConstants;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping(AppConstants.API_V1)
@RequiredArgsConstructor
public class CatalogMasterController {

    private final ProductionStageRepository productionStageRepository;
    private final ProductionStepRepository productionStepRepository;
    private final CoatingRepository coatingRepository;
    private final ReasonCategoryRepository reasonCategoryRepository;
    private final DefectGroupRepository defectGroupRepository;
    private final DefectCodeRepository defectCodeRepository;
    private final BlankRepository blankRepository;
    private final EmployeeRepository employeeRepository;

    @GetMapping("/catalog/production-stages")
    public ApiResponse<List<ProductionStageResponse>> getProductionStages() {
        List<ProductionStage> stages = productionStageRepository.findAllByOrderByStageNoAsc();
        List<ProductionStep> allSteps = productionStepRepository.findAllByOrderByStageIdAscSeqAsc();

        Map<Long, List<ProductionStepResponse>> stepsByStageId = allSteps.stream()
                .map(ProductionStepResponse::from)
                .collect(Collectors.groupingBy(ProductionStepResponse::getStageId));

        List<ProductionStageResponse> resp = stages.stream()
                .map(s -> ProductionStageResponse.from(s, stepsByStageId.getOrDefault(s.getId(), List.of())))
                .toList();
        return ApiResponse.ok(resp);
    }

    @GetMapping("/production-routes")
    public ApiResponse<List<ProductionRouteResponse>> getProductionRoutes() {
        List<Coating> allCoatings = coatingRepository.findAll();
        List<ProductionRouteResponse.CoatingRef> arCoatings = allCoatings.stream()
                .filter(Coating::isHasArCoat)
                .map(c -> new ProductionRouteResponse.CoatingRef(c.getId(), c.getName()))
                .toList();

        List<ProductionRouteResponse.CoatingRef> nonArCoatings = allCoatings.stream()
                .filter(c -> !c.isHasArCoat())
                .map(c -> new ProductionRouteResponse.CoatingRef(c.getId(), c.getName()))
                .toList();

        List<ProductionRouteResponse> routes = new ArrayList<>();
        routes.add(ProductionRouteResponse.builder()
                .id(1L)
                .code("HC_AR")
                .name("Stages 1-8 (HC + AR)")
                .stageIds(List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L))
                .coatings(arCoatings)
                .active(true)
                .version(0)
                .build());

        routes.add(ProductionRouteResponse.builder()
                .id(2L)
                .code("COAT_ONE")
                .name("Stages 1-4, 6-8 (Coat One, no AR)")
                .stageIds(List.of(1L, 2L, 3L, 4L, 6L, 7L, 8L))
                .coatings(nonArCoatings)
                .active(true)
                .version(0)
                .build());

        return ApiResponse.ok(routes);
    }

    @PostMapping("/production-steps/{id}/activate")
    public ApiResponse<ProductionStepResponse> activateStep(@PathVariable Long id) {
        ProductionStep step = productionStepRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        step.setActive(true);
        return ApiResponse.ok(ProductionStepResponse.from(productionStepRepository.save(step)));
    }

    @PostMapping("/production-steps/{id}/deactivate")
    public ApiResponse<ProductionStepResponse> deactivateStep(@PathVariable Long id) {
        ProductionStep step = productionStepRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        step.setActive(false);
        return ApiResponse.ok(ProductionStepResponse.from(productionStepRepository.save(step)));
    }

    @PutMapping("/production-steps/{id}")
    public ApiResponse<ProductionStepResponse> updateStep(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        ProductionStep step = productionStepRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        if (body.containsKey("name")) step.setName(String.valueOf(body.get("name")));
        if (body.containsKey("stdMinutes")) {
            Object min = body.get("stdMinutes");
            step.setStdMinutes(min != null ? Integer.valueOf(String.valueOf(min)) : null);
        }
        return ApiResponse.ok(ProductionStepResponse.from(productionStepRepository.save(step)));
    }

    @GetMapping("/catalog/reason-categories")
    public ApiResponse<List<ReasonCategoryResponse>> getReasonCategories(
            @RequestParam(required = false) String group) {
        if (group != null && !group.isBlank() && !"CANNOT_PRODUCE".equalsIgnoreCase(group.trim())) {
            return ApiResponse.ok(List.of());
        }
        List<ReasonCategory> list = reasonCategoryRepository.findAllByOrderByIdAsc();
        List<ReasonCategoryResponse> resp = list.stream()
                .map(ReasonCategoryResponse::from)
                .toList();
        return ApiResponse.ok(resp);
    }

    @GetMapping("/catalog/defect-groups")
    public ApiResponse<List<DefectGroupResponse>> getDefectGroups() {
        List<DefectGroupResponse> list = defectGroupRepository.findAllByOrderByCodeAsc().stream()
                .map(DefectGroupResponse::from)
                .toList();
        return ApiResponse.ok(list);
    }

    @PutMapping("/catalog/defect-groups/{id}")
    public ApiResponse<DefectGroupResponse> renameDefectGroup(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        DefectGroup group = defectGroupRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        if (body != null && body.containsKey("name")) {
            group.setName((String) body.get("name"));
            group = defectGroupRepository.save(group);
        }
        return ApiResponse.ok(DefectGroupResponse.from(group));
    }

    @GetMapping("/catalog/defect-codes")
    public ApiResponse<List<DefectCodeResponse>> getDefectCodes(
            @RequestParam(required = false) Long groupId,
            @RequestParam(required = false) Boolean includeInactive) {
        List<DefectCode> list;
        if (Boolean.TRUE.equals(includeInactive)) {
            list = (groupId != null)
                    ? defectCodeRepository.findByDefectGroupId(groupId)
                    : defectCodeRepository.findAll();
        } else {
            list = (groupId != null)
                    ? defectCodeRepository.findByDefectGroupIdAndActiveTrue(groupId)
                    : defectCodeRepository.findByActiveTrue();
        }
        List<DefectCodeResponse> resp = list.stream()
                .map(DefectCodeResponse::from)
                .toList();
        return ApiResponse.ok(resp);
    }

    @PostMapping("/catalog/defect-codes")
    public ApiResponse<DefectCodeResponse> createDefectCode(@RequestBody SaveDefectCodeRequest request) {
        DefectGroup group = defectGroupRepository.findById(request.getDefectGroupId())
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Defect group not found"));
        DefectCode defectCode = DefectCode.builder()
                .code(request.getCode())
                .name(request.getName())
                .defectGroup(group)
                .active(true)
                .build();
        return ApiResponse.ok(DefectCodeResponse.from(defectCodeRepository.save(defectCode)));
    }

    @PutMapping("/catalog/defect-codes/{id}")
    public ApiResponse<DefectCodeResponse> updateDefectCode(
            @PathVariable Long id,
            @RequestBody SaveDefectCodeRequest request) {
        DefectCode defectCode = defectCodeRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        defectCode.setName(request.getName());
        if (request.getDefectGroupId() != null) {
            DefectGroup group = defectGroupRepository.findById(request.getDefectGroupId())
                    .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Defect group not found"));
            defectCode.setDefectGroup(group);
        }
        return ApiResponse.ok(DefectCodeResponse.from(defectCodeRepository.save(defectCode)));
    }

    @PostMapping("/catalog/defect-codes/{id}/activate")
    public ApiResponse<DefectCodeResponse> activateDefectCode(@PathVariable Long id) {
        DefectCode code = defectCodeRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        code.setActive(true);
        return ApiResponse.ok(DefectCodeResponse.from(defectCodeRepository.save(code)));
    }

    @PostMapping("/catalog/defect-codes/{id}/deactivate")
    public ApiResponse<DefectCodeResponse> deactivateDefectCode(@PathVariable Long id) {
        DefectCode code = defectCodeRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND));
        code.setActive(false);
        return ApiResponse.ok(DefectCodeResponse.from(defectCodeRepository.save(code)));
    }

    @GetMapping("/blanks")
    public ApiResponse<List<BlankSuggestionResponse>> getBlankSuggestions(
            @RequestParam(required = false) Long lensId,
            @RequestParam(required = false) Boolean coded) {
        List<Blank> blanks;
        if (lensId != null) {
            blanks = blankRepository.findCompatibleBlanks(lensId);
            if (blanks.isEmpty()) {
                blanks = blankRepository.findAll();
            }
        } else {
            blanks = blankRepository.findAll();
        }
        List<BlankSuggestionResponse> resp = blanks.stream()
                .map(BlankSuggestionResponse::from)
                .toList();
        return ApiResponse.ok(resp);
    }

    @GetMapping("/employees")
    public ApiResponse<Page<EmployeeResponse>> getEmployees(
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String status,
            @PageableDefault(size = 200) Pageable pageable) {
        List<Employee> all = employeeRepository.findAll();
        List<EmployeeResponse> filtered = all.stream()
                .filter(e -> department == null || department.equalsIgnoreCase(e.getDepartment()))
                .filter(e -> status == null || (e.getStatus() != null && status.equalsIgnoreCase(e.getStatus().name())))
                .map(EmployeeResponse::from)
                .toList();
        return ApiResponse.ok(new PageImpl<>(filtered, pageable, filtered.size()));
    }
}
