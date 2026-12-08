package com.edusphere.sms.service;

import com.edusphere.sms.model.Attendance;
import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Exam;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.repository.AttendanceRepository;
import com.edusphere.sms.repository.ClassSectionRepository;
import com.edusphere.sms.util.CsvUtil;
import com.edusphere.sms.util.ExcelExportUtil;
import com.edusphere.sms.util.PdfReportUtil;
import com.lowagie.text.DocumentException;
import org.bson.types.ObjectId;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates PDF, Excel (.xlsx), and CSV exports for Students, Attendance, Marks, and Fees.
 */
public class ReportExportService {

    public enum ReportType {
        STUDENTS,
        ATTENDANCE,
        MARKS_RANK_LIST,
        FEES_DUES
    }

    public enum ExportFormat {
        PDF,
        EXCEL,
        CSV
    }

    private final StudentService studentService;
    private final AttendanceService attendanceService;
    private final AttendanceRepository attendanceRepository;
    private final ExamMarkService examMarkService;
    private final FeeService feeService;
    private final ClassSectionRepository classSectionRepository;
    private final AuditLogService auditLogService;

    public ReportExportService(StudentService studentService,
                               AttendanceService attendanceService,
                               AttendanceRepository attendanceRepository,
                               ExamMarkService examMarkService,
                               FeeService feeService,
                               ClassSectionRepository classSectionRepository,
                               AuditLogService auditLogService) {
        this.studentService = studentService;
        this.attendanceService = attendanceService;
        this.attendanceRepository = attendanceRepository;
        this.examMarkService = examMarkService;
        this.feeService = feeService;
        this.classSectionRepository = classSectionRepository;
        this.auditLogService = auditLogService;
    }

    public void exportReport(ReportType type, ExportFormat format, File outputFile,
                             ObjectId classId, ObjectId examId) throws IOException, DocumentException {
        SessionManager.getInstance().requireRole(Role.ADMIN, Role.TEACHER);

        ReportData data = buildReportData(type, classId, examId);
        switch (format) {
            case PDF -> PdfReportUtil.writeTabularPdf(outputFile, data.title(), data.subtitle(), data.headers(), data.rows());
            case EXCEL -> ExcelExportUtil.writeExcel(outputFile, data.title(), data.headers(), data.rows());
            case CSV -> CsvUtil.writeCsv(outputFile, data.headers(), data.rows());
        }

        auditLogService.log("EXPORT_REPORT", "REPORTS", type.name(),
                "Exported " + data.rows().size() + " rows as " + format.name() + " -> " + outputFile.getName());
    }

    private ReportData buildReportData(ReportType type, ObjectId classId, ObjectId examId) {
        Map<ObjectId, String> classNames = new HashMap<>();
        classSectionRepository.findAllSorted().forEach(c -> classNames.put(c.getId(), c.getName()));

        return switch (type) {
            case STUDENTS -> {
                List<Student> students = studentService.searchStudents(null, null, null, classId);
                List<List<String>> rows = new ArrayList<>();
                for (Student s : students) {
                    rows.add(List.of(
                            s.getRollNumber(),
                            s.getFullName(),
                            s.getEmail(),
                            s.getPhone(),
                            classNames.getOrDefault(s.getClassId(), "-"),
                            s.isActive() ? "ACTIVE" : "INACTIVE"
                    ));
                }
                yield new ReportData(
                        "Student Directory Report",
                        "Total students: " + rows.size(),
                        List.of("Roll No", "Full Name", "Email", "Phone", "Class", "Status"),
                        rows
                );
            }
            case ATTENDANCE -> {
                List<Student> students = studentService.searchStudents(null, null, null, classId);
                List<List<String>> rows = new ArrayList<>();
                for (Student s : students) {
                    List<Attendance> recs = attendanceRepository.findByStudent(s.getId());
                    double pct = attendanceService.calculateAttendancePercentage(recs);
                    rows.add(List.of(
                            s.getRollNumber(),
                            s.getFullName(),
                            classNames.getOrDefault(s.getClassId(), "-"),
                            String.valueOf(recs.size()),
                            String.format("%.2f%%", pct)
                    ));
                }
                yield new ReportData(
                        "Attendance Summary Report",
                        "Students evaluated: " + rows.size(),
                        List.of("Roll No", "Student Name", "Class", "Sessions", "Attendance %"),
                        rows
                );
            }
            case MARKS_RANK_LIST -> {
                ObjectId targetExamId = examId;
                if (targetExamId == null) {
                    List<Exam> exams = examMarkService.listExamsForCurrentUser();
                    if (!exams.isEmpty()) {
                        targetExamId = exams.get(0).getId();
                    }
                }
                List<List<String>> rows = new ArrayList<>();
                if (targetExamId != null) {
                    for (ExamMarkService.RankEntry r : examMarkService.getClassRankList(targetExamId)) {
                        rows.add(List.of(
                                String.valueOf(r.rank()),
                                r.rollNumber(),
                                r.studentName(),
                                String.format("%.1f / %.1f", r.totalObtained(), r.totalMax()),
                                String.format("%.2f%%", r.percentage()),
                                String.format("%.2f", r.gpa())
                        ));
                    }
                }
                yield new ReportData(
                        "Examination Rank List",
                        "Ranked students: " + rows.size(),
                        List.of("Rank", "Roll No", "Student Name", "Total Score", "Percentage", "GPA"),
                        rows
                );
            }
            case FEES_DUES -> {
                List<FeeService.StudentFeeDue> dues = feeService.calculateDuesForCurrentUser();
                List<List<String>> rows = new ArrayList<>();
                for (var d : dues) {
                    rows.add(List.of(
                            d.rollNumber(),
                            d.studentName(),
                            String.format("$%.2f", d.totalFee()),
                            String.format("$%.2f", d.paidAmount()),
                            String.format("$%.2f", d.pendingAmount()),
                            d.status()
                    ));
                }
                yield new ReportData(
                        "Fee Collection & Pending Dues",
                        "Total records: " + rows.size(),
                        List.of("Roll No", "Student Name", "Total Fee", "Paid", "Pending", "Status"),
                        rows
                );
            }
        };
    }

    private record ReportData(String title, String subtitle, List<String> headers, List<List<String>> rows) {
    }
}
