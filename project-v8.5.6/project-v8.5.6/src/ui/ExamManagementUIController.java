package ui;

import controller.ExamController;
import dao.CertificateTypeDAO;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import model.CertificateType;
import model.Exam;
import util.DBConnection;

import java.time.LocalDate;

public class ExamManagementUIController {

    @FXML
    private TableView<Exam> tblExams;
    @FXML
    private TableColumn<Exam, Integer> colID;
    @FXML
    private TableColumn<Exam, String> colCode, colName, colCertType, colStatus;
    @FXML
    private TableColumn<Exam, LocalDate> colExamDate, colDeadline;
    @FXML
    private TableColumn<Exam, Double> colFee;

    @FXML
    private TextField txtCode, txtName, txtFee, txtLocation;
    @FXML
    private ComboBox<CertificateType> cbCertType;
    @FXML
    private ComboBox<String> cbStatus;
    @FXML
    private DatePicker dpExamDate, dpDeadline;
    @FXML
    private Label lblMessage;
    @FXML
    private TextField txtSearch;
    @FXML
    private ComboBox<String> cbSearchStatus;

    private final ExamController controller = new ExamController();
    private final ObservableList<Exam> data = FXCollections.observableArrayList();
    private final ObservableList<Exam> allExams = FXCollections.observableArrayList();
    private Exam selectedExam = null;

