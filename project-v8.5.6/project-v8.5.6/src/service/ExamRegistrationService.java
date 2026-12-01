package service;

import dao.ExamDAO;
import dao.ExamRegistrationDAO;
import dao.StudentDAO;
import model.Exam;
import model.ExamRegistration;
import model.Student;

import java.time.LocalDate;
import java.util.List;

public class ExamRegistrationService {
    private final ExamRegistrationDAO regDAO = new ExamRegistrationDAO();
    private final ExamDAO examDAO = new ExamDAO();
    private final StudentDAO studentDAO = new StudentDAO();

    // Không còn ràng buộc tuổi tối thiểu khi đăng ký thi 

    public String registerExam(int examID, String studentCode, String fullName,
                               LocalDate dob, String idNumber, String phone, String email) {
        
        Exam exam = examDAO.getById(examID);
        if (exam == null) return "Error: Exam does not exist.";

        if (exam.getExamDate() != null && !LocalDate.now().isBefore(exam.getExamDate()))
            return "Error: This exam has already taken place; registration is closed.";

        if (exam.getStatus() != null && (exam.getStatus().equals("Closed") || exam.getStatus().equals("Completed")))
            return "Error: This exam is " + exam.getStatus().toLowerCase() + "; registration is not allowed.";

        if (exam.getRegistrationDeadline() != null && LocalDate.now().isAfter(exam.getRegistrationDeadline()))
            return "Error: Registration deadline has passed.";

        // Xử lý logic Học viên (Internal / External)
        String inputData = fullName != null ? fullName.trim() : "";
        String finalFullName = inputData;
        String finalStudentCode = null;
        
        // Ưu tiên tham số studentCode truyền từ UI (chế độ Internal)
        boolean isInternal = studentCode != null && !studentCode.trim().isEmpty();
        String codeToLookup = isInternal ? studentCode.trim() : inputData;
        
        if (isInternal || codeToLookup.matches("(?i)(SV|HS)[-]?\\d+")) {
            Student st = studentDAO.getStudentByCode(codeToLookup);
            if (st == null) return "Error: Student code not found or inactive: " + codeToLookup;
            
            finalStudentCode = codeToLookup; 
            finalFullName = st.getFullName() != null && !st.getFullName().trim().isEmpty()
                    ? st.getFullName() : codeToLookup;
            
            if (dob == null) dob = st.getDateOfBirth();
            if ((phone == null || phone.trim().isEmpty()) && st.getPhone() != null) phone = st.getPhone();
            if ((email == null || email.trim().isEmpty()) && st.getEmail() != null) email = st.getEmail();
            
        } else {
            finalStudentCode = null; 
            finalFullName = inputData;
        }

        // Validate Họ Tên
        if (finalFullName.isEmpty()) return "Error: Full name must not be empty.";
        if (finalFullName.length() < 2 || finalFullName.length() > 100) return "Error: Full name must be between 2 and 100 characters.";
        if (!finalFullName.matches("[\\p{L}\\s'.-]+")) return "Error: Full name may only contain letters, spaces, apostrophes, dots and dashes.";

        // Validate Ngày sinh (không bắt buộc, không ràng buộc tuổi tối thiểu)
        if (dob != null && dob.isAfter(LocalDate.now()))
            return "Error: Date of birth must be in the past.";

        // Số điện thoại: không kiểm tra (đồng bộ với luồng Student - tài khoản nội bộ có thể không có SĐT)

        // Validate Email (Không bắt buộc)
        if (email != null && !email.trim().isEmpty() && !email.trim().matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"))
            return "Error: Email address is not valid.";

        // Validate CMND/CCCD (Không bắt buộc)
        if (idNumber != null && !idNumber.trim().isEmpty() && !idNumber.trim().matches("\\d{9}|\\d{12}"))
            return "Error: ID number must be 9 or 12 digits.";

        // Khởi tạo đối tượng Đăng ký
        ExamRegistration reg = new ExamRegistration();
        reg.setExamID(examID);
        reg.setFullName(finalFullName);
        reg.setDob(dob);
        reg.setIdNumber(idNumber);
        reg.setPhone(phone);
        reg.setEmail(email);
        reg.setRegistrationDate(LocalDate.now());
        reg.setStatus("Registered");

        // Phân loại Phí (Nội bộ / Tự do)
        if (finalStudentCode != null) {
            Integer sid = studentDAO.findStudentIDByCode(finalStudentCode);
            if (sid == null) return "Error: Student ID not found in database.";
            
            reg.setStudentID(sid);
            reg.setCandidateType("Internal");

            // Điều kiện dự thi: sinh viên nội bộ phải đã đóng đủ học phí
            if (studentDAO.hasUnpaidTuition(sid))
                return "Error: Cannot register. This student has not fully paid tuition fees (all enrollments must be 'Paid').";

            reg.setFeeExempt(true);
            reg.setExamFee(0.0);
            reg.setPaidStatus("Exempted");
        } else {
            if (idNumber == null || idNumber.trim().isEmpty()) return "Error: External candidates must provide an ID number.";
            
            reg.setStudentID(null);
            reg.setCandidateType("External");
            reg.setFeeExempt(false);
            reg.setExamFee(exam.getExamFee());
            reg.setPaidStatus("Unpaid");
        }

        // Kiểm tra trùng lặp & Lưu
        if (regDAO.checkDuplicate(examID, reg.getStudentID(), reg.getIdNumber()))
            return "Error: Candidate already registered for this exam.";

        int newID = regDAO.insert(reg);
        if (newID > 0) {
            if ("Internal".equals(reg.getCandidateType()))
                return "Registration successful (Internal - Fee Exempt)! Reg ID: " + newID;
            return "Registration successful! Please pay: " + String.format("%,.0f", reg.getExamFee()) + " USD. Reg ID: " + newID;
        }
        return "Error: Could not save registration.";
    }

    // Hàm cập nhật thông tin cho Thí sinh tự do (External) 
    public String updateExternalRegistration(int regID, String newFullName, LocalDate newDob,
                                             String newIdNumber, String newPhone, String newEmail) {
        ExamRegistration reg = regDAO.findById(regID);
        if (reg == null) return "Error: Registration not found.";

        // Chặn không cho sửa nếu là Học viên nội bộ
        if ("Internal".equals(reg.getCandidateType())) {
            return "Error: Cannot edit internal student here. Please update in Manage Students.";
        }

        // Chặn sửa nếu đăng ký đã bị hủy
        if ("Cancelled".equals(reg.getStatus())) {
            return "Error: Cannot edit a cancelled registration.";
        }

        // Validate và cập nhật Họ tên
        if (newFullName != null) {
            String name = newFullName.trim();
            if (name.isEmpty()) return "Error: Full name must not be empty.";
            if (name.length() < 2 || name.length() > 100)
                return "Error: Full name must be between 2 and 100 characters.";
            if (!name.matches("[\\p{L}\\s'.-]+"))
                return "Error: Full name may only contain letters, spaces, apostrophes, dots and dashes.";
            reg.setFullName(name);
        }

        // Validate và cập nhật Ngày sinh (không ràng buộc tuổi tối thiểu)
        if (newDob != null) {
            if (newDob.isAfter(LocalDate.now()))
                return "Error: Date of birth must be in the past.";
            reg.setDob(newDob);
        }

        // Validate và cập nhật CCCD/CMND (bắt buộc với External)
        if (newIdNumber != null) {
            String idNum = newIdNumber.trim();
            if (idNum.isEmpty())
                return "Error: External candidates must provide an ID number.";
            if (!idNum.matches("\\d{9}|\\d{12}"))
                return "Error: ID number must be 9 or 12 digits.";
            // Kiểm tra trùng CCCD với đăng ký khác trong cùng kỳ thi
            if (regDAO.idNumberExists(reg.getExamID(), idNum, regID))
                return "Error: This ID number is already registered for this exam.";
            reg.setIdNumber(idNum);
        }

        if (newPhone != null) {
            reg.setPhone(newPhone.trim());
        }

        if (newEmail != null) {
            String email = newEmail.trim();
            if (!email.isEmpty() && !email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"))
                return "Error: Email address is not valid.";
            reg.setEmail(email);
        }

        boolean success = regDAO.updateRegistrationInfo(reg);
        return success ? "Success: Registration information updated!" : "Error: Could not update.";
    }

    public List<ExamRegistration> getRegistrationsByExam(int examID) {
        return regDAO.findByExamID(examID);
    }

  
    public Integer findStudentIDByUserID(int userID) {
        return regDAO.findStudentIDByUserID(userID);
    }

    public List<Exam> getOpenExams() {
        return examDAO.getAllOpenExams();
    }

    /** Danh sách đăng ký của chính sinh viên. */
    public List<ExamRegistration> getMyRegistrations(int studentID) {
        return regDAO.findByStudentID(studentID);
    }

    /** Đăng ký thi cho chính sinh viên nội bộ đang đăng nhập. */
    public String registerSelf(int examID, int studentID) {
        Student st = studentDAO.getStudentByCode(
                studentDAO.getStudentCodeByID(studentID));
        if (st == null) return "Error: Student profile not found.";
        String code = st.getStudentCode();
        return registerExam(examID, code, code, null, null, null, null);
    }

    /** Hủy một đăng ký của chính sinh viên (chỉ khi chưa đóng phí/miễn phí và chưa chấm điểm). */
    public String cancelMyRegistration(int regID, int studentID) {
        ExamRegistration reg = regDAO.findById(regID);
        if (reg == null) return "Error: Registration not found.";
        if (reg.getStudentID() == null || reg.getStudentID() != studentID)
            return "Error: You can only cancel your own registration.";
        if ("Cancelled".equals(reg.getStatus()))
            return "Error: This registration is already cancelled.";
        Exam exam = examDAO.getById(reg.getExamID());
        if (exam != null && exam.getExamDate() != null && !LocalDate.now().isBefore(exam.getExamDate()))
            return "Error: Cannot cancel a registration for an exam that has already taken place.";
        return regDAO.cancelRegistration(regID, studentID)
                ? "Registration cancelled successfully."
                : "Error: Could not cancel the registration.";
    }

    public String confirmPayment(int regID) {
        ExamRegistration r = regDAO.findById(regID);
        if (r == null) return "Error: Registration not found.";
        if ("Internal".equals(r.getCandidateType())) return "Error: Internal candidates are fee exempt.";
        if ("Paid".equals(r.getPaidStatus())) return "Error: Already paid.";
        if ("Cancelled".equals(r.getStatus())) return "Error: Cannot confirm payment for a cancelled registration.";
        return regDAO.updatePaymentStatus(regID, "Paid")
                ? "Payment confirmed successfully!"
                : "Error: Could not update payment status.";
    }
}