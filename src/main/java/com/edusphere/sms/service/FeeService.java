package com.edusphere.sms.service;

import com.edusphere.sms.model.FeeStructure;
import com.edusphere.sms.model.Payment;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.model.User;
import com.edusphere.sms.repository.FeeStructureRepository;
import com.edusphere.sms.repository.PaymentRepository;
import com.edusphere.sms.repository.StudentRepository;
import com.edusphere.sms.service.exception.AuthorizationException;
import com.edusphere.sms.service.exception.ValidationException;
import com.edusphere.sms.util.ValidationUtil;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Manages fee structures, payment recording, pending dues calculation, and receipts.
 */
public class FeeService {

    private final FeeStructureRepository feeRepository;
    private final PaymentRepository paymentRepository;
    private final StudentRepository studentRepository;
    private final AuditLogService auditLogService;

    public FeeService(FeeStructureRepository feeRepository,
                      PaymentRepository paymentRepository,
                      StudentRepository studentRepository,
                      AuditLogService auditLogService) {
        this.feeRepository = feeRepository;
        this.paymentRepository = paymentRepository;
        this.studentRepository = studentRepository;
        this.auditLogService = auditLogService;
    }

    public List<FeeStructure> listFeeStructures() {
        SessionManager.getInstance().requireAuthenticated();
        return feeRepository.findAllSorted();
    }

    public FeeStructure saveFeeStructure(FeeStructure fee) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        fee.setName(ValidationUtil.requireNonBlank(fee.getName(), "Fee name"));
        if (fee.getCourseId() == null) {
            throw new ValidationException("Course is required.");
        }
        ValidationUtil.requireRange(fee.getSemester(), 1, 16, "Semester");
        ValidationUtil.requireRange(fee.getTuitionFee(), 0, 1_000_000, "Tuition fee");
        fee.recalculateTotal();
        if (fee.getTotalAmount() <= 0) {
            throw new ValidationException("Total fee amount must be positive.");
        }
        if (fee.getId() == null) {
            fee.setId(new ObjectId());
            fee.setDemo(SessionManager.getInstance().isDemoSession());
            fee.setCreatedAt(Instant.now());
            feeRepository.insert(fee);
            auditLogService.log("CREATE_FEE_STRUCTURE", "FEES", fee.getName(),
                    "Total amount: " + fee.getTotalAmount());
        } else {
            feeRepository.replace(fee.getId(), fee);
            auditLogService.log("UPDATE_FEE_STRUCTURE", "FEES", fee.getName(),
                    "Updated total amount: " + fee.getTotalAmount());
        }
        return fee;
    }

    public Payment recordPayment(ObjectId studentId, ObjectId feeId, double amount, String method, String remarks) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ValidationException("Student not found."));
        FeeStructure fee = feeRepository.findById(feeId)
                .orElseThrow(() -> new ValidationException("Fee structure not found."));
        ValidationUtil.requireRange(amount, 0.01, 1_000_000.0, "Payment amount");
        String cleanMethod = ValidationUtil.requireNonBlank(method, "Payment method").toUpperCase();

        double alreadyPaid = paymentRepository.findByStudent(studentId).stream()
                .filter(p -> feeId.equals(p.getFeeId()) && !"REFUNDED".equals(p.getStatus()))
                .mapToDouble(Payment::getAmountPaid)
                .sum();
        double newTotal = alreadyPaid + amount;
        String status = newTotal >= fee.getTotalAmount() ? "PAID" : "PARTIAL";

        String receipt = "RCPT-" + LocalDate.now().getYear() + "-"
                + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        Payment payment = new Payment();
        payment.setId(new ObjectId());
        payment.setReceiptNumber(receipt);
        payment.setStudentId(student.getId());
        payment.setFeeId(fee.getId());
        payment.setAmountPaid(amount);
        payment.setPaymentMethod(cleanMethod);
        payment.setStatus(status);
        payment.setTransactionRef("TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        payment.setCollectedByUserId(SessionManager.getInstance().getCurrentUser().getId());
        payment.setPaidAt(Instant.now());
        payment.setRemarks(remarks != null ? remarks.trim() : "");
        payment.setDemo(SessionManager.getInstance().isDemoSession());

        paymentRepository.insert(payment);
        auditLogService.log("RECORD_PAYMENT", "FEES", receipt,
                student.getRollNumber() + " paid " + amount + " (" + cleanMethod + ")");
        return payment;
    }

    public List<Payment> listPaymentsForCurrentUser() {
        SessionManager.getInstance().requireAuthenticated();
        User current = SessionManager.getInstance().getCurrentUser();
        if (current.getRole() == Role.STUDENT) {
            Student self = studentRepository.findByUserId(current.getId())
                    .orElseThrow(() -> new AuthorizationException("Student profile not found."));
            return paymentRepository.findByStudent(self.getId());
        }
        return paymentRepository.findAllSorted();
    }

    public List<StudentFeeDue> calculateDuesForCurrentUser() {
        SessionManager.getInstance().requireAuthenticated();
        User current = SessionManager.getInstance().getCurrentUser();
        List<Student> targetStudents;
        if (current.getRole() == Role.STUDENT) {
            targetStudents = studentRepository.findByUserId(current.getId()).map(List::of).orElse(List.of());
        } else {
            targetStudents = studentRepository.findAll();
        }

        List<FeeStructure> allFees = feeRepository.findAllSorted();
        List<Payment> allPayments = paymentRepository.findAllSorted();

        Map<ObjectId, List<FeeStructure>> feesByCourse = allFees.stream()
                .filter(f -> f.getCourseId() != null)
                .collect(Collectors.groupingBy(FeeStructure::getCourseId));
        Map<ObjectId, List<Payment>> paymentsByStudent = allPayments.stream()
                .filter(p -> !"REFUNDED".equals(p.getStatus()))
                .collect(Collectors.groupingBy(Payment::getStudentId));

        List<StudentFeeDue> dues = new ArrayList<>();
        for (Student st : targetStudents) {
            List<FeeStructure> applicable = st.getCourseId() != null
                    ? feesByCourse.getOrDefault(st.getCourseId(), List.of())
                    : List.of();
            double totalFee = applicable.stream().mapToDouble(FeeStructure::getTotalAmount).sum();
            double totalPaid = paymentsByStudent.getOrDefault(st.getId(), List.of())
                    .stream().mapToDouble(Payment::getAmountPaid).sum();
            double pending = Math.max(0.0, totalFee - totalPaid);
            String feeStatus = totalFee == 0 ? "NO_FEE" : (pending == 0 ? "PAID" : (totalPaid > 0 ? "PARTIAL" : "UNPAID"));
            dues.add(new StudentFeeDue(st.getId(), st.getRollNumber(), st.getFullName(),
                    totalFee, totalPaid, pending, feeStatus));
        }
        return dues;
    }

    public record StudentFeeDue(ObjectId studentId, String rollNumber, String studentName,
                                double totalFee, double paidAmount, double pendingAmount, String status) {
    }
}
