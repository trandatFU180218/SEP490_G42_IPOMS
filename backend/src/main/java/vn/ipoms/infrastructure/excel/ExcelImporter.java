package vn.ipoms.infrastructure.excel;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

@Component
public class ExcelImporter {

    private final DataFormatter formatter = new DataFormatter();

    /**
     * Reads the first sheet, skipping the header row, and converts each non-empty row
     * with {@code rowMapper}, which receives the cell values as display strings.
     */
    public <T> List<T> read(InputStream input, Function<List<String>, T> rowMapper) {
        try (Workbook workbook = WorkbookFactory.create(input)) {
            Sheet sheet = workbook.getSheetAt(0);
            List<T> result = new ArrayList<>();
            for (Row row : sheet) {
                if (row.getRowNum() == 0) {
                    continue;
                }
                List<String> values = readRow(row);
                if (values.stream().allMatch(String::isBlank)) {
                    continue;
                }
                result.add(rowMapper.apply(values));
            }
            return result;
        } catch (IOException e) {
            throw new AppException(ErrorCode.EXCEL_PROCESSING_ERROR, e);
        }
    }

    /** Reads the first row exactly as displayed; used to validate a documented import format. */
    public List<String> readHeader(InputStream input) {
        try (Workbook workbook = WorkbookFactory.create(input)) {
            Sheet sheet = workbook.getSheetAt(0);
            Row row = sheet.getRow(0);
            return row == null ? List.of() : readRow(row);
        } catch (IOException e) {
            throw new AppException(ErrorCode.EXCEL_PROCESSING_ERROR, e);
        }
    }

    private List<String> readRow(Row row) {
        List<String> values = new ArrayList<>();
        for (int i = 0; i < row.getLastCellNum(); i++) {
            Cell cell = row.getCell(i, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
            values.add(cell == null ? "" : formatter.formatCellValue(cell).trim());
        }
        return values;
    }
}
