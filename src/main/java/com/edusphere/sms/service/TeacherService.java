package com.edusphere.sms.service;

import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Teacher;
import com.edusphere.sms.model.User;
import com.edusphere.sms.repository.TeacherRepository;
import com.edusphere.sms.repository.UserRepository;
import com.edusphere.sms.service.exception.DemoRestrictionException;
import com.edusphere.sms.service.exception.ValidationException;
import com.edusphere.sms.util.PasswordUtil;
import com.edusphere.sms.util.ValidationUtil;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Manages teacher profiles, linked user accounts, and subject assignments.
 */
public class TeacherService {

    private final TeacherRepository teacherRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public TeacherService(TeacherRepository teacherRepository,
                          UserRepository userRepository,
                          AuditLogService auditLogService) {
        this.teacherRepository = teacherRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    public List<Teacher> searchTeachers(String query, ObjectId departmentId) {
        SessionManager.getInstance().requireAuthenticated();
        return teacherRepository.search(query, departmentId);
    }

    public Optional<Teacher> findByCurrentUser() {
        User current = SessionManager.getInstance().getCurrentUser();
        if (current == null) {
            return Optional.empty();
        }
        return teacherRepository.findByUserId(current.getId());
    }

    public Teacher createTeacher(Teacher teacher, String username, String initialPassword) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        String empId = ValidationUtil.requireNonBlank(teacher.getEmployeeId(), "Employee ID").toUpperCase();
        String first = ValidationUtil.requireNonBlank(teacher.getFirstName(), "First name");
        String last = ValidationUtil.requireNonBlank(teacher.getLastName(), "Last name");
        String email = ValidationUtil.requireValidEmail(teacher.getEmail(), "Email");
        String phone = ValidationUtil.requireValidPhone(teacher.getPhone(), "Phone");
        String cleanUsername = ValidationUtil.requireValidUsername(username);
        ValidationUtil.requireStrongPassword(initialPassword);

        if (teacherRepository.findByEmployeeId(empId).isPresent()) {
            throw new ValidationException("Employee ID '" + empId + "' already exists.");
        }
        if (userRepository.findByUsername(cleanUsername).isPresent()) {
            throw new ValidationException("Username '" + cleanUsername + "' is already taken.");
        }

        Instant now = Instant.now();
        boolean isDemo = SessionManager.getInstance().isDemoSession();

        User user = new User();
        user.setId(new ObjectId());
        user.setUsername(cleanUsername);
        user.setPasswordHash(PasswordUtil.hash(initialPassword));
        user.setEmail(email);
        user.setFullName(first + " " + last);
        user.setRole(Role.TEACHER);
        user.setActive(true);
        user.setMustChangePassword(true);
        user.setDemo(isDemo);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        userRepository.insert(user);

        teacher.setId(new ObjectId());
        teacher.setUserId(user.getId());
        teacher.setEmployeeId(empId);
        teacher.setFirstName(first);
        teacher.setLastName(last);
        teacher.setEmail(email);
        teacher.setPhone(phone);
        teacher.setDemo(isDemo);
        teacher.setActive(true);
        teacher.setCreatedAt(now);
        teacher.setUpdatedAt(now);
        teacherRepository.insert(teacher);

        auditLogService.log("CREATE_TEACHER", "TEACHERS", empId, "Created teacher " + teacher.getFullName());
        return teacher;
    }

    public Teacher updateTeacher(Teacher teacher) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        Teacher existing = teacherRepository.findById(teacher.getId())
                .orElseThrow(() -> new ValidationException("Teacher record not found."));
        if (SessionManager.getInstance().isDemoSession() && !existing.isDemo()) {
            throw new DemoRestrictionException("Demo admin cannot edit real teacher records.");
        }

        existing.setFirstName(ValidationUtil.requireNonBlank(teacher.getFirstName(), "First name"));
        existing.setLastName(ValidationUtil.requireNonBlank(teacher.getLastName(), "Last name"));
        existing.setEmail(ValidationUtil.requireValidEmail(teacher.getEmail(), "Email"));
        existing.setPhone(ValidationUtil.requireValidPhone(teacher.getPhone(), "Phone"));
        existing.setDepartmentId(teacher.getDepartmentId());
        existing.setQualification(teacher.getQualification());
        existing.setSpecialization(teacher.getSpecialization());
        existing.setAssignedSubjectIds(teacher.getAssignedSubjectIds());
        existing.setJoiningDate(teacher.getJoiningDate());
        existing.setActive(teacher.isActive());
        existing.setUpdatedAt(Instant.now());

        teacherRepository.replace(existing.getId(), existing);
        auditLogService.log("UPDATE_TEACHER", "TEACHERS", existing.getEmployeeId(),
                "Updated teacher " + existing.getFullName());
        return existing;
    }

    public void deleteTeacher(ObjectId teacherId) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        Teacher existing = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new ValidationException("Teacher record not found."));
        if (existing.isDemo()) {
            throw new DemoRestrictionException("Demo teacher account cannot be deleted.");
        }
        if (SessionManager.getInstance().isDemoSession()) {
            throw new DemoRestrictionException("Demo admin cannot delete real teachers.");
        }
        teacherRepository.deleteById(teacherId);
        if (existing.getUserId() != null) {
            userRepository.deleteById(existing.getUserId());
        }
        auditLogService.log("DELETE_TEACHER", "TEACHERS", existing.getEmployeeId(),
                "Deleted teacher " + existing.getFullName());
    }
}
