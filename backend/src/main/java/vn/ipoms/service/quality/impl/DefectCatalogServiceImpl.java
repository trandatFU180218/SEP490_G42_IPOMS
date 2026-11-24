package vn.ipoms.service.quality.impl;

import java.util.List;
import java.util.Locale;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.audit.AuditAction;
import vn.ipoms.audit.Auditable;
import vn.ipoms.dto.request.common.VersionActionRequest;
import vn.ipoms.dto.request.quality.RenameDefectGroupRequest;
import vn.ipoms.dto.request.quality.SaveDefectCodeRequest;
import vn.ipoms.dto.response.quality.DefectCodeResponse;
import vn.ipoms.dto.response.quality.DefectGroupResponse;
import vn.ipoms.entity.quality.DefectCode;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.DuplicateResourceException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.quality.DefectCodeRepository;
import vn.ipoms.repository.quality.DefectGroupRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.quality.DefectCatalogService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DefectCatalogServiceImpl implements DefectCatalogService {
    private final DefectGroupRepository groupRepository;
    private final DefectCodeRepository codeRepository;
    private final DefectReportRepository reportRepository;

    @Override
    public List<DefectGroupResponse> getGroups() {
        return groupRepository.findAllByOrderByCodeAsc().stream().map(DefectGroupResponse::from).toList();
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.UPDATE, entity = "DefectGroup", reasonArgument = 1, reasonRequired = false)
    public DefectGroupResponse renameGroup(Long id, RenameDefectGroupRequest request) {
        var group = groupRepository.findById(id).orElseThrow(ResourceNotFoundException::new);
        if (!request.getVersion().equals(group.getVersion())) throw new AppException(ErrorCode.STALE_DATA);
        group.setName(request.getName().trim());
        return DefectGroupResponse.from(groupRepository.saveAndFlush(group));
    }

    @Override
    public List<DefectCodeResponse> getCodes(Long groupId, boolean includeInactive) {
        List<DefectCode> codes = includeInactive
                ? (groupId == null ? codeRepository.findAll() : codeRepository.findByDefectGroupId(groupId))
                : (groupId == null ? codeRepository.findByActiveTrue()
                        : codeRepository.findByDefectGroupIdAndActiveTrue(groupId));
        return codes.stream().map(this::response).toList();
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.CREATE, entity = "DefectCode", reasonArgument = 0, reasonRequired = false)
    public DefectCodeResponse create(SaveDefectCodeRequest request) {
        String code = request.getCode().trim().toUpperCase(Locale.ROOT);
        if (codeRepository.existsByCodeIgnoreCase(code)) throw new DuplicateResourceException("code", code);
        var group = groupRepository.findById(request.getDefectGroupId()).orElseThrow(ResourceNotFoundException::new);
        DefectCode entity = DefectCode.builder().code(code).name(request.getName().trim())
                .defectGroup(group).active(true).updatedBy(currentUserId()).build();
        return response(codeRepository.saveAndFlush(entity));
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.UPDATE, entity = "DefectCode", reasonArgument = 1, reasonRequired = false)
    public DefectCodeResponse update(Long id, SaveDefectCodeRequest request) {
        DefectCode entity = codeRepository.findById(id).orElseThrow(ResourceNotFoundException::new);
        if (request.getVersion() == null || !request.getVersion().equals(entity.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }
        String code = request.getCode().trim().toUpperCase(Locale.ROOT);
        long usage = reportRepository.countByDefectCodeId(id);
        if (usage > 0 && (!entity.getCode().equalsIgnoreCase(code)
                || !entity.getDefectGroup().getId().equals(request.getDefectGroupId()))) {
            throw new AppException(ErrorCode.DEFECT_CODE_USED);
        }
        if (codeRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) throw new DuplicateResourceException("code", code);
        entity.setCode(code); entity.setName(request.getName().trim());
        entity.setDefectGroup(groupRepository.findById(request.getDefectGroupId())
                .orElseThrow(ResourceNotFoundException::new));
        entity.setUpdatedBy(currentUserId());
        return response(codeRepository.saveAndFlush(entity));
    }

    @Override
    @Transactional
    @Auditable(action = AuditAction.UPDATE, entity = "DefectCode", reasonArgument = 2, reasonRequired = false)
    public DefectCodeResponse setActive(Long id, boolean active, VersionActionRequest request) {
        DefectCode entity = codeRepository.findById(id).orElseThrow(ResourceNotFoundException::new);
        if (!request.getVersion().equals(entity.getVersion())) throw new AppException(ErrorCode.STALE_DATA);
        entity.setActive(active); entity.setUpdatedBy(currentUserId());
        return response(codeRepository.saveAndFlush(entity));
    }

    private DefectCodeResponse response(DefectCode code) {
        DefectCodeResponse response = DefectCodeResponse.from(code);
        response.setUsageCount(Math.toIntExact(reportRepository.countByDefectCodeId(code.getId())));
        return response;
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId().orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }
}
