package ui;

import controller.ExamRegistrationController;
import dao.ExamDAO;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import model.Exam;
import model.ExamRegistration;

// Thêm 2 import cho bộ lọc
import javafx.scene.control.TextFormatter;
import java.util.function.UnaryOperator;

public class ExamRegistrationUIController {

    @FXML private ComboBox<Exam> cbExam;
    @FXML private RadioButton rbInternal, rbExternal;
    @FXML private TextField txtStudentCode, txtFullName, txtIdNumber, txtPhone, txtEmail;
    @FXML private DatePicker dpDob;
    @FXML private Label lblStudentCode, lblFullName, lblIdNumber, lblDob, lblPhone, lblEmail, lblFee, lblMessage;
    @FXML private TextField txtSearch;
    @FXML private TextField txtExamSearch; // tìm kiếm kỳ thi
    @FXML private Label lblExamSearchResult; // hiển thị kết quả tìm kiếm kỳ thi
    @FXML private ComboBox<String> cbSearchPaid;
    @FXML private TableView<ExamRegistration> tblRegistrations;
    @FXML private TableColumn<ExamRegistration, Integer> colRegID;
    @FXML private TableColumn<ExamRegistration, String> colName, colType, colPaid;
    @FXML private TableColumn<ExamRegistration, Double> colFee;

    private final ExamRegistrationController controller = new ExamRegistrationController();
    private final ExamDAO examDAO = new ExamDAO();
    private final ObservableList<ExamRegistration> data = FXCollections.observableArrayList();
    private final ObservableList<ExamRegistration> allRegs = FXCollections.observableArrayList();
    /** Danh sách đầy đủ các kỳ thi để lọc cho ComboBox kỳ thi. */
    private final ObservableList<Exam> allExams = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        // 1. Cấu hình TableView
        colRegID.setCellValueFactory(new PropertyValueFactory<>("registrationID"));
               colRegID.setVisible(false); // dòng này để ẩn 
        colName.setCellValueFactory(new PropertyValueFactory<>("fullName"));
        colType.setCellValueFactory(new PropertyValueFactory<>("candidateType"));
        colFee.setCellValueFactory(new PropertyValueFactory<>("examFee"));
        colPaid.setCellValueFactory(new PropertyValueFactory<>("paidStatus"));
        tblRegistrations.setItems(data);

        // Cấu hình bộ lọc danh sách đăng ký
        cbSearchPaid.setItems(FXCollections.observableArrayList("All", "Unpaid", "Paid", "Exempted"));
        cbSearchPaid.setValue("All");

        // 2. THÊM BỘ LỌC CHỈ NHẬP SỐ CHO SĐT VÀ CCCD
        // Bộ lọc cho Số điện thoại (tối đa 10 số)
        UnaryOperator<TextFormatter.Change> phoneFilter = change -> {
            String newText = change.getControlNewText();
            if (newText.matches("\\d{0,10}")) { // Chỉ nhận số từ 0-9, độ dài 0-10
                return change;
            }
            return null; // Từ chối nếu nhập chữ hoặc quá 10 số
        };
        txtPhone.setTextFormatter(new TextFormatter<>(phoneFilter));

        // Bộ lọc cho CCCD/CMND (tối đa 12 số)
        UnaryOperator<TextFormatter.Change> idFilter = change -> {
            String newText = change.getControlNewText();
            if (newText.matches("\\d{0,12}")) { // Chỉ nhận số từ 0-9, độ dài 0-12
                return change;
            }
            return null;
        };
        txtIdNumber.setTextFormatter(new TextFormatter<>(idFilter));

