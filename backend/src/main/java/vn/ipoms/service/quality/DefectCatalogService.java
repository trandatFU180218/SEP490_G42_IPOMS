package vn.ipoms.service.quality;

import java.util.List;

import vn.ipoms.dto.request.common.VersionActionRequest;
import vn.ipoms.dto.request.quality.RenameDefectGroupRequest;
import vn.ipoms.dto.request.quality.SaveDefectCodeRequest;
import vn.ipoms.dto.response.quality.DefectCodeResponse;
import vn.ipoms.dto.response.quality.DefectGroupResponse;

public interface DefectCatalogService {
    List<DefectGroupResponse> getGroups();
    DefectGroupResponse renameGroup(Long id, RenameDefectGroupRequest request);
    List<DefectCodeResponse> getCodes(Long groupId, boolean includeInactive);
    DefectCodeResponse create(SaveDefectCodeRequest request);
    DefectCodeResponse update(Long id, SaveDefectCodeRequest request);
    DefectCodeResponse setActive(Long id, boolean active, VersionActionRequest request);
}
