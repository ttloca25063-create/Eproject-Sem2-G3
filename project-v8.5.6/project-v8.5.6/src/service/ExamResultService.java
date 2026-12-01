package service;

import dao.ExamDAO;
import dao.ExamRegistrationDAO;
import dao.ExamResultDAO;
import model.Exam;
import model.ExamRegistration;
import model.ExamResult;
import model.ExamResultDetail;

import java.time.LocalDate;
import java.util.List;

public class ExamResultService {
    private final ExamResultDAO resultDAO = new ExamResultDAO();
    private final ExamDAO examDAO = new ExamDAO();
    private final ExamRegistrationDAO regDAO = new ExamRegistrationDAO();
    private static final int MAX_NOTE_LENGTH = 255;

    public List<ExamResult> getResultsByExam(int examID) {
        return resultDAO.findByExamID(examID);
    }

    public List<ExamResultDetail> getSkillDetails(int examID, int resultID) {
        return resultDAO.getSkillDetails(examID, resultID);
    }

    // ================= STUDENT (Use Case 16) =================

    /** Kết quả điểm của chính sinh viên (theo StudentID) - chỉ đọc. */
    public List<ExamResult> getMyResults(int studentID) {
        return resultDAO.findByStudentID(studentID);
    }

    /** Chi tiết điểm từng kỹ năng của một kết quả (chỉ đọc, không cho sửa). */
    public List<ExamResultDetail> getMyResultDetails(int examID, int resultID) {
        return resultDAO.getSkillDetails(examID, resultID);
    }

    public String saveScore(int examID, ExamResult result, List<ExamResultDetail> details, String note) {
        return saveScoreInternal(examID, result, details, note, false);
    }

    /** Thêm mới kết quả điểm (từ chối nếu thí sinh đã có điểm). */
    public String addScore(int examID, ExamResult result, List<ExamResultDetail> details, String note) {
        if (result.getResultID() > 0)
            return "Error: This candidate already has a result. Use Update instead.";
        return saveScoreInternal(examID, result, details, note, false);
    }

    /** Cập nhật kết quả điểm đã tồn tại. */
    public String updateScore(int examID, ExamResult result, List<ExamResultDetail> details, String note) {
        if (result.getResultID() <= 0)
            return "Error: This candidate has no result yet. Use Add instead.";
        return saveScoreInternal(examID, result, details, note, true);
    }

    /** Xóa kết quả điểm đã chấm của thí sinh. */
    public String deleteScore(int registrationID) {
        ExamRegistration reg = regDAO.findById(registrationID);
        if (reg == null) return "Error: Registration not found.";
        // Tra kết quả hiện tại để lấy ResultID
        for (ExamResult r : resultDAO.findByExamID(reg.getExamID())) {
            if (r.getRegistrationID() == registrationID) {
                if (r.getResultID() <= 0)
                    return "Error: This candidate has no result to delete.";
                return resultDAO.deleteResult(r.getResultID())
                        ? "Result deleted successfully for candidate: " + reg.getFullName()
                        : "Error: Could not delete the result.";
            }
        }
        return "Error: This candidate has no result to delete.";
    }

    /** Logic chung cho Add và Update. */
    private String saveScoreInternal(int examID, ExamResult result, List<ExamResultDetail> details, String note, boolean isUpdate) {
        if (result == null) return "Error: No candidate selected.";
        if (details == null || details.isEmpty())
            return "Error: Exam has no skill types configured for grading.";

        // Exam must have already taken place before scores can be entered
        Exam exam = examDAO.getById(examID);
        if (exam == null) return "Error: Exam does not exist.";
        if (exam.getExamDate() != null && exam.getExamDate().isAfter(LocalDate.now()))
            return "Error: Cannot enter scores before the exam date (" + exam.getExamDate() + ").";

        // Điều kiện được thi: External phải đã đóng lệ phí thi, Internal phải miễn phí (đã đóng đủ học phí khi đăng ký)
        if ("Cancelled".equals(exam.getStatus()))
            return "Error: This exam has been cancelled; scores cannot be entered.";
        ExamRegistration reg = regDAO.findById(result.getRegistrationID());
        if (reg == null) return "Error: Registration not found.";
        if (!"Paid".equals(reg.getPaidStatus()) && !"Exempted".equals(reg.getPaidStatus()))
            return "Error: Cannot grade this candidate: exam fee has not been paid (PaidStatus = "
                    + reg.getPaidStatus() + "). Only 'Paid' or 'Exempted' candidates are eligible.";

        // Every skill score must be provided and within 0-100
        double sum = 0;
        for (ExamResultDetail d : details) {
            if (d.getScore() < 0 || d.getScore() > 100)
                return "Error: Score for skill " + d.getSkillName() + " must be between 0 and 100.";
            sum += d.getScore();
        }

        // Calculate average score across all skills
        double avgScore = Math.round((sum / details.size()) * 100.0) / 100.0;
        double passScore = resultDAO.getPassScoreByExamID(examID);

        // Note length constraint
        if (note != null && note.length() > MAX_NOTE_LENGTH)
            return "Error: Note must not exceed " + MAX_NOTE_LENGTH + " characters.";

        result.setTotalScore(avgScore);
        result.setResultStatus(avgScore >= passScore ? "Pass" : "Fail");
        result.setGradedDate(LocalDate.now());
        result.setNote(note);

        boolean ok = resultDAO.saveResultWithDetails(result, details);
        return ok
                ? String.format((isUpdate ? "Result updated" : "Result added") +
                                " successfully! Average: %.2f (Pass: %.2f) -> %s",
                                avgScore, passScore, result.getResultStatus())
                : "Error: Could not save result to database.";
    }
}
