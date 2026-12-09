package vn.ipoms.service.report;

import java.time.LocalDate;

import vn.ipoms.dto.response.report.WorkerStatisticsResponse;

/** UC-LL-11 View Worker Statistics; the shared figures follow {@link WorkerOutputRules}. */
public interface WorkerStatisticsService {
    WorkerStatisticsResponse getStatistics(LocalDate from, LocalDate to);
}
