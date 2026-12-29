package vn.ipoms.service.production.impl;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.ipoms.dto.request.common.VersionActionRequest;
import vn.ipoms.dto.request.production.SaveProductionStepRequest;
import vn.ipoms.dto.response.production.ProductionStageResponse;
import vn.ipoms.dto.response.production.ProductionStepResponse;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.ProductionStep;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.ProductionStepRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** UC-SA-15 Configure production stages: steps are added, edited and switched on or off; QC steps stay active. */
@ExtendWith(MockitoExtension.class)
class ProductionConfigServiceImplTest {

    @Mock
    private ProductionStageRepository stageRepository;
    @Mock
    private ProductionStepRepository stepRepository;

    @InjectMocks
    private ProductionConfigServiceImpl service;

    private ProductionStage preparation;
    private ProductionStage surface;

    @BeforeEach
    void setUp() {
        preparation = ProductionStage.builder().id(1L).stageNo(1).name("Preparation").build();
        surface = ProductionStage.builder().id(2L).stageNo(2).name("Surface").build();
    }

    private ProductionStep step(long id, ProductionStage stage, int seq, String name, int version) {
        return ProductionStep.builder().id(id).stage(stage).seq(seq).name(name).stdMinutes(10)
                .qcStep(false).active(true).version(version).build();
    }

    private SaveProductionStepRequest save(String name, Integer seq, Integer stdMinutes, Integer version) {
        SaveProductionStepRequest request = new SaveProductionStepRequest();
        request.setName(name);
        request.setSeq(seq);
        request.setStdMinutes(stdMinutes);
        request.setVersion(version);
        return request;
    }

    private VersionActionRequest version(Integer value) {
        VersionActionRequest request = new VersionActionRequest();
        request.setVersion(value);
        return request;
    }

