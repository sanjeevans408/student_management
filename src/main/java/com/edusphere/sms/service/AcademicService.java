package com.edusphere.sms.service;

import com.edusphere.sms.model.AcademicYear;
import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Course;
import com.edusphere.sms.model.Department;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Subject;
import com.edusphere.sms.model.Teacher;
import com.edusphere.sms.repository.AcademicYearRepository;
import com.edusphere.sms.repository.ClassSectionRepository;
import com.edusphere.sms.repository.CourseRepository;
import com.edusphere.sms.repository.DepartmentRepository;
import com.edusphere.sms.repository.SubjectRepository;
import com.edusphere.sms.repository.TeacherRepository;
import com.edusphere.sms.service.exception.DemoRestrictionException;
import com.edusphere.sms.service.exception.ValidationException;
import com.edusphere.sms.util.ValidationUtil;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Manages departments, courses, subjects, academic years, and class/section cohorts.
 */
public class AcademicService {

    private final DepartmentRepository departmentRepository;
    private final CourseRepository courseRepository;
    private final SubjectRepository subjectRepository;
    private final AcademicYearRepository academicYearRepository;
    private final ClassSectionRepository classSectionRepository;
    private final TeacherRepository teacherRepository;
    private final AuditLogService auditLogService;

    public AcademicService(DepartmentRepository departmentRepository,
                           CourseRepository courseRepository,
                           SubjectRepository subjectRepository,
                           AcademicYearRepository academicYearRepository,
                           ClassSectionRepository classSectionRepository,
                           TeacherRepository teacherRepository,
                           AuditLogService auditLogService) {
        this.departmentRepository = departmentRepository;
        this.courseRepository = courseRepository;
        this.subjectRepository = subjectRepository;
        this.academicYearRepository = academicYearRepository;
        this.classSectionRepository = classSectionRepository;
        this.teacherRepository = teacherRepository;
        this.auditLogService = auditLogService;
    }

    // --- Departments ---

    public List<Department> listDepartments() {
        SessionManager.getInstance().requireAuthenticated();
        return departmentRepository.findAllSorted();
    }

    public Department saveDepartment(Department dept) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        String code = ValidationUtil.requireNonBlank(dept.getCode(), "Department code").toUpperCase();
        String name = ValidationUtil.requireNonBlank(dept.getName(), "Department name");
        dept.setCode(code);
        dept.setName(name);

