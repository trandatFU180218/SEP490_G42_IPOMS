package vn.ipoms.service.quality.impl;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import vn.ipoms.dto.request.common.VersionActionRequest;
import vn.ipoms.dto.request.quality.RenameDefectGroupRequest;
import vn.ipoms.dto.request.quality.SaveDefectCodeRequest;
import vn.ipoms.dto.response.quality.DefectCodeResponse;
import vn.ipoms.dto.response.quality.DefectGroupResponse;
import vn.ipoms.entity.quality.DefectCode;
import vn.ipoms.entity.quality.DefectGroup;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.quality.DefectCodeRepository;
import vn.ipoms.repository.quality.DefectGroupRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.security.UserPrincipal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** UC-SA-16 Manage defect catalog: defect groups are only renamed; used defect codes keep their code and group. */
@ExtendWith(MockitoExtension.class)
class DefectCatalogServiceImplTest {

    private static final long ADMIN_USER_ID = 7L;

    @Mock
    private DefectGroupRepository groupRepository;
    @Mock
    private DefectCodeRepository codeRepository;
    @Mock
    private DefectReportRepository reportRepository;

    @InjectMocks
    private DefectCatalogServiceImpl service;

    private DefectGroup surfaceGroup;
    private DefectGroup coatingGroup;

    @BeforeEach
    void setUp() {
        surfaceGroup = DefectGroup.builder().id(1L).code("G1").name("Surface").version(0).build();
        coatingGroup = DefectGroup.builder().id(2L).code("G2").name("Coating").version(0).build();
    }

    @AfterEach
    void clearSignedInUser() {
        SecurityContextHolder.clearContext();
    }

