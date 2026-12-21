package vn.ipoms.service.report.impl;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.report.ProductionSourceFilter;
import vn.ipoms.dto.request.report.ProductionStatisticsFilter;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse;
import vn.ipoms.entity.account.AuthEvent;
import vn.ipoms.entity.enums.AuthEventType;
import vn.ipoms.infrastructure.excel.ExcelExporter;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.AuthEventRepository;
import vn.ipoms.repository.report.AnalyticsRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.report.ProductionStatisticsService;
import vn.ipoms.service.report.WorkerOutputRules;
import vn.ipoms.service.report.WorkerOutputRules.OutputGroup;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductionStatisticsServiceImpl implements ProductionStatisticsService {
    private final AnalyticsRepository analytics;
    private final ExcelExporter exporter;
    private final AuthEventRepository authEventRepository;

    @Override
    public ProductionStatisticsResponse getStatistics(ProductionStatisticsFilter f) {
        List<Map<String,Object>> current = analytics.productionRows(f.getFrom(),f.getTo(),f.getStageId(),f.getEmployeeId());
        List<Map<String,Object>> previous = analytics.productionRows(f.getCompareFrom(),f.getCompareTo(),f.getStageId(),f.getEmployeeId());
        List<Map<String,Object>> currentDefects = analytics.attributedDefectRows(f.getFrom(),f.getTo(),f.getStageId(),f.getEmployeeId());
        List<Map<String,Object>> previousDefects = analytics.attributedDefectRows(f.getCompareFrom(),f.getCompareTo(),f.getStageId(),f.getEmployeeId());
        Map<Long,List<Map<String,Object>>> currentByEmployee = groupEmployee(current);
        Map<Long,List<Map<String,Object>>> previousByEmployee = groupEmployee(previous);
        Map<Long,List<Map<String,Object>>> currentDefectsByEmployee = groupEmployee(currentDefects);
        Map<Long,List<Map<String,Object>>> previousDefectsByEmployee = groupEmployee(previousDefects);
        // Employees with attributed defects but no stage record are listed too, so the rows add up to the totals.
        Set<Long> ids = union(currentByEmployee,previousByEmployee,currentDefectsByEmployee,previousDefectsByEmployee);
        List<ProductionStatisticsResponse.EmployeeRow> employees = ids.stream().map(id -> employee(id,
                currentByEmployee.getOrDefault(id,List.of()),previousByEmployee.getOrDefault(id,List.of()),
                currentDefectsByEmployee.getOrDefault(id,List.of()),previousDefectsByEmployee.getOrDefault(id,List.of()))).toList();
        var currentTotal = withQc(figures(current,currentDefects,analytics.produced(f.getFrom(),f.getTo(),null)),
                analytics.qcFirstPass(f.getFrom(),f.getTo()));
        var previousTotal = withQc(figures(previous,previousDefects,analytics.produced(f.getCompareFrom(),f.getCompareTo(),null)),
                analytics.qcFirstPass(f.getCompareFrom(),f.getCompareTo()));
        var qc = qcInspectors(analytics.qcRows(f.getFrom(),f.getTo()),analytics.qcRows(f.getCompareFrom(),f.getCompareTo()));
        return ProductionStatisticsResponse.builder()
                .period(new ProductionStatisticsResponse.Period(f.getFrom(),f.getTo()))
                .comparison(new ProductionStatisticsResponse.Period(f.getCompareFrom(),f.getCompareTo()))
                .comparisonHasData(!previous.isEmpty() || previousTotal.produced()>0)
                .totals(new ProductionStatisticsResponse.Totals(currentTotal,previousTotal))
                .employees(employees).qcInspectors(qc).build();
    }

    @Override
    public PageResponse<ProductionStatisticsResponse.SourceRow> getSources(ProductionSourceFilter f, Pageable pageable) {
        // "Produced" counts lenses that passed QC2 whatever the stage and employee filter, so its records are inspections.
        List<Map<String,Object>> rows = "produced".equalsIgnoreCase(f.getMetric()) ? analytics.producedLensRows(f.getFrom(),f.getTo())
                : analytics.productionRows(f.getFrom(),f.getTo(),f.getStageId(),f.getEmployeeId()).stream()
                .filter(row -> sourceMatches(row,f.getMetric())).toList();
        int from=Math.min((int)pageable.getOffset(),rows.size()); int to=Math.min(from+pageable.getPageSize(),rows.size());
        List<ProductionStatisticsResponse.SourceRow> content=rows.subList(from,to).stream().map(this::source).toList();
        int pages=rows.isEmpty()?0:(int)Math.ceil((double)rows.size()/pageable.getPageSize());
        return new PageResponse<>(content,pageable.getPageNumber(),pageable.getPageSize(),rows.size(),pages,to>=rows.size());
    }

    /** Upper bound of stage records in one export (GBR-AC-12). */
    private static final int MAX_EXPORT_SOURCE_ROWS = 50_000;
    private static final String ALL = "All";
    /** Figures of the Summary sheet in the column order of the AC-13 table; each gets period, comparison, difference, % change. */
    /** Shared figures carry the names of Worker Statistics (ĐX-24): Output (lenses), NG, Attributed defects, Abnormally fast. */
    private static final List<String> SUMMARY_FIGURES = List.of("Output (lenses)", "Original", "Rework", "Remake",
            "Coating batches", "NG", "Attributed defects", "Defect rate (%)", "First-pass QC yield (%)",
            "Time vs standard (%)", "Abnormally fast");

    /**
     * UC-AC-12: the statistics being viewed as .xlsx. Figures and the comparison follow the AC-13 screen: counts show the
     * difference and the % change ("New" when the comparison is 0), rates (defect rate, first-pass yield, time against standard, in %)
     * show the difference in points only. First-pass yield is attributed only at the total (TOTAL row), like the screen.
     */
    @Override
    @Transactional
    public byte[] export(ProductionStatisticsFilter f) {
        ProductionStatisticsResponse stats = getStatistics(f);
        List<Map<String,Object>> sourceRows = analytics.productionRows(
                f.getFrom(),f.getTo(),f.getStageId(),f.getEmployeeId());
        if (sourceRows.isEmpty() && stats.employees().isEmpty()) throw new AppException(ErrorCode.EXPORT_NO_DATA);
        if (sourceRows.size() > MAX_EXPORT_SOURCE_ROWS) throw new AppException(ErrorCode.EXPORT_LIMIT_EXCEEDED);

        List<List<Object>> summary = new ArrayList<>();
        summary.add(summaryRow("TOTAL", "All employees", null, null, "LENS",
                stats.totals().current(), stats.totals().previous()));
        for (var employee : stats.employees()) {
            for (var stage : employee.stages()) {
                summary.add(summaryRow(employee.employeeCode(), employee.name(), stage.stage().stageCode(),
                        stage.stage().stageName(), stage.unit(), stage.current(), stage.previous()));
            }
        }
        List<List<Object>> details = sourceRows.stream().map(row -> {
            var source = source(row);
            return java.util.Arrays.<Object>asList(source.jobNo(), source.orderCode(),
                    source.stage().stageCode(), source.stage().stageName(), source.employeeName(),
                    source.finishedAt(), source.quantity(), source.outputGroup(), source.qcResult(),
                    source.status(), source.ngQty(), source.actualMinutes(), source.standardMinutes(), source.fast());
        }).toList();

        String stageFilter = f.getStageId() == null ? ALL : stats.employees().stream()
                .flatMap(employee -> employee.stages().stream()).map(ProductionStatisticsResponse.StageRow::stage)
                .filter(stage -> f.getStageId().equals(stage.id())).findFirst()
                .map(stage -> stage.stageName() + " (id " + stage.id() + ")").orElse("id " + f.getStageId());
        String employeeFilter = f.getEmployeeId() == null ? ALL : stats.employees().stream()
                .filter(employee -> f.getEmployeeId().equals(employee.employeeId())).findFirst()
                .map(employee -> employee.name() + " (" + employee.employeeCode() + ")").orElse("id " + f.getEmployeeId());
        List<List<Object>> metadata = List.of(
                List.of("Exported by",SecurityUtils.getCurrentUsername().orElse(
                        String.valueOf(SecurityUtils.getCurrentUserId().orElse(null)))),
                List.of("Exported at",LocalDateTime.now()),
                List.of("Period type",Objects.requireNonNullElse(f.getPeriodType(),"-")),
                List.of("Period from",f.getFrom()),List.of("Period to",f.getTo()),
                List.of("Comparison type",Objects.requireNonNullElse(f.getComparisonType(),"-")),
                List.of("Comparison from",f.getCompareFrom()),List.of("Comparison to",f.getCompareTo()),
                List.of("Stage",stageFilter),List.of("Employee",employeeFilter),
                List.of("Source rows",details.size()));
        List<String> summaryHeaders = new ArrayList<>(List.of("Employee code","Employee","Stage code","Stage","Unit"));
        for (String figure : SUMMARY_FIGURES) {
            boolean rate = figure.endsWith("(%)");
            summaryHeaders.addAll(List.of(figure + " - period", figure + " - comparison",
                    figure + (rate ? " - difference (points)" : " - difference"), figure + " - % change"));
        }

        byte[] file;
        try {
            file = exporter.export(List.of(
                    new ExcelExporter.WorkbookSheet("Metadata",List.of("Field","Value"),metadata),
                    new ExcelExporter.WorkbookSheet("Summary", summaryHeaders, summary),
                    new ExcelExporter.WorkbookSheet("Details", List.of("JOB number","Order code",
                            "Stage code","Stage","Employee","Finish time","Lenses","Output group",
                            "QC result","Status","NG","Actual minutes","Standard minutes","Abnormally fast"), details)));
        } catch (RuntimeException e) {
            throw new AppException(ErrorCode.EXPORT_FILE_CREATION_FAILED);
        }
        // Written once the file exists, so a failed export leaves no event.
        String detail = "Export PRODUCTION_STATISTICS; periodType=" + Objects.requireNonNullElse(f.getPeriodType(), "-")
                + "; period=" + f.getFrom() + ".." + f.getTo()
                + "; comparisonType=" + Objects.requireNonNullElse(f.getComparisonType(), "-")
                + "; comparison=" + f.getCompareFrom() + ".." + f.getCompareTo()
                + "; stageId=" + Objects.requireNonNullElse(f.getStageId(), ALL)
                + "; employeeId=" + Objects.requireNonNullElse(f.getEmployeeId(), ALL)
                + "; rows=" + details.size();
        authEventRepository.save(AuthEvent.builder().userId(SecurityUtils.getCurrentUserId().orElse(null))
                .eventType(AuthEventType.EXPORT).detail(detail).build());
        return file;
    }

    /** One Summary row: 4 cells per figure of SUMMARY_FIGURES; output is always in lenses, batches have their own figure. */
    private List<Object> summaryRow(String code, String name, String stageCode, String stageName, String unit,
            ProductionStatisticsResponse.Figures current, ProductionStatisticsResponse.Figures previous) {
        List<Object> row = new ArrayList<>(java.util.Arrays.asList(code, name, stageCode, stageName, unit));
        addCount(row, current.lenses(), previous.lenses());
        addCount(row, current.original(), previous.original());
        addCount(row, current.rework(), previous.rework());
        addCount(row, current.remakes(), previous.remakes());
        addCount(row, current.batches(), previous.batches());
        addCount(row, current.ngQty(), previous.ngQty());
        addCount(row, current.attributedDefects(), previous.attributedDefects());
        // Defect rate (chốt 17/11, as on AC-13): NG / (lenses of FINISHED non-Remake executions + NG).
        addRate(row, rate(current.ngQty(), current.finishedLenses() + current.ngQty()),
                rate(previous.ngQty(), previous.finishedLenses() + previous.ngQty()));
        addRate(row, rate(current.qcPassedFirst(), current.qcInspected()), rate(previous.qcPassedFirst(), previous.qcInspected()));
        addRate(row, rate(current.actualMinutes(), current.standardMinutes()), rate(previous.actualMinutes(), previous.standardMinutes()));
        addCount(row, current.fastScans(), previous.fastScans());
        return row;
    }

    /** Count: difference and % change; "New" when the comparison is 0 and the period is not (AC-13, GBR-AC-12). */
    private void addCount(List<Object> row, long current, long previous) {
        Object change;
        if (current == 0 && previous == 0) change = null;
        else if (previous == 0) change = "New";
        else change = BigDecimal.valueOf(current - previous).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(Math.abs(previous)), 1, java.math.RoundingMode.HALF_UP);
        row.addAll(java.util.Arrays.asList(current, previous, current - previous, change));
    }

    /** Rate in %: difference in points, no % change (as on the AC-13 screen); empty when there is nothing to compute from. */
    private void addRate(List<Object> row, BigDecimal current, BigDecimal previous) {
        BigDecimal difference = current == null || previous == null ? null : current.subtract(previous);
        row.addAll(java.util.Arrays.asList(current, previous, difference, null));
    }

    /** numerator / denominator × 100 to 1 decimal (defect rate, first-pass yield, time against standard), null without a denominator. */
    private BigDecimal rate(long numerator, long denominator) {
        if (denominator <= 0) return null;
        return BigDecimal.valueOf(numerator).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 1, java.math.RoundingMode.HALF_UP);
    }

    private ProductionStatisticsResponse.EmployeeRow employee(Long id,List<Map<String,Object>> current,List<Map<String,Object>> previous,
            List<Map<String,Object>> currentDefects,List<Map<String,Object>> previousDefects){
        Map<Long,List<Map<String,Object>>> cs=groupStage(current),ps=groupStage(previous);
        Map<Long,List<Map<String,Object>>> cd=groupStage(currentDefects),pd=groupStage(previousDefects);
        Set<Long> stages=union(cs,ps,cd,pd);
        List<ProductionStatisticsResponse.StageRow> stageRows=stages.stream().map(stageId->{
            var sample=first(cs.get(stageId),ps.get(stageId),cd.get(stageId),pd.get(stageId));
            return new ProductionStatisticsResponse.StageRow(stage(sample),bool(sample,"is_batch")?"BATCH":"LENS",
                    figures(cs.getOrDefault(stageId,List.of()),cd.getOrDefault(stageId,List.of()),0),
                    figures(ps.getOrDefault(stageId,List.of()),pd.getOrDefault(stageId,List.of()),0));})
                .sorted(Comparator.comparing(row->row.stage().seqNo())).toList();
        Map<String,Object> sample=first(current,previous,currentDefects,previousDefects);
        return new ProductionStatisticsResponse.EmployeeRow(id,text(sample,"employee_code"),text(sample,"full_name"),
                figures(current,currentDefects,0),figures(previous,previousDefects,0),stageRows);
    }

    @SafeVarargs
    private static Set<Long> union(Map<Long,List<Map<String,Object>>>... groups) {
        Set<Long> keys = new LinkedHashSet<>();
        for (var group : groups) keys.addAll(group.keySet());
        return keys;
    }

    /** First row of the first list that has one: the names of an employee or stage. */
    @SafeVarargs
    private static Map<String,Object> first(List<Map<String,Object>>... lists) {
        for (var rows : lists) if (rows != null && !rows.isEmpty()) return rows.get(0);
        throw new IllegalArgumentException("No row to name");
    }

    /** Shared figures from WorkerOutputRules, plus the Accountant figures: batches, actual / standard minutes. */
    private ProductionStatisticsResponse.Figures figures(List<Map<String,Object>> rows,List<Map<String,Object>> defectRows,long produced){
        var shared=WorkerOutputRules.Shared.of(rows,defectRows);
        long actual=0,standard=0;java.util.Set<String> batchCodes=new java.util.HashSet<>();
        for(var row:rows){
            if(!WorkerOutputRules.finished(row))continue;
            int qty=WorkerOutputRules.lenses(row);
            if(bool(row,"is_batch")){String code=text(row,"batch_code");if(code!=null)batchCodes.add(code);}
            LocalDateTime start=dateTime(row,"started_at"),end=dateTime(row,"completed_at");
            if(start!=null&&end!=null)actual+=Math.max(0,Duration.between(start,end).toMinutes());
            int std=intValue(row,"standard_minutes");standard+=(long)std*(bool(row,"is_batch")?1:Math.max(1,qty));
        }
        return new ProductionStatisticsResponse.Figures(shared.output(),batchCodes.size(),shared.original(),shared.rework(),
                shared.remake(),0,0,actual,standard,shared.fastFinishes(),shared.ngQty(),shared.attributedDefects(),
                shared.original()+shared.rework(),produced);
    }

    private ProductionStatisticsResponse.Figures withQc(ProductionStatisticsResponse.Figures figures,
            Map<String,Object> qc) {
        return new ProductionStatisticsResponse.Figures(figures.lenses(), figures.batches(), figures.original(),
                figures.rework(), figures.remakes(), longValue(qc,"inspected"), longValue(qc,"passed_first"),
                figures.actualMinutes(), figures.standardMinutes(), figures.fastScans(), figures.ngQty(),
                figures.attributedDefects(), figures.finishedLenses(), figures.produced());
    }

    private List<ProductionStatisticsResponse.QcInspectorRow> qcInspectors(List<Map<String,Object>> current,List<Map<String,Object>> previous){
        Map<Long,List<Map<String,Object>>> c=group(current,"employee_id"),p=group(previous,"employee_id");List<Long> ids=new ArrayList<>(c.keySet());p.keySet().stream().filter(id->!ids.contains(id)).forEach(ids::add);return ids.stream().map(id->{var sample=!c.getOrDefault(id,List.of()).isEmpty()?c.get(id).get(0):p.get(id).get(0);return new ProductionStatisticsResponse.QcInspectorRow(id,text(sample,"employee_code"),text(sample,"full_name"),qc(c.getOrDefault(id,List.of())),qc(p.getOrDefault(id,List.of())));}).toList();
    }
    private ProductionStatisticsResponse.QcFigures qc(List<Map<String,Object>> rows){long q1=0,q2=0,pass=0,fail=0;for(var r:rows){long n=longValue(r,"count");if("QC1".equals(text(r,"checkpoint")))q1+=n;else q2+=n;if("PASS".equals(text(r,"result")))pass+=n;else fail+=n;}return new ProductionStatisticsResponse.QcFigures(q1,q2,pass,fail);}
    private ProductionStatisticsResponse.SourceRow source(Map<String,Object> r){LocalDateTime start=dateTime(r,"started_at"),end=dateTime(r,"completed_at");long mins=start!=null&&end!=null?Duration.between(start,end).toMinutes():0;return new ProductionStatisticsResponse.SourceRow(longValue(r,"id"),text(r,"job_no"),text(r,"order_code"),stage(r),text(r,"full_name"),start,end,WorkerOutputRules.lenses(r),text(r,"batch_code"),text(r,"qc_result"),text(r,"status"),intValue(r,"ng_qty"),WorkerOutputRules.group(r)==OutputGroup.REMAKE,WorkerOutputRules.fast(r),mins,integerNullable(r,"standard_minutes"),WorkerOutputRules.group(r).name());}
    private ProductionStatisticsResponse.StageRef stage(Map<String,Object> r){return new ProductionStatisticsResponse.StageRef(longValue(r,"stage_id"),"STAGE_"+intValue(r,"stage_no"),text(r,"stage_name"),intValue(r,"stage_no"));}
    /** Records behind a figure, by the same rules as the figure itself (WorkerOutputRules). */
    private boolean sourceMatches(Map<String,Object> r,String metric){boolean finished=WorkerOutputRules.finished(r);return switch(metric.toLowerCase()){
        case "original"->finished&&WorkerOutputRules.group(r)==OutputGroup.ORIGINAL;case "rework"->finished&&WorkerOutputRules.group(r)==OutputGroup.REWORK;
        case "remakes"->finished&&WorkerOutputRules.group(r)==OutputGroup.REMAKE;case "fast"->WorkerOutputRules.fast(r);case "ng"->intValue(r,"ng_qty")>0;
        default->finished;};}
    private Map<Long,List<Map<String,Object>>> groupEmployee(List<Map<String,Object>> rows){return rows.stream().filter(r->r.get("worker_id")!=null).collect(Collectors.groupingBy(r->longValue(r,"worker_id"),LinkedHashMap::new,Collectors.toList()));}
    private Map<Long,List<Map<String,Object>>> groupStage(List<Map<String,Object>> rows){return rows.stream().filter(r->r.get("stage_id")!=null).collect(Collectors.groupingBy(r->longValue(r,"stage_id"),LinkedHashMap::new,Collectors.toList()));}
    private Map<Long,List<Map<String,Object>>> group(List<Map<String,Object>> rows,String key){return rows.stream().collect(Collectors.groupingBy(r->longValue(r,key),LinkedHashMap::new,Collectors.toList()));}
    private String text(Map<String,Object> r,String k){return WorkerOutputRules.text(r,k);}
    private long longValue(Map<String,Object> r,String k){return WorkerOutputRules.longValue(r,k);}
    private int intValue(Map<String,Object> r,String k){return WorkerOutputRules.intValue(r,k);}
    private Integer integerNullable(Map<String,Object> r,String k){Object v=r.get(k);return v instanceof Number n?n.intValue():null;}
    private boolean bool(Map<String,Object> r,String k){return WorkerOutputRules.bool(r,k);}
    private LocalDateTime dateTime(Map<String,Object> r,String k){return WorkerOutputRules.dateTime(r,k);}
}
