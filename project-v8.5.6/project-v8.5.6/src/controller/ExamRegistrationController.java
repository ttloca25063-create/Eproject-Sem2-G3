package controller;

import model.ExamRegistration;
import model.Exam;
import model.ExamResult;
import model.ExamResultDetail;
import service.ExamRegistrationService;

import java.time.LocalDate;
import java.util.List;

public class ExamRegistrationController {
    private final ExamRegistrationService service = new ExamRegistrationService();

    public String handleRegister(int examID, String studentCode, String fullName,
                                 LocalDate dob, String idNumber, String phone, String email) {
        return service.registerExam(examID, studentCode, fullName, dob, idNumber, phone, email);
    }
    public List<ExamRegistration> getRegistrationList(int examID) {
        return service.getRegistrationsByExam(examID);
    }
    public String confirmPayment(int regID) {
        return service.confirmPayment(regID);
    }

    public String updateExternalRegistration(int regID, String fullName, LocalDate dob,
                                             String idNumber, String phone, String email) {
        return service.updateExternalRegistration(regID, fullName, dob, idNumber, phone, email);
    }

    // ================= STUDENT (Use Case 15) =================

    public Integer findStudentIDByUserID(int userID) {
        return service.findStudentIDByUserID(userID);
    }

    public List<Exam> getOpenExams() {
        return service.getOpenExams();
    }

    public List<ExamRegistration> getMyRegistrations(int studentID) {
        return service.getMyRegistrations(studentID);
    }

    public String registerSelf(int examID, int studentID) {
        return service.registerSelf(examID, studentID);
    }

    public String cancelMyRegistration(int regID, int studentID) {
        return service.cancelMyRegistration(regID, studentID);
    }
}