    private void signIn(long userId) {
        UserPrincipal principal = UserPrincipal.builder().id(userId).username("admin").enabled(true)
                .authorities(List.of()).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    private DefectCode code(long id, String code, DefectGroup group, int version) {
        return DefectCode.builder().id(id).code(code).name("Scratch").defectGroup(group).active(true)
                .version(version).build();
    }

    private SaveDefectCodeRequest save(String code, String name, Long groupId, Integer version) {
        return SaveDefectCodeRequest.builder().code(code).name(name).defectGroupId(groupId).version(version).build();
    }

    private RenameDefectGroupRequest rename(String name, Integer version) {
        RenameDefectGroupRequest request = new RenameDefectGroupRequest();
        request.setName(name);
        request.setVersion(version);
        return request;
    }

    private VersionActionRequest version(Integer value) {
        VersionActionRequest request = new VersionActionRequest();
        request.setVersion(value);
        return request;
    }

    private void saveReturnsArgument() {
        when(codeRepository.saveAndFlush(any(DefectCode.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private ErrorCode errorOf(Runnable call) {
        try {
            call.run();
        } catch (AppException ex) {
            return ex.getErrorCode();
        }
        throw new AssertionError("Expected an AppException");
    }

    // ---- getGroups ----

    @Test
    @DisplayName("UTC001 getGroups: returns every group ordered by code")
    void utc001GetGroupsReturnsAllGroups() {
        when(groupRepository.findAllByOrderByCodeAsc()).thenReturn(List.of(surfaceGroup, coatingGroup));

        List<DefectGroupResponse> groups = service.getGroups();

        assertThat(groups).extracting(DefectGroupResponse::getCode).containsExactly("G1", "G2");
        assertThat(groups.get(0).getName()).isEqualTo("Surface");
    }

    // ---- renameGroup ----

    @Test
    @DisplayName("UTC002 renameGroup: trims and saves the new name")
    void utc002RenameGroupSavesTrimmedName() {
        when(groupRepository.findById(1L)).thenReturn(Optional.of(surfaceGroup));
        when(groupRepository.saveAndFlush(surfaceGroup)).thenReturn(surfaceGroup);

        DefectGroupResponse response = service.renameGroup(1L, rename("  Surface defects  ", 0));

        assertThat(response.getName()).isEqualTo("Surface defects");
        assertThat(surfaceGroup.getName()).isEqualTo("Surface defects");
        verify(groupRepository).saveAndFlush(surfaceGroup);
    }

    @Test
    @DisplayName("UTC003 renameGroup: group not found")
    void utc003RenameGroupNotFound() {
        when(groupRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.renameGroup(99L, rename("Surface defects", 0))))
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(groupRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC004 renameGroup: outdated version")
    void utc004RenameGroupOutdatedVersion() {
        surfaceGroup.setVersion(3);
        when(groupRepository.findById(1L)).thenReturn(Optional.of(surfaceGroup));

        assertThat(errorOf(() -> service.renameGroup(1L, rename("Surface defects", 2))))
                .isEqualTo(ErrorCode.STALE_DATA);
        assertThat(surfaceGroup.getName()).isEqualTo("Surface");
        verify(groupRepository, never()).saveAndFlush(any());
    }

    // ---- getCodes ----

    @Test
    @DisplayName("UTC005 getCodes: all groups including inactive codes")
    void utc005GetCodesAllIncludingInactive() {
        DefectCode inactive = code(11L, "SC-02", surfaceGroup, 0);
        inactive.setActive(false);
        when(codeRepository.findAll()).thenReturn(List.of(code(10L, "SC-01", surfaceGroup, 0), inactive));

        List<DefectCodeResponse> codes = service.getCodes(null, true);

        assertThat(codes).extracting(DefectCodeResponse::getCode).containsExactly("SC-01", "SC-02");
        assertThat(codes).extracting(DefectCodeResponse::isActive).containsExactly(true, false);
    }

    @Test
    @DisplayName("UTC006 getCodes: one group including inactive codes")
    void utc006GetCodesOneGroupIncludingInactive() {
        when(codeRepository.findByDefectGroupId(2L)).thenReturn(List.of(code(20L, "CT-01", coatingGroup, 0)));

        List<DefectCodeResponse> codes = service.getCodes(2L, true);

        assertThat(codes).extracting(DefectCodeResponse::getDefectGroupId).containsExactly(2L);
        verify(codeRepository, never()).findAll();
    }

    @Test
    @DisplayName("UTC007 getCodes: all groups, active codes only")
    void utc007GetCodesAllActiveOnly() {
        when(codeRepository.findByActiveTrue()).thenReturn(List.of(code(10L, "SC-01", surfaceGroup, 0)));

        List<DefectCodeResponse> codes = service.getCodes(null, false);

        assertThat(codes).extracting(DefectCodeResponse::getCode).containsExactly("SC-01");
        verify(codeRepository, never()).findAll();
    }

    @Test
    @DisplayName("UTC008 getCodes: one group, active codes only, with usage count")
    void utc008GetCodesOneGroupActiveOnlyWithUsage() {
        when(codeRepository.findByDefectGroupIdAndActiveTrue(1L))
                .thenReturn(List.of(code(10L, "SC-01", surfaceGroup, 0)));
        when(reportRepository.countByDefectCodeId(10L)).thenReturn(4L);

        List<DefectCodeResponse> codes = service.getCodes(1L, false);

        assertThat(codes).hasSize(1);
        assertThat(codes.get(0).getUsageCount()).isEqualTo(4);
        assertThat(codes.get(0).getDefectGroupCode()).isEqualTo("G1");
    }

    // ---- create ----

    @Test
    @DisplayName("UTC009 create: saves an active code in upper case")
    void utc009CreateSavesActiveUpperCaseCode() {
        signIn(ADMIN_USER_ID);
        when(codeRepository.existsByCodeIgnoreCase("SC-03")).thenReturn(false);
        when(groupRepository.findById(1L)).thenReturn(Optional.of(surfaceGroup));
        saveReturnsArgument();

        DefectCodeResponse response = service.create(save(" sc-03 ", "  Deep scratch ", 1L, null));

        ArgumentCaptor<DefectCode> saved = ArgumentCaptor.forClass(DefectCode.class);
        verify(codeRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getCode()).isEqualTo("SC-03");
        assertThat(saved.getValue().getName()).isEqualTo("Deep scratch");
        assertThat(saved.getValue().getDefectGroup()).isSameAs(surfaceGroup);
        assertThat(saved.getValue().isActive()).isTrue();
        assertThat(saved.getValue().getUpdatedBy()).isEqualTo(ADMIN_USER_ID);
        assertThat(response.getUsageCount()).isZero();
    }

    @Test
    @DisplayName("UTC010 create: code already exists")
    void utc010CreateDuplicateCode() {
        when(codeRepository.existsByCodeIgnoreCase("SC-01")).thenReturn(true);

        assertThat(errorOf(() -> service.create(save("sc-01", "Scratch", 1L, null))))
                .isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
        verify(codeRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC011 create: defect group not found")
    void utc011CreateGroupNotFound() {
        when(codeRepository.existsByCodeIgnoreCase("SC-03")).thenReturn(false);
        when(groupRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.create(save("SC-03", "Deep scratch", 99L, null))))
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(codeRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC012 create: no signed-in user")
    void utc012CreateWithoutSignedInUser() {
        when(codeRepository.existsByCodeIgnoreCase("SC-03")).thenReturn(false);
        when(groupRepository.findById(1L)).thenReturn(Optional.of(surfaceGroup));

        assertThat(errorOf(() -> service.create(save("SC-03", "Deep scratch", 1L, null))))
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verify(codeRepository, never()).saveAndFlush(any());
    }

    // ---- update ----

    @Test
    @DisplayName("UTC013 update: unused code may change its code and group")
    void utc013UpdateUnusedCodeChangesCodeAndGroup() {
        signIn(ADMIN_USER_ID);
        DefectCode entity = code(10L, "SC-01", surfaceGroup, 2);
        when(codeRepository.findById(10L)).thenReturn(Optional.of(entity));
        when(reportRepository.countByDefectCodeId(10L)).thenReturn(0L);
        when(codeRepository.existsByCodeIgnoreCaseAndIdNot("CT-09", 10L)).thenReturn(false);
        when(groupRepository.findById(2L)).thenReturn(Optional.of(coatingGroup));
        saveReturnsArgument();

        DefectCodeResponse response = service.update(10L, save("ct-09", " Coating peel ", 2L, 2));

        assertThat(entity.getCode()).isEqualTo("CT-09");
        assertThat(entity.getName()).isEqualTo("Coating peel");
        assertThat(entity.getDefectGroup()).isSameAs(coatingGroup);
        assertThat(entity.getUpdatedBy()).isEqualTo(ADMIN_USER_ID);
        assertThat(response.getDefectGroupId()).isEqualTo(2L);
        assertThat(response.getUsageCount()).isZero();
    }

    @Test
    @DisplayName("UTC014 update: version is missing")
    void utc014UpdateWithoutVersion() {
        when(codeRepository.findById(10L)).thenReturn(Optional.of(code(10L, "SC-01", surfaceGroup, 2)));

        assertThat(errorOf(() -> service.update(10L, save("SC-01", "Scratch", 1L, null))))
                .isEqualTo(ErrorCode.STALE_DATA);
        verify(codeRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC015 update: outdated version")
    void utc015UpdateOutdatedVersion() {
        when(codeRepository.findById(10L)).thenReturn(Optional.of(code(10L, "SC-01", surfaceGroup, 2)));

        assertThat(errorOf(() -> service.update(10L, save("SC-01", "Scratch", 1L, 1))))
                .isEqualTo(ErrorCode.STALE_DATA);
        verify(codeRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC016 update: defect code not found")
    void utc016UpdateCodeNotFound() {
        when(codeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.update(99L, save("SC-01", "Scratch", 1L, 0))))
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC017 update: code used by one report cannot change its code")
    void utc017UpdateUsedCodeCannotChangeCode() {
        when(codeRepository.findById(10L)).thenReturn(Optional.of(code(10L, "SC-01", surfaceGroup, 2)));
        when(reportRepository.countByDefectCodeId(10L)).thenReturn(1L);

        assertThat(errorOf(() -> service.update(10L, save("SC-09", "Scratch", 1L, 2))))
                .isEqualTo(ErrorCode.DEFECT_CODE_USED);
        verify(codeRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC018 update: used code cannot move to another group")
    void utc018UpdateUsedCodeCannotChangeGroup() {
        when(codeRepository.findById(10L)).thenReturn(Optional.of(code(10L, "SC-01", surfaceGroup, 2)));
        when(reportRepository.countByDefectCodeId(10L)).thenReturn(3L);

        assertThat(errorOf(() -> service.update(10L, save("sc-01", "Scratch", 2L, 2))))
                .isEqualTo(ErrorCode.DEFECT_CODE_USED);
        verify(codeRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC019 update: used code keeps code and group, only the name changes")
    void utc019UpdateUsedCodeRenamesOnly() {
        signIn(ADMIN_USER_ID);
        DefectCode entity = code(10L, "SC-01", surfaceGroup, 2);
        when(codeRepository.findById(10L)).thenReturn(Optional.of(entity));
        when(reportRepository.countByDefectCodeId(10L)).thenReturn(3L);
        when(codeRepository.existsByCodeIgnoreCaseAndIdNot("SC-01", 10L)).thenReturn(false);
        when(groupRepository.findById(1L)).thenReturn(Optional.of(surfaceGroup));
        saveReturnsArgument();

        DefectCodeResponse response = service.update(10L, save("sc-01", "Light scratch", 1L, 2));

        assertThat(entity.getName()).isEqualTo("Light scratch");
        assertThat(entity.getCode()).isEqualTo("SC-01");
        assertThat(response.getUsageCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("UTC020 update: new code belongs to another defect code")
    void utc020UpdateDuplicateCode() {
        when(codeRepository.findById(10L)).thenReturn(Optional.of(code(10L, "SC-01", surfaceGroup, 2)));
        when(reportRepository.countByDefectCodeId(10L)).thenReturn(0L);
        when(codeRepository.existsByCodeIgnoreCaseAndIdNot("SC-02", 10L)).thenReturn(true);

        assertThat(errorOf(() -> service.update(10L, save("SC-02", "Scratch", 1L, 2))))
                .isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
        verify(codeRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC021 update: new defect group not found")
    void utc021UpdateGroupNotFound() {
        when(codeRepository.findById(10L)).thenReturn(Optional.of(code(10L, "SC-01", surfaceGroup, 2)));
        when(reportRepository.countByDefectCodeId(10L)).thenReturn(0L);
        when(codeRepository.existsByCodeIgnoreCaseAndIdNot("SC-01", 10L)).thenReturn(false);
        when(groupRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.update(10L, save("SC-01", "Scratch", 99L, 2))))
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(codeRepository, never()).saveAndFlush(any());
    }

    // ---- setActive ----

    @Test
    @DisplayName("UTC022 setActive: deactivates a code")
    void utc022SetActiveDeactivates() {
        signIn(ADMIN_USER_ID);
        DefectCode entity = code(10L, "SC-01", surfaceGroup, 2);
        when(codeRepository.findById(10L)).thenReturn(Optional.of(entity));
        when(reportRepository.countByDefectCodeId(10L)).thenReturn(5L);
        saveReturnsArgument();

        DefectCodeResponse response = service.setActive(10L, false, version(2));

        assertThat(entity.isActive()).isFalse();
        assertThat(entity.getUpdatedBy()).isEqualTo(ADMIN_USER_ID);
        assertThat(response.isActive()).isFalse();
        assertThat(response.getUsageCount()).isEqualTo(5);
    }

    @Test
    @DisplayName("UTC023 setActive: activates an inactive code")
    void utc023SetActiveActivates() {
        signIn(ADMIN_USER_ID);
        DefectCode entity = code(10L, "SC-01", surfaceGroup, 2);
        entity.setActive(false);
        when(codeRepository.findById(10L)).thenReturn(Optional.of(entity));
        saveReturnsArgument();

        DefectCodeResponse response = service.setActive(10L, true, version(2));

        assertThat(entity.isActive()).isTrue();
        assertThat(response.isActive()).isTrue();
    }

    @Test
    @DisplayName("UTC024 setActive: defect code not found")
    void utc024SetActiveNotFound() {
        when(codeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.setActive(99L, false, version(0))))
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC025 setActive: outdated version")
    void utc025SetActiveOutdatedVersion() {
        DefectCode entity = code(10L, "SC-01", surfaceGroup, 2);
        when(codeRepository.findById(10L)).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> service.setActive(10L, false, version(1)))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.STALE_DATA);
        assertThat(entity.isActive()).isTrue();
        verify(codeRepository, never()).saveAndFlush(any());
    }
}
