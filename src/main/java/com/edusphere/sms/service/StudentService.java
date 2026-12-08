package com.edusphere.sms.service;

import com.edusphere.sms.model.AcademicYear;
import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Course;
import com.edusphere.sms.model.Enrollment;
import com.edusphere.sms.model.EnrollmentRecord;
import com.edusphere.sms.model.Guardian;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.model.Teacher;
import com.edusphere.sms.model.User;
import com.edusphere.sms.repository.AcademicYearRepository;
import com.edusphere.sms.repository.ClassSectionRepository;
import com.edusphere.sms.repository.CourseRepository;
import com.edusphere.sms.repository.EnrollmentRepository;
import com.edusphere.sms.repository.StudentRepository;
import com.edusphere.sms.repository.TeacherRepository;
import com.edusphere.sms.repository.UserRepository;
import com.edusphere.sms.service.exception.AuthorizationException;
import com.edusphere.sms.service.exception.DemoRestrictionException;
import com.edusphere.sms.service.exception.ValidationException;
import com.edusphere.sms.util.CsvUtil;
import com.edusphere.sms.util.PasswordUtil;
import com.edusphere.sms.util.ValidationUtil;
import org.apache.commons.csv.CSVRecord;
import org.bson.types.ObjectId;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Manages student profiles, guardian details, enrollment history, CSV bulk import,
 * role-scoped student queries, and student self-service profile updates.
 */
public class StudentService {

    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final ClassSectionRepository classSectionRepository;
    private final CourseRepository courseRepository;
    private final AcademicYearRepository academicYearRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final TeacherRepository teacherRepository;
    private final AuditLogService auditLogService;

    public StudentService(StudentRepository studentRepository,
                          UserRepository userRepository,
                          ClassSectionRepository classSectionRepository,
                          CourseRepository courseRepository,
                          AcademicYearRepository academicYearRepository,
                          EnrollmentRepository enrollmentRepository,
                          TeacherRepository teacherRepository,
                          AuditLogService auditLogService) {
        this.studentRepository = studentRepository;
        this.userRepository = userRepository;
        this.classSectionRepository = classSectionRepository;
        this.courseRepository = courseRepository;
        this.academicYearRepository = academicYearRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.teacherRepository = teacherRepository;
        this.auditLogService = auditLogService;
    }

    public List<Student> searchStudents(String query, ObjectId departmentId, ObjectId courseId, ObjectId classId) {
        SessionManager.getInstance().requireAuthenticated();
        User current = SessionManager.getInstance().getCurrentUser();
        if (current.getRole() == Role.STUDENT) {
            return studentRepository.findByUserId(current.getId()).map(List::of).orElse(List.of());
        }
        List<Student> results = studentRepository.search(query, departmentId, courseId, classId, null);
        if (current.getRole() == Role.TEACHER) {
            Teacher teacher = teacherRepository.findByUserId(current.getId())
                    .orElseThrow(() -> new ValidationException("Teacher profile not found."));
            List<ObjectId> allowedClassIds = classSectionRepository.findByTeacher(teacher.getId())
                    .stream().map(ClassSection::getId).toList();
            return results.stream()
                    .filter(s -> s.getClassId() != null && allowedClassIds.contains(s.getClassId()))
                    .toList();
        }
        return results;
    }

    public Optional<Student> findByCurrentUser() {
        User current = SessionManager.getInstance().getCurrentUser();
        if (current == null) {
            return Optional.empty();
        }
        return studentRepository.findByUserId(current.getId());
    }

    public Student createStudent(Student student, String username, String initialPassword) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        String roll = ValidationUtil.requireNonBlank(student.getRollNumber(), "Roll number").toUpperCase();
        String first = ValidationUtil.requireNonBlank(student.getFirstName(), "First name");
        String last = ValidationUtil.requireNonBlank(student.getLastName(), "Last name");
        String email = ValidationUtil.requireValidEmail(student.getEmail(), "Email");
        String phone = ValidationUtil.requireValidPhone(student.getPhone(), "Phone");
        String cleanUsername = ValidationUtil.requireValidUsername(username);
        ValidationUtil.requireStrongPassword(initialPassword);

        if (studentRepository.findByRollNumber(roll).isPresent()) {
            throw new ValidationException("Roll number '" + roll + "' already exists.");
        }
        if (userRepository.findByUsername(cleanUsername).isPresent()) {
            throw new ValidationException("Username '" + cleanUsername + "' already exists.");
        }

        Instant now = Instant.now();
        boolean isDemo = SessionManager.getInstance().isDemoSession();

