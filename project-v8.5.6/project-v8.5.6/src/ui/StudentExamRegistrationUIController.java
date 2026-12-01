package ui;

import controller.ExamRegistrationController;
import dao.ExamDAO;
import dao.StudentDAO;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import model.Exam;
import model.ExamRegistration;
import model.User;
import util.SessionManager;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Use Case 15: Register for Exam (Student only).
 * Sinh viên nội bộ chỉ đăng ký thi cho CHÍNH MÌNH - không thấy danh sách
 * thí sinh của kỳ thi hay bất kỳ chức năng quản lý nào của Staff.
 */
public class StudentExamRegistrationUIController {

    @FXML private ComboBox<Exam> cbExam;
    @FXML private Label lblFee, lblMessage, lblStudentInfo;
    @FXML private TableView<ExamRegistrationDisplay> tblMyRegs;
    @FXML private TableColumn<ExamRegistration, String> colExam, colExamDate, colType, colFee, colPaid, colRegDate, colStatus;

    private final ExamRegistrationController controller = new ExamRegistrationController();
    private final ExamDAO examDAO = new ExamDAO();
    private final StudentDAO studentDAO = new StudentDAO();
    /** Danh sách hiển thị thật của bảng. */
    private final ObservableList<ExamRegistrationDisplay> displayList = FXCollections.observableArrayList();

