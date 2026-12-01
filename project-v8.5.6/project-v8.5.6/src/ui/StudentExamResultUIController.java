package ui;

import controller.ExamResultController;
import dao.ExamDAO;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import model.Exam;
import model.ExamResult;
import model.User;
import util.SessionManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;


public class StudentExamResultUIController {

    @FXML private TableView<ExamResult> tblMyResults;
    @FXML private TableColumn<ExamResult, String> colExam, colExamDate, colTotal, colStatus, colGraded;
    @FXML private Label lblStudentInfo, lblMessage;
    @FXML private TextField txtSearch;

    private final ExamResultController controller = new ExamResultController();
    private final ExamDAO examDAO = new ExamDAO();
    /** Danh sách gốc (tất cả kết quả của sinh viên). */
    private final ObservableList<ExamResult> allResults = FXCollections.observableArrayList();
    /** Danh sách hiển thị trong bảng (sau khi lọc). */
    private final ObservableList<ExamResult> displayList = FXCollections.observableArrayList();

    private int studentID = -1;
    /** Map ExamID -> Exam để hiển thị tên/mã kỳ thi và ngày thi. */
    private final Map<Integer, Exam> examMap = new HashMap<>();

    @FXML
    public void initialize() {
        User user = SessionManager.getCurrentUser();
        if (user == null) {
            showMessage("Error: No logged-in user.", true);
            return;
        }

        // Chặn role không phải Student (roleID = 3)
        if (user.getRoleID() != 3) {
            showMessage("Error: This screen is for Students only.", true);
            tblMyResults.setDisable(true);
            return;
        }

        dao.ExamRegistrationDAO regDAO = new dao.ExamRegistrationDAO();
        Integer sid = regDAO.findStudentIDByUserID(user.getUserID());
        if (sid == null) {
            showMessage("Error: No student profile is linked to this account.", true);
            tblMyResults.setDisable(true);
            return;
        }
        studentID = sid;

        String fullName = user.getFullName() != null ? user.getFullName() : "";
        String code = new dao.StudentDAO().getStudentCodeByID(studentID);
        lblStudentInfo.setText("Student: " + fullName + " (" + (code != null ? code : "N/A") + ")");

        // Cấu hình bảng - chỉ các cột đọc, không có cột sửa/xóa
        colExam.setCellValueFactory(new PropertyValueFactory<>("examLabel"));
        colExamDate.setCellValueFactory(new PropertyValueFactory<>("examDateLabel"));
        colTotal.setCellValueFactory(new PropertyValueFactory<>("totalScore"));
        colStatus.setCellValueFactory(new PropertyValueFactory<>("resultStatus"));
        colGraded.setCellValueFactory(new PropertyValueFactory<>("gradedDateLabel"));
        tblMyResults.setItems(displayList);

        // Click 1 dòng: chỉ hiển thị chi tiết (không có ô nhập)
        tblMyResults.getSelectionModel().selectedItemProperty().addListener((obs, o, res) -> {
            if (res != null) {
                if (res.getResultID() > 0) {
                    showMessage("Average score: " + String.format("%.2f", res.getTotalScore())
                            + " - Result: " + res.getResultStatus()
                            + (res.getNote() != null && !res.getNote().isEmpty() ? " | Note: " + res.getNote() : ""), false);
                } else {
                    showMessage("This exam has not been graded yet.", false);
                }
            }
        });

        loadMyResults();
    }

    private void loadMyResults() {
        if (studentID < 0) return;
        allResults.setAll(controller.getMyResults(studentID));

        examMap.clear();
        for (Exam e : examDAO.findAll()) examMap.put(e.getExamID(), e);
        // Gắn nhãn kỳ thi/ngày thi lên từng kết quả (dùng setter mới của model)
        for (ExamResult r : allResults) {
            Exam e = examMap.get(r.getExamID());
            r.setExamLabel(e != null ? e.getExamCode() + " - " + e.getExamName() : "Exam #" + r.getExamID());
            r.setExamDateLabel(e != null && e.getExamDate() != null ? e.getExamDate().toString() : "N/A");
            r.setGradedDateLabel(r.getGradedDate() != null ? r.getGradedDate().toString() : "Not graded");
        }

        applySearchFilter();
    }

    /** Lọc kết quả theo mã/tên kỳ thi. */
    private void applySearchFilter() {
        String keyword = txtSearch != null ? txtSearch.getText().toLowerCase().trim() : "";
        displayList.clear();
        for (ExamResult r : allResults) {
            String label = r.getExamLabel() != null ? r.getExamLabel().toLowerCase() : "";
            if (keyword.isEmpty() || label.contains(keyword))
                displayList.add(r);
        }
    }

    @FXML
    private void handleSearchKeyReleased() { applySearchFilter(); }

    @FXML
    private void handleClearSearch() {
        txtSearch.clear();
        applySearchFilter();
    }

    private void showMessage(String msg, boolean isError) {
        lblMessage.setText(msg);
        lblMessage.setStyle(isError
                ? "-fx-text-fill: #c0392b; -fx-font-weight: bold;"
                : "-fx-text-fill: #27ae60; -fx-font-weight: bold;");
    }
}