    private void saveReturnsArgument() {
        when(stepRepository.saveAndFlush(any(ProductionStep.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private ErrorCode errorOf(Runnable call) {
        try {
            call.run();
        } catch (AppException ex) {
            return ex.getErrorCode();
        }
        throw new AssertionError("Expected an AppException");
    }

    // ---- getStages ----

    @Test
    @DisplayName("UTC001 getStages: each stage carries its own steps; a stage without steps gets an empty list")
    void utc001GetStagesGroupsStepsByStage() {
        when(stepRepository.findAllByOrderByStageIdAscSeqAsc()).thenReturn(List.of(
                step(11L, preparation, 1, "Check blank", 0),
                step(12L, preparation, 2, "Mark axis", 0)));
        when(stageRepository.findAllByOrderByStageNoAsc()).thenReturn(List.of(preparation, surface));

        List<ProductionStageResponse> stages = service.getStages();

        assertThat(stages).extracting(ProductionStageResponse::getStageCode)
                .containsExactly("PREPARATION", "SURFACE");
        assertThat(stages.get(0).getSteps()).extracting(ProductionStepResponse::getName)
                .containsExactly("Check blank", "Mark axis");
        assertThat(stages.get(1).getSteps()).isEmpty();
    }

    // ---- addStep ----

    @Test
    @DisplayName("UTC002 addStep: saves an active, non-QC step at the given position")
    void utc002AddStepWithGivenSeq() {
        when(stageRepository.findById(2L)).thenReturn(Optional.of(surface));
        when(stepRepository.existsByStageIdAndNameIgnoreCase(2L, "Polish")).thenReturn(false);
        saveReturnsArgument();

        ProductionStepResponse response = service.addStep(2L, save("  Polish  ", 3, 15, null));

        ArgumentCaptor<ProductionStep> saved = ArgumentCaptor.forClass(ProductionStep.class);
        verify(stepRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getStage()).isSameAs(surface);
        assertThat(saved.getValue().getSeq()).isEqualTo(3);
        assertThat(saved.getValue().getName()).isEqualTo("Polish");
        assertThat(saved.getValue().getStdMinutes()).isEqualTo(15);
        assertThat(saved.getValue().isQcStep()).isFalse();
        assertThat(saved.getValue().isActive()).isTrue();
        assertThat(response.getStageId()).isEqualTo(2L);
        verify(stepRepository, never()).findByStageIdOrderBySeqAsc(any());
    }

    @Test
    @DisplayName("UTC003 addStep: without a position the step goes after the existing steps")
    void utc003AddStepAppendsWhenSeqMissing() {
        when(stageRepository.findById(2L)).thenReturn(Optional.of(surface));
        when(stepRepository.existsByStageIdAndNameIgnoreCase(2L, "Polish")).thenReturn(false);
        when(stepRepository.findByStageIdOrderBySeqAsc(2L)).thenReturn(List.of(
                step(21L, surface, 1, "Generate", 0),
                step(22L, surface, 2, "Fine", 0)));
        saveReturnsArgument();

        ProductionStepResponse response = service.addStep(2L, save("Polish", null, null, null));

        assertThat(response.getSeq()).isEqualTo(3);
        assertThat(response.getStdMinutes()).isNull();
    }

    @Test
    @DisplayName("UTC004 addStep: stage not found")
    void utc004AddStepStageNotFound() {
        when(stageRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.addStep(99L, save("Polish", 1, 15, null))))
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(stepRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC005 addStep: name already used in the stage")
    void utc005AddStepDuplicateName() {
        when(stageRepository.findById(2L)).thenReturn(Optional.of(surface));
        when(stepRepository.existsByStageIdAndNameIgnoreCase(2L, "Generate")).thenReturn(true);

        assertThat(errorOf(() -> service.addStep(2L, save(" Generate ", 1, 15, null))))
                .isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
        verify(stepRepository, never()).saveAndFlush(any());
    }

    // ---- updateStep ----

    @Test
    @DisplayName("UTC006 updateStep: changes name, position and standard minutes")
    void utc006UpdateStepChangesAllFields() {
        ProductionStep entity = step(21L, surface, 1, "Generate", 4);
        when(stepRepository.findById(21L)).thenReturn(Optional.of(entity));
        when(stepRepository.existsByStageIdAndNameIgnoreCaseAndIdNot(2L, "Rough generate", 21L)).thenReturn(false);
        saveReturnsArgument();

        ProductionStepResponse response = service.updateStep(21L, save(" Rough generate ", 4, 20, 4));

        assertThat(entity.getName()).isEqualTo("Rough generate");
        assertThat(entity.getSeq()).isEqualTo(4);
        assertThat(entity.getStdMinutes()).isEqualTo(20);
        assertThat(response.getName()).isEqualTo("Rough generate");
    }

    @Test
    @DisplayName("UTC007 updateStep: without a position the step keeps its position")
    void utc007UpdateStepKeepsSeqWhenMissing() {
        ProductionStep entity = step(21L, surface, 1, "Generate", 4);
        when(stepRepository.findById(21L)).thenReturn(Optional.of(entity));
        when(stepRepository.existsByStageIdAndNameIgnoreCaseAndIdNot(2L, "Generate", 21L)).thenReturn(false);
        saveReturnsArgument();

        service.updateStep(21L, save("Generate", null, null, 4));

        assertThat(entity.getSeq()).isEqualTo(1);
        assertThat(entity.getStdMinutes()).isNull();
    }

    @Test
    @DisplayName("UTC008 updateStep: step not found")
    void utc008UpdateStepNotFound() {
        when(stepRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.updateStep(99L, save("Generate", 1, 15, 0))))
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC009 updateStep: version is missing")
    void utc009UpdateStepWithoutVersion() {
        when(stepRepository.findById(21L)).thenReturn(Optional.of(step(21L, surface, 1, "Generate", 4)));

        assertThat(errorOf(() -> service.updateStep(21L, save("Generate", 1, 15, null))))
                .isEqualTo(ErrorCode.STALE_DATA);
        verify(stepRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC010 updateStep: outdated version")
    void utc010UpdateStepOutdatedVersion() {
        when(stepRepository.findById(21L)).thenReturn(Optional.of(step(21L, surface, 1, "Generate", 4)));

        assertThat(errorOf(() -> service.updateStep(21L, save("Generate", 1, 15, 3))))
                .isEqualTo(ErrorCode.STALE_DATA);
        verify(stepRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC011 updateStep: name used by another step of the same stage")
    void utc011UpdateStepDuplicateName() {
        ProductionStep entity = step(21L, surface, 1, "Generate", 4);
        when(stepRepository.findById(21L)).thenReturn(Optional.of(entity));
        when(stepRepository.existsByStageIdAndNameIgnoreCaseAndIdNot(2L, "Fine", 21L)).thenReturn(true);

        assertThat(errorOf(() -> service.updateStep(21L, save("Fine", 1, 15, 4))))
                .isEqualTo(ErrorCode.DUPLICATE_RESOURCE);
        assertThat(entity.getName()).isEqualTo("Generate");
        verify(stepRepository, never()).saveAndFlush(any());
    }

    // ---- setActive ----

    @Test
    @DisplayName("UTC012 setActive: deactivates a normal step")
    void utc012SetActiveDeactivatesNormalStep() {
        ProductionStep entity = step(21L, surface, 1, "Generate", 4);
        when(stepRepository.findById(21L)).thenReturn(Optional.of(entity));
        saveReturnsArgument();

        ProductionStepResponse response = service.setActive(21L, false, version(4));

        assertThat(entity.isActive()).isFalse();
        assertThat(response.isActive()).isFalse();
    }

    @Test
    @DisplayName("UTC013 setActive: a QC step cannot be deactivated")
    void utc013SetActiveRejectsDeactivatingQcStep() {
        ProductionStep entity = step(23L, surface, 3, "QC1", 4);
        entity.setQcStep(true);
        when(stepRepository.findById(23L)).thenReturn(Optional.of(entity));

        assertThat(errorOf(() -> service.setActive(23L, false, version(4))))
                .isEqualTo(ErrorCode.QC_STEP_REQUIRED);
        assertThat(entity.isActive()).isTrue();
        verify(stepRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("UTC014 setActive: a QC step can be activated")
    void utc014SetActiveActivatesQcStep() {
        ProductionStep entity = step(23L, surface, 3, "QC1", 4);
        entity.setQcStep(true);
        entity.setActive(false);
        when(stepRepository.findById(23L)).thenReturn(Optional.of(entity));
        saveReturnsArgument();

        ProductionStepResponse response = service.setActive(23L, true, version(4));

        assertThat(entity.isActive()).isTrue();
        assertThat(response.isQcStep()).isTrue();
    }

    @Test
    @DisplayName("UTC015 setActive: outdated version")
    void utc015SetActiveOutdatedVersion() {
        ProductionStep entity = step(21L, surface, 1, "Generate", 4);
        when(stepRepository.findById(21L)).thenReturn(Optional.of(entity));

        assertThat(errorOf(() -> service.setActive(21L, false, version(3))))
                .isEqualTo(ErrorCode.STALE_DATA);
        assertThat(entity.isActive()).isTrue();
        verify(stepRepository, never()).saveAndFlush(any());
    }
}
