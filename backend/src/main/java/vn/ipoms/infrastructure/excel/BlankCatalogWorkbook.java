package vn.ipoms.infrastructure.excel;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;

@Component
public class BlankCatalogWorkbook {
    public record Line(int number, List<String> values, boolean hasFormula) {
        public String value(int index) { return values.get(index); }
    }

    public record Rows(List<Line> blanks, List<Line> conversions) { }

    public Rows read(MultipartFile file) {
        try (var input = file.getInputStream(); var workbook = new XSSFWorkbook(input)) {
            return new Rows(readSheet(workbook.getSheet("Blanks"),
                            List.of("Blank code", "Brand", "Index", "Material", "Base", "Dia", "ADD", "Type")),
                    readSheet(workbook.getSheet("Conversion"), List.of("Daisy code", "Blank code")));
        } catch (IOException | IllegalArgumentException e) {
            throw new AppException(ErrorCode.EXCEL_PROCESSING_ERROR, e);
        }
    }

    private List<Line> readSheet(Sheet sheet, List<String> headers) {
        if (sheet == null || sheet.getRow(0) == null) throw new AppException(ErrorCode.EXCEL_PROCESSING_ERROR);
        var format = new DataFormatter(Locale.ROOT);
        Map<String, Integer> columns = new HashMap<>();
        for (var cell : sheet.getRow(0)) {
            String name = header(format.formatCellValue(cell));
            if (name.isEmpty()) continue;
            if (columns.putIfAbsent(name, cell.getColumnIndex()) != null) {
                throw new AppException(ErrorCode.EXCEL_PROCESSING_ERROR);
            }
        }
        if (headers.stream().map(this::header).anyMatch(name -> !columns.containsKey(name))) {
            throw new AppException(ErrorCode.EXCEL_PROCESSING_ERROR);
        }
        List<Line> lines = new ArrayList<>();
        for (Row row : sheet) {
            if (row.getRowNum() == 0) continue;
            List<String> values = new ArrayList<>();
            boolean hasFormula = false;
            for (String name : headers) {
                var cell = row.getCell(columns.get(header(name)));
                hasFormula |= cell != null && cell.getCellType() == CellType.FORMULA;
                values.add(format.formatCellValue(cell).strip());
            }
            if (hasFormula || values.stream().anyMatch(value -> !value.isEmpty())) {
                lines.add(new Line(row.getRowNum() + 1, List.copyOf(values), hasFormula));
            }
        }
        return lines;
    }

    private String header(String name) {
        String normalized = name.strip().toLowerCase(Locale.ROOT);
        return normalized.equals("dia (mm)") ? "dia" : normalized;
    }
}