        if (dept.getId() == null) {
            if (departmentRepository.findByCode(code).isPresent()) {
                throw new ValidationException("Department code '" + code + "' already exists.");
            }
            dept.setId(new ObjectId());
            dept.setCreatedAt(Instant.now());
            departmentRepository.insert(dept);
            auditLogService.log("CREATE_DEPARTMENT", "ACADEMICS", code, "Created department " + name);
        } else {
            departmentRepository.replace(dept.getId(), dept);
            auditLogService.log("UPDATE_DEPARTMENT", "ACADEMICS", code, "Updated department " + name);
        }
        return dept;
    }

    public void deleteDepartment(ObjectId id) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        departmentRepository.deleteById(id);
        auditLogService.log("DELETE_DEPARTMENT", "ACADEMICS", id.toHexString(), "Deleted department");
    }

    // --- Courses ---

    public List<Course> listCourses() {
        SessionManager.getInstance().requireAuthenticated();
        return courseRepository.findAllSorted();
    }

    public Course saveCourse(Course course) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        String code = ValidationUtil.requireNonBlank(course.getCode(), "Course code").toUpperCase();
        String name = ValidationUtil.requireNonBlank(course.getName(), "Course name");
        if (course.getDepartmentId() == null) {
            throw new ValidationException("Department is required for a course.");
        }
        ValidationUtil.requireRange(course.getDurationSemesters(), 1, 16, "Duration semesters");
        ValidationUtil.requireRange(course.getTotalCredits(), 1, 400, "Total credits");
        course.setCode(code);
        course.setName(name);

        if (course.getId() == null) {
            if (courseRepository.findByCode(code).isPresent()) {
                throw new ValidationException("Course code '" + code + "' already exists.");
            }
            course.setId(new ObjectId());
            course.setCreatedAt(Instant.now());
            courseRepository.insert(course);
            auditLogService.log("CREATE_COURSE", "ACADEMICS", code, "Created course " + name);
        } else {
            courseRepository.replace(course.getId(), course);
            auditLogService.log("UPDATE_COURSE", "ACADEMICS", code, "Updated course " + name);
        }
        return course;
    }

    public void deleteCourse(ObjectId id) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        courseRepository.deleteById(id);
        auditLogService.log("DELETE_COURSE", "ACADEMICS", id.toHexString(), "Deleted course");
    }

    // --- Subjects ---

    public List<Subject> listSubjects() {
        SessionManager.getInstance().requireAuthenticated();
        return subjectRepository.findAllSorted();
    }

    public List<Subject> listSubjectsForTeacher(ObjectId teacherId) {
        SessionManager.getInstance().requireAuthenticated();
        return subjectRepository.findByTeacher(teacherId);
    }

    public Subject saveSubject(Subject subject) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        String code = ValidationUtil.requireNonBlank(subject.getCode(), "Subject code").toUpperCase();
        String name = ValidationUtil.requireNonBlank(subject.getName(), "Subject name");
        if (subject.getCourseId() == null) {
            throw new ValidationException("Course is required for a subject.");
        }
        ValidationUtil.requireRange(subject.getSemester(), 1, 16, "Semester");
        ValidationUtil.requireRange(subject.getCredits(), 1, 15, "Credits");
        subject.setCode(code);
        subject.setName(name);

        if (subject.getDepartmentId() == null) {
            courseRepository.findById(subject.getCourseId())
                    .ifPresent(c -> subject.setDepartmentId(c.getDepartmentId()));
        }

        if (subject.getId() == null) {
            if (subjectRepository.findByCode(code).isPresent()) {
                throw new ValidationException("Subject code '" + code + "' already exists.");
            }
            subject.setId(new ObjectId());
            subject.setCreatedAt(Instant.now());
            subjectRepository.insert(subject);
            auditLogService.log("CREATE_SUBJECT", "ACADEMICS", code, "Created subject " + name);
        } else {
            subjectRepository.replace(subject.getId(), subject);
            auditLogService.log("UPDATE_SUBJECT", "ACADEMICS", code, "Updated subject " + name);
        }

        syncTeacherSubjectLink(subject.getTeacherId(), subject.getId());
        return subject;
    }

    public void assignTeacherToSubject(ObjectId subjectId, ObjectId teacherId) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        Subject subject = subjectRepository.findById(subjectId)
                .orElseThrow(() -> new ValidationException("Subject not found."));
        subject.setTeacherId(teacherId);
        subjectRepository.replace(subjectId, subject);
        syncTeacherSubjectLink(teacherId, subjectId);
        auditLogService.log("ASSIGN_TEACHER_SUBJECT", "ACADEMICS", subject.getCode(),
                "Assigned teacher " + (teacherId != null ? teacherId.toHexString() : "NONE"));
    }

    private void syncTeacherSubjectLink(ObjectId teacherId, ObjectId subjectId) {
        if (teacherId == null || subjectId == null) {
            return;
        }
        teacherRepository.findById(teacherId).ifPresent(teacher -> {
            List<ObjectId> ids = new ArrayList<>(teacher.getAssignedSubjectIds());
            if (!ids.contains(subjectId)) {
                ids.add(subjectId);
                teacher.setAssignedSubjectIds(ids);
                teacher.setUpdatedAt(Instant.now());
                teacherRepository.replace(teacher.getId(), teacher);
            }
        });
    }

    public void deleteSubject(ObjectId id) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        subjectRepository.deleteById(id);
        auditLogService.log("DELETE_SUBJECT", "ACADEMICS", id.toHexString(), "Deleted subject");
    }

    // --- Academic Years ---

    public List<AcademicYear> listAcademicYears() {
        SessionManager.getInstance().requireAuthenticated();
        return academicYearRepository.findAllSorted();
    }

    public AcademicYear saveAcademicYear(AcademicYear ay) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        String name = ValidationUtil.requireNonBlank(ay.getName(), "Academic year name");
        LocalDate start = ay.getStartDate();
        LocalDate end = ay.getEndDate();
        if (start == null || end == null || !end.isAfter(start)) {
            throw new ValidationException("End date must be after start date.");
        }
        ay.setName(name);
        if (ay.getId() == null) {
            if (academicYearRepository.findByName(name).isPresent()) {
                throw new ValidationException("Academic year '" + name + "' already exists.");
            }
            ay.setId(new ObjectId());
            academicYearRepository.insert(ay);
            auditLogService.log("CREATE_ACADEMIC_YEAR", "ACADEMICS", name, "Created academic year");
        } else {
            academicYearRepository.replace(ay.getId(), ay);
            auditLogService.log("UPDATE_ACADEMIC_YEAR", "ACADEMICS", name, "Updated academic year");
        }
        if (ay.isCurrent()) {
            academicYearRepository.markCurrent(ay.getId());
        }
        return ay;
    }

    // --- Classes / Sections ---

    public List<ClassSection> listClasses() {
        SessionManager.getInstance().requireAuthenticated();
        return classSectionRepository.findAllSorted();
    }

    public List<ClassSection> listClassesForCurrentUser() {
        SessionManager.getInstance().requireAuthenticated();
        var user = SessionManager.getInstance().getCurrentUser();
        if (user.getRole() == Role.TEACHER) {
            Teacher teacher = teacherRepository.findByUserId(user.getId())
                    .orElseThrow(() -> new ValidationException("Teacher profile not linked."));
            return classSectionRepository.findByTeacher(teacher.getId());
        }
        return classSectionRepository.findAllSorted();
    }

    public ClassSection saveClassSection(ClassSection cs) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        String name = ValidationUtil.requireNonBlank(cs.getName(), "Class name");
        if (cs.getCourseId() == null || cs.getAcademicYearId() == null) {
            throw new ValidationException("Course and academic year are required.");
        }
        ValidationUtil.requireRange(cs.getSemester(), 1, 16, "Semester");
        ValidationUtil.requireRange(cs.getCapacity(), 1, 500, "Capacity");
        cs.setName(name);
        cs.setSection(ValidationUtil.requireNonBlank(cs.getSection(), "Section").toUpperCase());

        if (cs.getDepartmentId() == null) {
            courseRepository.findById(cs.getCourseId())
                    .ifPresent(c -> cs.setDepartmentId(c.getDepartmentId()));
        }

        if (cs.getId() == null) {
            cs.setId(new ObjectId());
            cs.setDemo(SessionManager.getInstance().isDemoSession());
            cs.setCreatedAt(Instant.now());
            classSectionRepository.insert(cs);
            auditLogService.log("CREATE_CLASS", "ACADEMICS", name, "Created class " + name);
        } else {
            classSectionRepository.replace(cs.getId(), cs);
            auditLogService.log("UPDATE_CLASS", "ACADEMICS", name, "Updated class " + name);
        }
        return cs;
    }

    public void deleteClassSection(ObjectId id) {
        SessionManager.getInstance().requireRole(Role.ADMIN);
        ClassSection existing = classSectionRepository.findById(id)
                .orElseThrow(() -> new ValidationException("Class not found."));
        if (existing.isDemo() && SessionManager.getInstance().isDemoSession()) {
            throw new DemoRestrictionException("Demo class sections cannot be deleted in demo mode.");
        }
        classSectionRepository.deleteById(id);
        auditLogService.log("DELETE_CLASS", "ACADEMICS", existing.getName(), "Deleted class");
    }
}
