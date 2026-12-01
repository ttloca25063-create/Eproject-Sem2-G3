package controller;

import dao.CertificateReportDAO;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import model.EligibilityRecord;
import util.DBConnection;

import java.io.FileOutputStream;
import java.sql.Connection;
import java.sql.ResultSet;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

public class EligibilityLookupController {
    @FXML private TextField txtKeyword;
    @FXML private Button btnSearch;
    @FXML private Button btnExportXlsx;
    @FXML private TableView<EligibilityRecord> tblResults;
    @FXML private TableColumn<EligibilityRecord, String> colFullName;
    @FXML private TableColumn<EligibilityRecord, String> colStudentCode;
    @FXML private TableColumn<EligibilityRecord, String> colExamName;
    @FXML private TableColumn<EligibilityRecord, String> colAverageScore;
    @FXML private TableColumn<EligibilityRecord, String> colResult;
    @FXML private TableColumn<EligibilityRecord, String> colCertNumber;

    private final ObservableList<EligibilityRecord> recordList = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        colFullName.setCellValueFactory(data -> data.getValue().fullNameProperty());
        colStudentCode.setCellValueFactory(data -> data.getValue().studentCodeProperty());
        colExamName.setCellValueFactory(data -> data.getValue().examNameProperty());
        colAverageScore.setCellValueFactory(data -> data.getValue().averageScoreProperty());
        colResult.setCellValueFactory(data -> data.getValue().resultProperty());
        colCertNumber.setCellValueFactory(data -> data.getValue().certNumberProperty());
        tblResults.setItems(recordList);
    }

    @FXML
    private void handleSearch() {
        String keyword = txtKeyword.getText().trim();
        if (keyword.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Input Required", "Please enter a Student Code, ID Number, or Certificate Number.");
            return;
        }

        recordList.clear();
        try (Connection conn = DBConnection.getConnection()) {
            CertificateReportDAO dao = new CertificateReportDAO(conn);
            try (ResultSet rs = dao.lookupEligibility(keyword)) {
                while (rs.next()) {
                    recordList.add(new EligibilityRecord(
                        rs.getString("fullName"),
                        rs.getString("studentCode"),
                        rs.getString("examName"),
                        rs.getString("averageScore"),
                        rs.getString("result"),
                        rs.getString("certificateNumber")
                    ));
                }
            }
            if (recordList.isEmpty()) {
                showAlert(Alert.AlertType.INFORMATION, "No Results", "No matching candidate or certificate record found.");
            }
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Database Error", e.getMessage());
        }
    }

    @FXML
    private void handleExportXlsx() {
        if (recordList.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Empty Data", "Please search and load records before exporting.");
            return;
        }
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             FileOutputStream out = new FileOutputStream("Eligibility_Report.xlsx")) {
            Sheet sheet = workbook.createSheet("Eligibility Report");

            // Title row above the header information
            Row title = sheet.createRow(0);
            Cell titleCell = title.createCell(0);
            titleCell.setCellValue("List of students eligible for certificate issuance by month/course");
            CellStyle titleStyle = workbook.createCellStyle();
            org.apache.poi.ss.usermodel.Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            titleStyle.setFont(titleFont);
            titleCell.setCellStyle(titleStyle);
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 5));

            // Header row
            Row header = sheet.createRow(1);
            String[] headers = {"Candidate Name", "Student Code", "Exam Name", "Average Score", "Result", "Certificate Number"};
            for (int i = 0; i < headers.length; i++) {
                header.createCell(i).setCellValue(headers[i]);
                sheet.setColumnWidth(i, 20 * 256);
            }

            // Data rows
            int rowIndex = 2;
            for (EligibilityRecord r : recordList) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(r.fullNameProperty().get());
                row.createCell(1).setCellValue(r.studentCodeProperty().get());
                row.createCell(2).setCellValue(r.examNameProperty().get());
                row.createCell(3).setCellValue(r.averageScoreProperty().get());
                row.createCell(4).setCellValue(r.resultProperty().get());
                row.createCell(5).setCellValue(r.certNumberProperty().get());
            }

            workbook.write(out);
            showAlert(Alert.AlertType.INFORMATION, "Export Success", "Report saved to Eligibility_Report.xlsx");
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "Export Error", e.getMessage());
        }
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}