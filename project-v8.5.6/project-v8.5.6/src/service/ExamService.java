package service;

import dao.ExamDAO;
import model.Exam;

import java.time.LocalDate;
import java.util.List;

public class ExamService {
    private final ExamDAO examDAO = new ExamDAO();

    private static final List<String> VALID_STATUSES = List.of("Upcoming", "Open", "Closed", "Completed", "Cancelled");
    private static final double MAX_FEE = 10_000.0;

    public List<Exam> getAllExams() { return examDAO.findAll(); }

    public String saveExam(Exam e) {
        // 1. Exam code: required, format EX-xxx (letters/digits/dash), max 20 chars
        if (e.getExamCode() == null || e.getExamCode().trim().isEmpty())
            return "Error: Exam code must not be empty.";
        String code = e.getExamCode().trim();
        if (code.length() > 20)
            return "Error: Exam code must not exceed 20 characters.";
        if (!code.matches("[A-Za-z0-9\\-]+"))
            return "Error: Exam code may only contain letters, digits and dashes (e.g. EX-2026-01).";

        // 2. Exam name: required, max 150 chars
        if (e.getExamName() == null || e.getExamName().trim().isEmpty())
            return "Error: Exam name must not be empty.";
        if (e.getExamName().trim().length() > 150)
            return "Error: Exam name must not exceed 150 characters.";

        // 3. Certificate type must be selected and exist
        if (e.getCertificateTypeID() <= 0)
            return "Error: Please select a valid certificate type.";

        // 4. Exam date: required, must be today or later for new exams
        if (e.getExamDate() == null)
            return "Error: Exam date must not be empty.";
        if (e.getExamID() == 0 && e.getExamDate().isBefore(LocalDate.now()))
            return "Error: Exam date must not be in the past.";

        // 5. Registration deadline: optional, nhưng nếu có thì phải TRƯỚC ngày thi
        if (e.getRegistrationDeadline() != null
                && !e.getRegistrationDeadline().isBefore(e.getExamDate()))
            return "Error: Registration deadline (" + e.getRegistrationDeadline()
                    + ") must be before the exam date (" + e.getExamDate() + ").";

        // 6. Exam fee: 0 <= fee <= 10,000
        if (e.getExamFee() < 0)
            return "Error: Exam fee must not be negative.";
        if (e.getExamFee() > MAX_FEE)
            return "Error: Exam fee must not exceed " + String.format("%,.0f", MAX_FEE) + " USD.";

        // 7. Location: optional but max 100 chars
        if (e.getLocation() != null && e.getLocation().trim().length() > 100)
            return "Error: Location must not exceed 100 characters.";

        // 8. Status must be one of the allowed values
        if (e.getStatus() == null || !VALID_STATUSES.contains(e.getStatus()))
            return "Error: Invalid exam status.";

        // 9. Duplicate exam code check (different exam with the same code)
        Exam duplicate = findDuplicateCode(code, e.getExamID());
        if (duplicate != null)
            return "Error: Exam code '" + code + "' already exists (ID=" + duplicate.getExamID() + ").";

        // 10. A completed exam cannot be re-opened/edited back to Upcoming/Open
        if (e.getExamID() != 0) {
            Exam old = examDAO.getById(e.getExamID());
            if (old != null && "Completed".equals(old.getStatus()) && !"Completed".equals(e.getStatus()))
                return "Error: A completed exam cannot be changed back to " + e.getStatus() + ".";
        }

        if (e.getExamID() == 0) {
            int id = examDAO.insert(e);
            return id > 0 ? "Exam added successfully! ID=" + id : "Error: Could not add exam.";
        }
        return examDAO.update(e) ? "Updated successfully!" : "Error: Could not update.";
    }

    /** Hủy kỳ thi: đặt trạng thái "Cancelled". Chỉ hủy được kỳ thi chưa hoàn thành. */
    public String cancelExam(int examID) {
        if (examID <= 0)
            return "Error: Invalid exam ID.";

        Exam exam = examDAO.getById(examID);
        if (exam == null)
            return "Error: Exam not found (ID=" + examID + ").";

        String current = exam.getStatus();
        if ("Cancelled".equals(current))
            return "Error: This exam is already cancelled.";
        if ("Completed".equals(current))
            return "Error: Cannot cancel a completed exam.";

        return examDAO.updateStatus(examID, "Cancelled")
                ? "Exam '" + exam.getExamName() + "' has been cancelled."
                : "Error: Could not cancel the exam.";
    }

    public String deleteExam(int examID) {
        if (examID <= 0) return "Error: Invalid exam ID.";

        // Cannot delete an exam that already has results recorded
        if (examDAO.hasResults(examID))
            return "Error: Cannot delete this exam because exam results already exist for it.";

        return examDAO.delete(examID)
                ? "Exam deleted successfully!"
                : "Error: Could not delete (foreign key constraint).";
    }

    private Exam findDuplicateCode(String code, int excludeExamID) {
        for (Exam other : examDAO.findAll()) {
            if (other.getExamCode() != null
                    && other.getExamCode().equalsIgnoreCase(code)
                    && other.getExamID() != excludeExamID)
                return other;
        }
        return null;
    }
}
