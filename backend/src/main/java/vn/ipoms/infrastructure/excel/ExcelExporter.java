package vn.ipoms.infrastructure.excel;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
public class ExcelExporter {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /** Builds a single-sheet .xlsx with a bold header row; returns the file bytes. */
    public byte[] export(String sheetName, List<String> headers, List<List<Object>> rows) {
        return export(List.of(new WorkbookSheet(sheetName, headers, rows)));
    }

    /** Builds a workbook with one or more data sheets. */
    public byte[] export(List<WorkbookSheet> sheets) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle headerStyle = workbook.createCellStyle();
            Font bold = workbook.createFont();
            bold.setBold(true);
            headerStyle.setFont(bold);
            for (WorkbookSheet data : sheets) {
                Sheet sheet = workbook.createSheet(data.name());
                Row headerRow = sheet.createRow(0);
                for (int i = 0; i < data.headers().size(); i++) {
                    Cell cell = headerRow.createCell(i);
                    cell.setCellValue(data.headers().get(i));
                    cell.setCellStyle(headerStyle);
                }
                for (int r = 0; r < data.rows().size(); r++) {
                    Row row = sheet.createRow(r + 1);
                    List<Object> values = data.rows().get(r);
                    for (int c = 0; c < values.size(); c++) {
                        setValue(row.createCell(c), values.get(c));
                    }
                }
                for (int i = 0; i < data.headers().size(); i++) {
                    sheet.autoSizeColumn(i);
                }
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new AppException(ErrorCode.EXCEL_PROCESSING_ERROR, e);
        }
    }

    public record WorkbookSheet(String name, List<String> headers, List<List<Object>> rows) { }

    private void setValue(Cell cell, Object value) {
        switch (value) {
            case null -> cell.setBlank();
            case Number n when n instanceof BigDecimal bd -> cell.setCellValue(bd.doubleValue());
            case Number n -> cell.setCellValue(n.doubleValue());
            case Boolean b -> cell.setCellValue(b);
            case LocalDate d -> cell.setCellValue(d.format(DATE_FORMAT));
            case LocalDateTime dt -> cell.setCellValue(dt.format(DATE_TIME_FORMAT));
            default -> cell.setCellValue(value.toString());
        }
    }
}