    private int studentID = -1;
    private String studentCode = null;
    /** Map ExamID -> Exam để hiển thị tên kỳ thi trong bảng đăng ký. */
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
            disableAll();
            return;
        }

        Integer sid = controller.findStudentIDByUserID(user.getUserID());
        if (sid == null) {
            showMessage("Error: No student profile is linked to this account.", true);
            disableAll();
            return;
        }
        studentID = sid;
        studentCode = studentDAO.getStudentCodeByID(studentID);

        String fullName = user.getFullName() != null ? user.getFullName() : "";
        lblStudentInfo.setText("Student: " + fullName + " (" + (studentCode != null ? studentCode : "N/A") + ")");

        // ComboBox chỉ chứa các kỳ thi còn mở đăng ký
        cbExam.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(Exam item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null
                        : item.getExamCode() + " - " + item.getExamName()
                          + (item.getRegistrationDeadline() != null
                             ? " (deadline: " + item.getRegistrationDeadline() + ")" : ""));
            }
        });
        cbExam.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(Exam item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null
                        : item.getExamCode() + " - " + item.getExamName()
                          + (item.getRegistrationDeadline() != null
                             ? " (deadline: " + item.getRegistrationDeadline() + ")" : ""));
            }
        });
        cbExam.valueProperty().addListener((obs, o, exam) -> updateFeeLabel(exam));

        // Nạp danh sách kỳ thi mới nhất (bao gồm kỳ thi Staff vừa tạo)
        refreshExamList();

        // Cấu hình bảng đăng ký của chính mình
        colExam.setCellValueFactory(new PropertyValueFactory<>("examLabel"));
        colExamDate.setCellValueFactory(new PropertyValueFactory<>("examDateLabel"));
        colType.setCellValueFactory(new PropertyValueFactory<>("candidateType"));
        colFee.setCellValueFactory(new PropertyValueFactory<>("feeLabel"));
        colPaid.setCellValueFactory(new PropertyValueFactory<>("paidStatus"));
        colRegDate.setCellValueFactory(new PropertyValueFactory<>("registrationDateLabel"));
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
        tblMyRegs.setItems(displayList);

        loadMyRegistrations();
        updateFeeLabel(null);
    }

    /** Nạp danh sách kỳ thi mới nhất từ DB — luôn đồng bộ với kỳ thi Staff vừa tạo. */
    private void refreshExamList() {
        List<Exam> openExams = controller.getOpenExams();
        examMap.clear();
        for (Exam e : openExams) examMap.put(e.getExamID(), e);
        cbExam.setItems(FXCollections.observableArrayList(openExams));
        cbExam.setValue(null);
    }

    private void updateFeeLabel(Exam exam) {
        if (exam == null) lblFee.setText("Fee: select an exam first");
        else lblFee.setText(String.format("Fee: $%,.0f -> $0 (Fee Exempt for internal students)",
                exam.getExamFee()));
    }

    /** Nạp danh sách đăng ký của chính sinh viên (kèm nhãn kỳ thi cho dễ đọc). */
    private void loadMyRegistrations() {
        if (studentID < 0) return;
        List<ExamRegistration> regs = controller.getMyRegistrations(studentID);
        displayList.clear();
        for (ExamRegistration r : regs) {
            Exam e = examMap.get(r.getExamID());
            if (e == null) {
                // Kỳ thi có thể đã đóng/hoàn thành — vẫn tra đầy đủ thông tin để hiển thị
                e = examDAO.getById(r.getExamID());
                if (e != null) examMap.put(e.getExamID(), e);
            }
            displayList.add(new ExamRegistrationDisplay(r, e));
        }
        tblMyRegs.setItems(displayList);
    }

    @FXML
    private void handleRegister() {
        if (studentID < 0) { showMessage("Error: Student profile not available.", true); return; }
        Exam exam = cbExam.getValue();
        if (exam == null) { showMessage("Please select an exam to register.", true); return; }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Register yourself for exam '" + exam.getExamCode() + " - " + exam.getExamName() + "'?",
                ButtonType.YES, ButtonType.NO);
        confirm.setHeaderText("Confirm exam registration");
        confirm.showAndWait();
        if (confirm.getResult() != ButtonType.YES) return;

        String result = controller.registerSelf(exam.getExamID(), studentID);
        boolean err = result.toLowerCase().startsWith("error");
        showMessage(result, err);
        if (!err) loadMyRegistrations();
    }

    @FXML
    private void handleCancel() {
        if (studentID < 0) { showMessage("Error: Student profile not available.", true); return; }
        ExamRegistrationDisplay selDisp = tblMyRegs.getSelectionModel().getSelectedItem();
        ExamRegistration sel = selDisp != null ? selDisp.getRegistration() : null;
        if (sel == null) { showMessage("Select a registration in the table to cancel.", true); return; }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Cancel this exam registration? This cannot be undone.",
                ButtonType.YES, ButtonType.NO);
        confirm.setHeaderText("Confirm cancellation");
        confirm.showAndWait();
        if (confirm.getResult() != ButtonType.YES) return;

        String result = controller.cancelMyRegistration(sel.getRegistrationID(), studentID);
        boolean err = result.toLowerCase().startsWith("error");
        showMessage(result, err);
        if (!err) loadMyRegistrations();
    }

    @FXML
    private void handleRefresh() {
        refreshExamList();
        showMessage("Exam list refreshed. " + cbExam.getItems().size() + " open exam(s).", false);
    }

    @FXML
    private void handleRefreshList() {
        loadMyRegistrations();
        showMessage("", false);
    }

    private void disableAll() {
        cbExam.setDisable(true);
        tblMyRegs.setDisable(true);
    }

    private void showMessage(String msg, boolean isError) {
        lblMessage.setText(msg);
        lblMessage.setStyle(isError
                ? "-fx-text-fill: #c0392b; -fx-font-weight: bold;"
                : "-fx-text-fill: #27ae60; -fx-font-weight: bold;");
    }

    /** Wrapper hiển thị 1 dòng đăng ký kèm nhãn kỳ thi/ngày thi cho TableView. */
    public static class ExamRegistrationDisplay {
        private final ExamRegistration reg;
        private final Exam exam;

        public ExamRegistrationDisplay(ExamRegistration reg, Exam exam) {
            this.reg = reg;
            this.exam = exam;
        }

        public ExamRegistration getRegistration() { return reg; }
        public String getExamLabel() {
            return exam != null ? exam.getExamCode() + " - " + exam.getExamName() : "Exam #" + reg.getExamID();
        }
        public String getExamDateLabel() {
            return exam != null && exam.getExamDate() != null ? exam.getExamDate().toString() : "N/A";
        }
        public String getCandidateType() { return reg.getCandidateType(); }
        public String getFeeLabel() {
            return reg.isFeeExempt() || reg.getExamFee() == 0 ? "$0 (Exempt)" : String.format("$%,.0f", reg.getExamFee());
        }
        public String getPaidStatus() { return reg.getPaidStatus(); }
        public String getRegistrationDateLabel() {
            return reg.getRegistrationDate() != null ? reg.getRegistrationDate().toString() : "N/A";
        }
        public String getStatus() { return reg.getStatus(); }
    }
}