    @FXML
    public void initialize() {
        colID.setCellValueFactory(new PropertyValueFactory<>("examID"));
          colID.setVisible(false); 
        colCode.setCellValueFactory(new PropertyValueFactory<>("examCode"));
        colName.setCellValueFactory(new PropertyValueFactory<>("examName"));
        colCertType.setCellValueFactory(new PropertyValueFactory<>("certificateTypeName"));
        colExamDate.setCellValueFactory(new PropertyValueFactory<>("examDate"));
        colDeadline.setCellValueFactory(new PropertyValueFactory<>("registrationDeadline"));
        colFee.setCellValueFactory(new PropertyValueFactory<>("examFee"));
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
        tblExams.setItems(data);

        try (java.sql.Connection conn = DBConnection.getConnection()) {
            CertificateTypeDAO certTypeDAO = new CertificateTypeDAO(conn);
            cbCertType.setItems(FXCollections.observableArrayList(certTypeDAO.getAll()));
        } catch (java.sql.SQLException e) {
            showMessage("Database connection error: " + e.getMessage(), true);
            e.printStackTrace();
        }

        // Không cho nhập số âm trong ô Fee (lệ phí thi phải >= 0)
        txtFee.setTextFormatter(new TextFormatter<>(change ->
                change.getControlNewText().matches("\\d*(\\.\\d*)?") ? change : null));

        cbCertType.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(CertificateType item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.getName());
            }
        });
        cbCertType.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(CertificateType item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.getName());
            }
        });

        cbStatus.setItems(FXCollections.observableArrayList("Upcoming", "Open", "Closed", "Completed", "Cancelled"));
        cbStatus.setValue("Open");

        cbSearchStatus.setItems(FXCollections.observableArrayList("All", "Upcoming", "Open", "Closed", "Completed", "Cancelled"));
        cbSearchStatus.setValue("All");

        tblExams.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            selectedExam = newVal;
            if (newVal != null)
                fillForm(newVal);
        });

        loadData();
    }

    private void loadData() {
        allExams.setAll(controller.getAllExams());
        applySearchFilter();
    }

    /** Lọc danh sách kỳ thi theo từ khóa (mã / tên / địa điểm) và trạng thái. */
    private void applySearchFilter() {
        String keyword = txtSearch.getText().toLowerCase().trim();
        String status = cbSearchStatus.getValue();

        ObservableList<Exam> filtered = FXCollections.observableArrayList();
        for (Exam e : allExams) {
            boolean matchKeyword = keyword.isEmpty()
                    || (e.getExamCode() != null && e.getExamCode().toLowerCase().contains(keyword))
                    || (e.getExamName() != null && e.getExamName().toLowerCase().contains(keyword))
                    || (e.getLocation() != null && e.getLocation().toLowerCase().contains(keyword));
            boolean matchStatus = status == null || "All".equals(status)
                    || status.equals(e.getStatus());
            if (matchKeyword && matchStatus)
                filtered.add(e);
        }

        data.setAll(filtered);

        if (!keyword.isEmpty() || (status != null && !"All".equals(status)))
            showMessage(filtered.size() + " exam(s) found.", filtered.isEmpty());
        else
            showMessage("", false);
    }

    @FXML
    private void handleSearch() {
        applySearchFilter();
    }

    @FXML
    private void handleSearchKeyReleased() {
        applySearchFilter();
    }

    @FXML
    private void handleClearSearch() {
        txtSearch.clear();
        cbSearchStatus.setValue("All");
        applySearchFilter();
    }

    private void fillForm(Exam e) {
        txtCode.setText(e.getExamCode());
        txtName.setText(e.getExamName());
        txtFee.setText(String.valueOf(e.getExamFee()));
        txtLocation.setText(e.getLocation());
        dpExamDate.setValue(e.getExamDate());
        dpDeadline.setValue(e.getRegistrationDeadline());
        cbStatus.setValue(e.getStatus());

        for (CertificateType ct : cbCertType.getItems()) {
            if (ct.getCertificateTypeID() == e.getCertificateTypeID()) {
                cbCertType.setValue(ct);
                break;
            }
        }
    }

    private Exam buildFromForm(int id) {
        Exam e = new Exam();
        e.setExamID(id);
        e.setExamCode(txtCode.getText().trim());
        e.setExamName(txtName.getText().trim());
        e.setLocation(txtLocation.getText().trim());
        e.setExamDate(dpExamDate.getValue());
        e.setRegistrationDeadline(dpDeadline.getValue());
        e.setStatus(cbStatus.getValue());

        CertificateType ct = cbCertType.getValue();
        e.setCertificateTypeID(ct != null ? ct.getCertificateTypeID() : 0);

        try {
            e.setExamFee(Double.parseDouble(txtFee.getText().trim()));
        } catch (NumberFormatException ex) {
            e.setExamFee(-1);
        }
        return e;
    }

    @FXML
    private void handleAdd() {
        if (cbCertType.getValue() == null) {
            showMessage("Error: Please select a certificate type.", true);
            return;
        }
        String res = controller.saveExam(buildFromForm(0));
        boolean err = res.toLowerCase().startsWith("error");
        showMessage(res, err);
        if (!err) {
            loadData();
            handleClear();
        }
    }

    @FXML
    private void handleUpdate() {
        if (selectedExam == null) {
            showMessage("Error: Select an exam from the table to update.", true);
            return;
        }
        if (cbCertType.getValue() == null) {
            showMessage("Error: Please select a certificate type.", true);
            return;
        }
        String res = controller.saveExam(buildFromForm(selectedExam.getExamID()));
        boolean err = res.toLowerCase().startsWith("error");
        showMessage(res, err);
        if (!err)
            loadData();
    }

    @FXML
    private void handleDelete() {
        if (selectedExam == null) {
            showMessage("Error: Select an exam to delete.", true);
            return;
        }
        String res = controller.deleteExam(selectedExam.getExamID());
        boolean err = res.toLowerCase().startsWith("error");
        showMessage(res, err);
        if (!err) {
            loadData();
            handleClear();
        }
    }

    /** Hủy kỳ thi đang chọn (đặt trạng thái Cancelled). */
    @FXML
    private void handleCancelExam() {
        if (selectedExam == null) {
            showMessage("Error: Select an exam from the table to cancel.", true);
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Cancel exam '" + selectedExam.getExamName() + "'? This cannot be undone.",
                ButtonType.YES, ButtonType.NO);
        confirm.setHeaderText("Confirm exam cancellation");
        confirm.showAndWait();
        if (confirm.getResult() != ButtonType.YES)
            return;

        String res = controller.cancelExam(selectedExam.getExamID());
        boolean err = res.toLowerCase().startsWith("error");
        showMessage(res, err);
        if (!err)
            loadData();
    }

    @FXML
    private void handleClear() {
        selectedExam = null;
        tblExams.getSelectionModel().clearSelection();
        txtCode.clear();
        txtName.clear();
        txtFee.clear();
        txtLocation.clear();
        dpExamDate.setValue(null);
        dpDeadline.setValue(null);
        cbCertType.setValue(null);
        cbStatus.setValue("Open");
        lblMessage.setText("");
    }

    private void showMessage(String msg, boolean isError) {
        lblMessage.setText(msg);
        lblMessage.setStyle(isError ? "-fx-text-fill: #c0392b;" : "-fx-text-fill: #27ae60;");
    }
}