        // 3. Cấu hình ComboBox Kỳ thi — lấy danh sách từ Quản lý kỳ thi (ExamDAO.findAll)
        allExams.setAll(examDAO.findAll());
        cbExam.setItems(allExams);
        cbExam.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(Exam item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null
                        : item.getExamCode() + " - " + item.getExamName() + " [" + item.getStatus() + "]");
            }
        });
        cbExam.setButtonCell(new ListCell<>() {
            @Override protected void updateItem(Exam item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null
                        : item.getExamCode() + " - " + item.getExamName() + " [" + item.getStatus() + "]");
            }
        });

        // 4. Gắn sự kiện lắng nghe
        rbInternal.selectedProperty().addListener((obs, o, v) -> toggleType(v));
        cbExam.valueProperty().addListener((obs, o, exam) -> {
            updateFeeLabel(exam);
            if (exam != null) loadRegistrations(exam.getExamID()); else data.clear();
        });
        // Click 1 dòng trong bảng -> nạp thông tin vào form để sửa
        tblRegistrations.getSelectionModel().selectedItemProperty().addListener((obs, o, reg) -> {
            if (reg != null && "External".equals(reg.getCandidateType()))
                fillFormFromRegistration(reg);
        });

        // Khởi tạo trạng thái mặc định
        toggleType(true);

        // Lọc danh sách kỳ thi khi gõ vào ô tìm kiếm kỳ thi
        txtExamSearch.textProperty().addListener((obs, o, v) -> applyExamFilter());
    }

    /** Lọc danh sách kỳ thi trong ComboBox theo mã / tên / trạng thái. */
    private void applyExamFilter() {
        String keyword = txtExamSearch != null ? txtExamSearch.getText().toLowerCase().trim() : "";
        ObservableList<Exam> filtered = FXCollections.observableArrayList();
        for (Exam e : allExams) {
            boolean match = keyword.isEmpty()
                    || (e.getExamCode() != null && e.getExamCode().toLowerCase().contains(keyword))
                    || (e.getExamName() != null && e.getExamName().toLowerCase().contains(keyword))
                    || (e.getStatus() != null && e.getStatus().toLowerCase().contains(keyword));
            if (match)
                filtered.add(e);
        }
        Exam selected = cbExam.getValue();
        cbExam.setItems(filtered);
        // Giữ lại kỳ thi đang chọn nếu nó vẫn nằm trong kết quả lọc
        if (selected != null && filtered.contains(selected))
            cbExam.setValue(selected);
        else
            cbExam.setValue(null);

        // Hiển thị kết quả tìm kiếm: có thì báo số lượng, không thì báo "không tìm thấy"
        if (lblExamSearchResult != null) {
            if (keyword.isEmpty()) {
                lblExamSearchResult.setText("");
                lblExamSearchResult.setStyle("");
            } else if (filtered.isEmpty()) {
                lblExamSearchResult.setText("No exam found matching '" + txtExamSearch.getText().trim() + "'.");
                lblExamSearchResult.setStyle("-fx-text-fill: #c0392b; -fx-font-weight: bold;");
            } else {
                lblExamSearchResult.setText(filtered.size() + " exam(s) found.");
                lblExamSearchResult.setStyle("-fx-text-fill: #27ae60; -fx-font-weight: bold;");
            }
        }
    }

    private void toggleType(boolean isInternal) {
        // Internal (học viên) đã đóng học phí: chỉ cần nhập Student ID,
        // các trường còn lại chỉ bắt buộc với thí sinh tự do (External).
        boolean external = !isInternal;
        javafx.scene.Node[] internalOnly = { lblStudentCode, txtStudentCode };
        javafx.scene.Node[] externalOnly = { lblFullName, txtFullName, lblIdNumber, txtIdNumber,
                                             lblDob, dpDob, lblPhone, txtPhone, lblEmail, txtEmail };
        for (javafx.scene.Node n : internalOnly) { n.setVisible(isInternal); n.setManaged(isInternal); }
        for (javafx.scene.Node n : externalOnly) { n.setVisible(external); n.setManaged(external); }
        if (!isInternal) txtStudentCode.clear();
        updateFeeLabel(cbExam.getValue());
    }

    private void updateFeeLabel(Exam exam) {
        if (exam == null) { lblFee.setText("$0"); return; }
        if (rbInternal.isSelected()) lblFee.setText("$0 (Fee Exempt)");
        else lblFee.setText(String.format("$%,.0f", exam.getExamFee()));
    }

    private void loadRegistrations(int examID) {
        allRegs.setAll(controller.getRegistrationList(examID));
        applySearchFilter();
    }

    /** Lọc danh sách đăng ký theo họ tên / CCCD / loại / trạng thái thanh toán. */
    private void applySearchFilter() {
        String keyword = txtSearch != null ? txtSearch.getText().toLowerCase().trim() : "";
        String paid = cbSearchPaid != null ? cbSearchPaid.getValue() : "All";

        ObservableList<ExamRegistration> filtered = FXCollections.observableArrayList();
        for (ExamRegistration r : allRegs) {
            boolean matchKeyword = keyword.isEmpty()
                    || (r.getFullName() != null && r.getFullName().toLowerCase().contains(keyword))
                    || (r.getIdNumber() != null && r.getIdNumber().contains(keyword))
                    || (r.getPhone() != null && r.getPhone().contains(keyword))
                    || (r.getCandidateType() != null && r.getCandidateType().toLowerCase().contains(keyword));
            boolean matchPaid = paid == null || "All".equals(paid) || paid.equals(r.getPaidStatus());
            if (matchKeyword && matchPaid)
                filtered.add(r);
        }
        data.setAll(filtered);
    }

    @FXML
    private void handleSearchKeyReleased() {
        applySearchFilter();
    }

    @FXML
    private void handleClearSearch() {
        txtSearch.clear();
        cbSearchPaid.setValue("All");
        applySearchFilter();
    }

    @FXML
    private void handleRegister() {
        Exam exam = cbExam.getValue();
        if (exam == null) { showMessage("Please select an exam.", true); return; }
        boolean internal = rbInternal.isSelected();
        String result = controller.handleRegister(
                exam.getExamID(),
                internal ? txtStudentCode.getText().trim() : null,
                internal ? txtStudentCode.getText().trim() : txtFullName.getText().trim(), // internal: mã SV thay tên
                internal ? null : dpDob.getValue(),
                internal ? null : txtIdNumber.getText().trim(),
                internal ? null : txtPhone.getText().trim(),
                internal ? null : txtEmail.getText().trim());
        boolean err = result.toLowerCase().startsWith("error");
        showMessage(result, err);
        if (!err) {
            if (internal) lastRegisteredStudentCode = txtStudentCode.getText().trim();
            loadRegistrations(exam.getExamID());
        }
    }

    @FXML
    private void handleConfirmPayment() {
        ExamRegistration sel = tblRegistrations.getSelectionModel().getSelectedItem();
        if (sel == null) { showMessage("Select a row to confirm payment.", true); return; }
        String r = controller.confirmPayment(sel.getRegistrationID());
        showMessage(r, r.toLowerCase().startsWith("error"));
        if (cbExam.getValue() != null) loadRegistrations(cbExam.getValue().getExamID());
    }

    /** Click 1 dòng trong bảng -> nạp thông tin thí sinh tự do vào form để sửa. */
    private void fillFormFromRegistration(ExamRegistration reg) {
        if (reg == null) return;
        txtFullName.setText(reg.getFullName() != null ? reg.getFullName() : "");
        txtIdNumber.setText(reg.getIdNumber() != null ? reg.getIdNumber() : "");
        dpDob.setValue(reg.getDob());
        txtPhone.setText(reg.getPhone() != null ? reg.getPhone() : "");
        txtEmail.setText(reg.getEmail() != null ? reg.getEmail() : "");
        if ("External".equals(reg.getCandidateType())) {
            rbExternal.setSelected(true);
            txtFullName.setDisable(false);
            txtIdNumber.setDisable(false);
            dpDob.setDisable(false);
            txtPhone.setDisable(false);
            txtEmail.setDisable(false);
        } else {
            // Internal: hiển thị mã sinh viên trong ô Student ID
            if (reg.getStudentID() != null) {
                String code = new dao.StudentDAO().getStudentCodeByID(reg.getStudentID());
                txtStudentCode.setText(code != null ? code : String.valueOf(reg.getStudentID()));
            }
            showMessage("This is an internal student. Edit via Manage Students.", true);
        }
    }

    /** Lưu mã sinh viên nội bộ vừa đăng ký thành công để hiển thị lại trong form. */
    private String lastRegisteredStudentCode = null;

    /** Cập nhật thông tin thí sinh tự do đã chọn. */
    @FXML
    private void handleEditRegistration() {
        ExamRegistration sel = tblRegistrations.getSelectionModel().getSelectedItem();
        if (sel == null) {
            showMessage("Error: Select a registration in the table to edit.", true);
            return;
        }
        if (!"External".equals(sel.getCandidateType())) {
            showMessage("Error: Only external candidates can be edited here.", true);
            return;
        }
        String result = controller.updateExternalRegistration(
                sel.getRegistrationID(),
                txtFullName.getText(),
                dpDob.getValue(),
                txtIdNumber.getText(),
                txtPhone.getText(),
                txtEmail.getText());
        boolean err = result.toLowerCase().startsWith("error");
        showMessage(result, err);
        if (!err && cbExam.getValue() != null)
            loadRegistrations(cbExam.getValue().getExamID());
    }

    @FXML
    private void handleClear() {
        txtStudentCode.clear(); txtFullName.clear(); txtIdNumber.clear();
        txtPhone.clear(); txtEmail.clear(); dpDob.setValue(null);
        rbInternal.setSelected(true); lblMessage.setText("");
        toggleType(true);
    }

    private void showMessage(String msg, boolean isError) {
        lblMessage.setText(msg);
        lblMessage.setStyle(isError
                ? "-fx-text-fill: #c0392b; -fx-font-weight: bold;"
                : "-fx-text-fill: #27ae60; -fx-font-weight: bold;");
    }
}