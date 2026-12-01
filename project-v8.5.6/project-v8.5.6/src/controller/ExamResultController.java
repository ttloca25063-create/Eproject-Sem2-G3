package controller;

import model.ExamResult;
import model.ExamResultDetail;
import service.ExamResultService;

import java.util.List;

public class ExamResultController {
    private final ExamResultService service = new ExamResultService();

    public List<ExamResult> getResultsByExam(int examID) {
        return service.getResultsByExam(examID);
    }

    public List<ExamResultDetail> getSkillDetails(int examID, int resultID) {
        return service.getSkillDetails(examID, resultID);
    }

    public String saveScore(int examID, ExamResult result, List<ExamResultDetail> details, String note) {
        return service.saveScore(examID, result, details, note);
    }

    public String addScore(int examID, ExamResult result, List<ExamResultDetail> details, String note) {
        return service.addScore(examID, result, details, note);
    }

    public String updateScore(int examID, ExamResult result, List<ExamResultDetail> details, String note) {
        return service.updateScore(examID, result, details, note);
    }

    public String deleteScore(int registrationID) {
        return service.deleteScore(registrationID);
    }

    // ================= STUDENT (Use Case 16) =================

    public List<ExamResult> getMyResults(int studentID) {
        return service.getMyResults(studentID);
    }

    public List<ExamResultDetail> getMyResultDetails(int examID, int resultID) {
        return service.getMyResultDetails(examID, resultID);
    }
}