        User user = new User();
        user.setId(new ObjectId());
        user.setUsername(cleanUsername);
        user.setPasswordHash(PasswordUtil.hash(initialPassword));
        user.setEmail(email);
        user.setFullName(first + " " + last);
        user.setRole(Role.STUDENT);
        user.setActive(true);
        user.setMustChangePassword(true);
        user.setDemo(isDemo);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        userRepository.insert(user);

        student.setId(new ObjectId());
        student.setUserId(user.getId());
        student.setRollNumber(roll);
        student.setFirstName(first);
        student.setLastName(last);
        student.setEmail(email);
        student.setPhone(phone);
        student.setDemo(isDemo);
        student.setActive(true);
        student.setCreatedAt(now);
        student.setUpdatedAt(now);

        if (student.getClassId() != null) {
            appendEnrollmentRecord(student, student.getClassId());
        }

        studentRepository.insert(student);
        if (student.getClassId() != null) {
            createEnrollmentDoc(student);
        }

        auditLogService.log("CREATE_STUDENT", "STUDENTS", roll, "Created student " + student.getFullName());
        return student;
    }

    public Student updateStudent(Student updated) {
        SessionManager.getInstance().requireRole(Role.ADMIN, Role.TEACHER);
        User current = SessionManager.getInstance().getCurrentUser();
        Student existing = studentRepository.findById(updated.getId())
                .orElseThrow(() -> new ValidationException("Student not found."));
        if (SessionManager.getInstance().isDemoSession() && !existing.isDemo()) {
            throw new DemoRestrictionException("Demo accounts cannot edit real student records.");
        }

        boolean isTeacher = current.getRole() == Role.TEACHER;
        if (isTeacher) {
            Teacher teacher = teacherRepository.findByUserId(current.getId())
                    .orElseThrow(() -> new AuthorizationException("Teacher profile not found."));
            List<ObjectId> allowedClassIds = classSectionRepository.findByTeacher(teacher.getId())
                    .stream().map(ClassSection::getId).toList();
            if (existing.getClassId() == null || !allowedClassIds.contains(existing.getClassId())) {
                throw new AuthorizationException("You can only manage students in your assigned classes.");
            }
        }

        existing.setFirstName(ValidationUtil.requireNonBlank(updated.getFirstName(), "First name"));
        existing.setLastName(ValidationUtil.requireNonBlank(updated.getLastName(), "Last name"));
        existing.setEmail(ValidationUtil.requireValidEmail(updated.getEmail(), "Email"));
        existing.setPhone(ValidationUtil.requireValidPhone(updated.getPhone(), "Phone"));
        existing.setDateOfBirth(updated.getDateOfBirth());
        existing.setGender(updated.getGender());
        existing.setAddress(updated.getAddress());
        existing.setPhotoPath(updated.getPhotoPath());
        existing.setGuardian(updated.getGuardian());
        existing.setActive(updated.isActive());
        existing.setUpdatedAt(Instant.now());

        if (!isTeacher) {
            existing.setDepartmentId(updated.getDepartmentId());
            existing.setCourseId(updated.getCourseId());
            existing.setAcademicYearId(updated.getAcademicYearId());
            boolean classChanged = updated.getClassId() != null && !updated.getClassId().equals(existing.getClassId());
            existing.setClassId(updated.getClassId());
            if (classChanged) {
                appendEnrollmentRecord(existing, updated.getClassId());
                createEnrollmentDoc(existing);
            }
        }

        studentRepository.replace(existing.getId(), existing);
        auditLogService.log("UPDATE_STUDENT", "STUDENTS", existing.getRollNumber(),
                "Updated student " + existing.getFullName());
        return existing;
    }

    /**
     * Allows a signed-in student to update only phone, address, and photo path.
     */
    public Student updateOwnProfile(String phone, String address, String photoPath) {
        SessionManager.getInstance().requireRole(Role.STUDENT);
        Student self = findByCurrentUser()
                .orElseThrow(() -> new AuthorizationException("Student profile is not linked to your account."));
        self.setPhone(ValidationUtil.requireValidPhone(phone, "Phone"));
        self.setAddress(ValidationUtil.requireNonBlank(address, "Address"));
        self.setPhotoPath(photoPath);
        self.setUpdatedAt(Instant.now());
        studentRepository.replace(self.getId(), self);
        auditLogService.log("UPDATE_SELF_PROFILE", "STUDENTS", self.getRollNumber(),
                "Student updated own contact/photo details");
        return self;
    }

    public void deleteStudent(ObjectId studentId) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        Student existing = studentRepository.findById(studentId)
                .orElseThrow(() -> new ValidationException("Student not found."));
        if (existing.isDemo()) {
            throw new DemoRestrictionException("Demo student accounts cannot be deleted.");
        }
        if (SessionManager.getInstance().isDemoSession()) {
            throw new DemoRestrictionException("Demo admin cannot delete real student records.");
        }
        studentRepository.deleteById(studentId);
        if (existing.getUserId() != null) {
            userRepository.deleteById(existing.getUserId());
        }
        auditLogService.log("DELETE_STUDENT", "STUDENTS", existing.getRollNumber(),
                "Deleted student " + existing.getFullName());
    }

    /**
     * Imports students from CSV with columns:
     * rollNumber,firstName,lastName,email,phone,gender,address,className,guardianName,guardianPhone
     */
    public ImportResult importFromCsv(File csvFile) throws IOException {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        List<CSVRecord> rows = CsvUtil.readWithHeaders(csvFile);
        List<ClassSection> classes = classSectionRepository.findAllSorted();
        int imported = 0;
        List<String> errors = new ArrayList<>();

        int rowNum = 1;
        for (CSVRecord record : rows) {
            rowNum++;
            try {
                String roll = record.get("rollNumber").trim().toUpperCase();
                String first = record.get("firstName").trim();
                String last = record.get("lastName").trim();
                String email = record.get("email").trim();
                String phone = record.isMapped("phone") ? record.get("phone").trim() : "+1-555-0000";
                String gender = record.isMapped("gender") ? record.get("gender").trim() : "Other";
                String address = record.isMapped("address") ? record.get("address").trim() : "";
                String className = record.isMapped("className") ? record.get("className").trim() : "";
                String gName = record.isMapped("guardianName") ? record.get("guardianName").trim() : "";
                String gPhone = record.isMapped("guardianPhone") ? record.get("guardianPhone").trim() : "";

                ClassSection matchedClass = classes.stream()
                        .filter(c -> c.getName().equalsIgnoreCase(className))
                        .findFirst()
                        .orElse(null);

                Student s = new Student();
                s.setRollNumber(roll);
                s.setFirstName(first);
                s.setLastName(last);
                s.setEmail(email);
                s.setPhone(phone);
                s.setGender(gender);
                s.setAddress(address);
                if (matchedClass != null) {
                    s.setClassId(matchedClass.getId());
                    s.setCourseId(matchedClass.getCourseId());
                    s.setDepartmentId(matchedClass.getDepartmentId());
                    s.setAcademicYearId(matchedClass.getAcademicYearId());
                }
                if (!gName.isBlank()) {
                    s.setGuardian(new Guardian(gName, "Parent/Guardian", gPhone, "", address));
                }

                String username = roll.toLowerCase().replaceAll("[^a-z0-9._-]", "");
                createStudent(s, username, "Welcome@123");
                imported++;
            } catch (Exception ex) {
                errors.add("Row " + rowNum + ": " + ex.getMessage());
            }
        }
        auditLogService.log("CSV_IMPORT_STUDENTS", "STUDENTS", csvFile.getName(),
                "Imported " + imported + " students (" + errors.size() + " errors)");
        return new ImportResult(imported, errors);
    }

    private void appendEnrollmentRecord(Student student, ObjectId classId) {
        ClassSection cs = classSectionRepository.findById(classId).orElse(null);
        if (cs == null) {
            return;
        }
        String courseName = courseRepository.findById(cs.getCourseId()).map(Course::getName).orElse("N/A");
        String yearName = academicYearRepository.findById(cs.getAcademicYearId()).map(AcademicYear::getName).orElse("N/A");
        List<EnrollmentRecord> history = new ArrayList<>(student.getEnrollmentHistory());
        history.add(new EnrollmentRecord(yearName, courseName, cs.getName(), cs.getSemester(), "ACTIVE", LocalDate.now()));
        student.setEnrollmentHistory(history);
    }

    private void createEnrollmentDoc(Student student) {
        if (student.getClassId() == null || student.getAcademicYearId() == null) {
            return;
        }
        ClassSection cs = classSectionRepository.findById(student.getClassId()).orElse(null);
        Enrollment en = new Enrollment();
        en.setId(new ObjectId());
        en.setStudentId(student.getId());
        en.setClassId(student.getClassId());
        en.setCourseId(student.getCourseId());
        en.setAcademicYearId(student.getAcademicYearId());
        en.setSemester(cs != null ? cs.getSemester() : 1);
        en.setEnrolledDate(LocalDate.now());
        en.setStatus("ACTIVE");
        en.setDemo(student.isDemo());
        enrollmentRepository.insert(en);
    }

    public record ImportResult(int importedCount, List<String> errors) {
    }
}
