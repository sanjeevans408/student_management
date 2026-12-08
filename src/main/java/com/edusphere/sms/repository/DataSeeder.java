package com.edusphere.sms.repository;

import com.edusphere.sms.model.AcademicYear;
import com.edusphere.sms.model.Announcement;
import com.edusphere.sms.model.Attendance;
import com.edusphere.sms.model.AttendanceStatus;
import com.edusphere.sms.model.AuditLog;
import com.edusphere.sms.model.ClassSection;
import com.edusphere.sms.model.Course;
import com.edusphere.sms.model.Department;
import com.edusphere.sms.model.Enrollment;
import com.edusphere.sms.model.EnrollmentRecord;
import com.edusphere.sms.model.Exam;
import com.edusphere.sms.model.FeeStructure;
import com.edusphere.sms.model.GradingRule;
import com.edusphere.sms.model.Guardian;
import com.edusphere.sms.model.LearnVideo;
import com.edusphere.sms.model.Mark;
import com.edusphere.sms.model.Payment;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.Student;
import com.edusphere.sms.model.Subject;
import com.edusphere.sms.model.SystemSetting;
import com.edusphere.sms.model.Teacher;
import com.edusphere.sms.model.TimetableEntry;
import com.edusphere.sms.model.User;
import com.edusphere.sms.util.PasswordUtil;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Seeds initial production defaults (real admin account, system settings, academic structure)
 * and realistic demo dataset (demo admin, demo teacher with 2 classes and 16 students,
 * demo student with attendance, marks, timetable, fees, payments, and announcements).
 * Also supports resetting demo data back to its clean initial state.
 */
public class DataSeeder {

    private static final Logger LOG = LoggerFactory.getLogger(DataSeeder.class);

    private final MongoDatabase database;

    public DataSeeder(MongoDatabase database) {
        this.database = database;
    }

    /**
     * Runs first-time seeding idempotently without overwriting existing real records.
     */
    public void seedIfEmpty() {
        seedSettings();
        seedDefaultAdmin();
        if (database.getCollection(MongoSchemaManager.USERS, User.class)
                .countDocuments(Filters.eq("demo", true)) == 0) {
            seedDemoDataset();
        }
    }

    /**
     * Deletes all demo-flagged records and re-inserts the clean demo dataset.
     */
    public void resetDemoData() {
        LOG.info("Resetting demo data across collections...");
        List<String> demoCollections = List.of(
                MongoSchemaManager.USERS,
                MongoSchemaManager.STUDENTS,
                MongoSchemaManager.TEACHERS,
                MongoSchemaManager.CLASSES,
                MongoSchemaManager.ENROLLMENTS,
                MongoSchemaManager.ATTENDANCE,
                MongoSchemaManager.EXAMS,
                MongoSchemaManager.MARKS,
                MongoSchemaManager.TIMETABLE,
                MongoSchemaManager.FEES,
                MongoSchemaManager.PAYMENTS,
                MongoSchemaManager.ANNOUNCEMENTS,
                MongoSchemaManager.LEARN_VIDEOS
        );
        for (String col : demoCollections) {
            database.getCollection(col).deleteMany(Filters.eq("demo", true));
        }
        database.getCollection(MongoSchemaManager.DEMO_SESSIONS).deleteMany(Filters.exists("_id"));
        seedDemoDataset();
        LOG.info("Demo dataset restored successfully.");
    }

    private void seedSettings() {
        MongoCollection<SystemSetting> settingsCol = database.getCollection(MongoSchemaManager.SETTINGS, SystemSetting.class);
        if (settingsCol.countDocuments(Filters.eq("key", "SYSTEM_CONFIG")) > 0) {
            return;
        }
        SystemSetting setting = new SystemSetting();
        setting.setId(new ObjectId());
        setting.setKey("SYSTEM_CONFIG");
        setting.setInstitutionName("EduSphere Institute of Technology");
        setting.setAttendanceThresholdPercent(75.0);
        setting.setMaxLoginAttempts(5);
        setting.setGradingScale(List.of(
                new GradingRule("A+", 90.0, 100.0, 4.0),
                new GradingRule("A", 80.0, 89.99, 3.7),
                new GradingRule("B+", 70.0, 79.99, 3.3),
                new GradingRule("B", 60.0, 69.99, 3.0),
                new GradingRule("C", 50.0, 59.99, 2.0),
                new GradingRule("D", 40.0, 49.99, 1.0),
                new GradingRule("F", 0.0, 39.99, 0.0)
        ));
        setting.setUpdatedBy("SYSTEM");
        setting.setUpdatedAt(Instant.now());
        settingsCol.insertOne(setting);
        LOG.info("Seeded default SYSTEM_CONFIG settings.");
    }

    private void seedDefaultAdmin() {
        MongoCollection<User> usersCol = database.getCollection(MongoSchemaManager.USERS, User.class);
        if (usersCol.countDocuments(Filters.eq("username", "admin")) == 0) {
            Instant now = Instant.now();
            User admin = new User();
            admin.setId(new ObjectId());
            admin.setUsername("admin");
            admin.setPasswordHash(PasswordUtil.hash("Admin@1234"));
            admin.setEmail("admin@edusphere.edu");
            admin.setFullName("System Administrator");
            admin.setRole(Role.ADMIN);
            admin.setActive(true);
            admin.setLocked(false);
            admin.setFailedLoginAttempts(0);
            admin.setMustChangePassword(false);
            admin.setDemo(false);
            admin.setCreatedAt(now);
            admin.setUpdatedAt(now);
            usersCol.insertOne(admin);
            LOG.info("Seeded default admin user (username: admin).");
        }
    }

    private void seedDemoDataset() {
        Instant now = Instant.now();

        // 1. Academic Year
        AcademicYear ay = ensureAcademicYear("2026-2027", LocalDate.of(2026, 8, 1), LocalDate.of(2027, 5, 31));

        // 2. Departments
        Department csDept = ensureDepartment("CS", "Computer Science & Engineering", "Software Engineering, AI, and Data Systems");
        Department baDept = ensureDepartment("BA", "Business Administration", "Management, Finance, and Analytics");

        // 3. Courses
        Course bscCs = ensureCourse("BSC-CS", "B.Sc. Computer Science", csDept.getId(), 8, 120);
        Course bba = ensureCourse("BBA", "Bachelor of Business Administration", baDept.getId(), 6, 96);

        // 4. Demo Users
        MongoCollection<User> usersCol = database.getCollection(MongoSchemaManager.USERS, User.class);
        User demoAdmin = createUser("demo.admin", "Admin@123", "demo.admin@edusphere.edu", "Morgan Vance (Demo Admin)", Role.ADMIN, true, now);
        User demoTeacherUser = createUser("demo.teacher", "Teacher@123", "demo.teacher@edusphere.edu", "Dr. Elena Carter", Role.TEACHER, true, now);
        User demoStudentUser = createUser("demo.student", "Student@123", "demo.student@edusphere.edu", "Alex Rivera", Role.STUDENT, true, now);
        usersCol.insertMany(List.of(demoAdmin, demoTeacherUser, demoStudentUser));

        // 5. Demo Teacher & Subjects
        Subject subDsa = ensureSubject("CS301", "Data Structures & Algorithms", bscCs.getId(), csDept.getId(), 3, 4);
        Subject subDbms = ensureSubject("CS302", "Database Management Systems", bscCs.getId(), csDept.getId(), 3, 4);
        Subject subSe = ensureSubject("CS303", "Software Architecture", bscCs.getId(), csDept.getId(), 3, 3);
        Subject subMgmt = ensureSubject("BA201", "Organizational Behavior", bba.getId(), baDept.getId(), 2, 3);

        Teacher demoTeacher = new Teacher();
        demoTeacher.setId(new ObjectId());
        demoTeacher.setUserId(demoTeacherUser.getId());
        demoTeacher.setEmployeeId("TCH-DEMO-01");
        demoTeacher.setFirstName("Elena");
        demoTeacher.setLastName("Carter");
        demoTeacher.setEmail("demo.teacher@edusphere.edu");
        demoTeacher.setPhone("+1-555-0140");
        demoTeacher.setDepartmentId(csDept.getId());
        demoTeacher.setQualification("Ph.D. in Computer Science");
        demoTeacher.setSpecialization("Distributed Databases & Algorithms");
        demoTeacher.setAssignedSubjectIds(List.of(subDsa.getId(), subDbms.getId(), subSe.getId()));
        demoTeacher.setJoiningDate(LocalDate.of(2022, 9, 1));
        demoTeacher.setDemo(true);
        demoTeacher.setActive(true);
        demoTeacher.setCreatedAt(now);
        demoTeacher.setUpdatedAt(now);
        database.getCollection(MongoSchemaManager.TEACHERS, Teacher.class).insertOne(demoTeacher);

        // Assign demo teacher to subjects
        MongoCollection<Subject> subjectCol = database.getCollection(MongoSchemaManager.SUBJECTS, Subject.class);
        for (Subject s : List.of(subDsa, subDbms, subSe)) {
            subjectCol.updateOne(Filters.eq("_id", s.getId()),
                    new org.bson.Document("$set", new org.bson.Document("teacherId", demoTeacher.getId())));
        }

        // 6. Two Classes assigned to Demo Teacher
        ClassSection classA = createClass("CS-3A", bscCs.getId(), csDept.getId(), ay.getId(), 3, "A", demoTeacher.getId(), 40, now);
        ClassSection classB = createClass("CS-3B", bscCs.getId(), csDept.getId(), ay.getId(), 3, "B", demoTeacher.getId(), 40, now);
        database.getCollection(MongoSchemaManager.CLASSES, ClassSection.class).insertMany(List.of(classA, classB));

        // 7. 16 Students across the 2 classes (8 in CS-3A including demo.student, 8 in CS-3B)
        String[][] sampleNames = {
                {"Alex", "Rivera", "Male"},
                {"Maya", "Lin", "Female"},
                {"Liam", "O'Connor", "Male"},
                {"Sofia", "Patel", "Female"},
                {"Noah", "Kim", "Male"},
                {"Chloe", "Bennett", "Female"},
                {"Ethan", "Morales", "Male"},
                {"Zara", "Hassan", "Female"},
                {"Lucas", "Wright", "Male"},
                {"Aria", "Nakamura", "Female"},
                {"Mason", "Brooks", "Male"},
                {"Nadia", "Kowalski", "Female"},
                {"Oliver", "Singh", "Male"},
                {"Hannah", "Alvarez", "Female"},
                {"Caleb", "Foster", "Male"},
                {"Emma", "Johansson", "Female"}
        };

        List<Student> students = new ArrayList<>();
        List<Enrollment> enrollments = new ArrayList<>();
        List<User> extraStudentUsers = new ArrayList<>();

        for (int i = 0; i < sampleNames.length; i++) {
            boolean inClassA = i < 8;
            ClassSection targetClass = inClassA ? classA : classB;
            String first = sampleNames[i][0];
            String last = sampleNames[i][1];
            String gender = sampleNames[i][2];
            String roll = String.format("CS2026-%03d", i + 1);

            ObjectId linkedUserId;
            if (i == 0) {
                linkedUserId = demoStudentUser.getId();
            } else {
                User stuUser = createUser(
                        "demo.stu." + (i + 1),
                        "Student@123",
                        (first + "." + last + "@student.edusphere.edu").toLowerCase().replace("'", ""),
                        first + " " + last,
                        Role.STUDENT,
                        true,
                        now
                );
                extraStudentUsers.add(stuUser);
                linkedUserId = stuUser.getId();
            }

            Student st = new Student();
            st.setId(new ObjectId());
            st.setUserId(linkedUserId);
            st.setRollNumber(roll);
            st.setFirstName(first);
            st.setLastName(last);
            st.setEmail(i == 0 ? "demo.student@edusphere.edu"
                    : (first + "." + last + "@student.edusphere.edu").toLowerCase().replace("'", ""));
            st.setPhone(String.format("+1-555-02%02d", i + 10));
            st.setDateOfBirth(LocalDate.of(2005, (i % 12) + 1, (i % 25) + 1));
            st.setGender(gender);
            st.setAddress((100 + i * 7) + " Campus Drive, Tech Park");
            st.setDepartmentId(csDept.getId());
            st.setCourseId(bscCs.getId());
            st.setClassId(targetClass.getId());
            st.setAcademicYearId(ay.getId());
            st.setGuardian(new Guardian(
                    last + " Guardian",
                    "Parent",
                    String.format("+1-555-08%02d", i + 10),
                    "guardian." + last.toLowerCase().replace("'", "") + "@mail.com",
                    (100 + i * 7) + " Campus Drive, Tech Park"
            ));
            st.setEnrollmentHistory(List.of(
                    new EnrollmentRecord(ay.getName(), bscCs.getName(), targetClass.getName(), 3, "ACTIVE", LocalDate.of(2026, 8, 5))
            ));
            st.setDemo(true);
            st.setActive(true);
            st.setCreatedAt(now);
            st.setUpdatedAt(now);
            students.add(st);

            Enrollment en = new Enrollment();
            en.setId(new ObjectId());
            en.setStudentId(st.getId());
            en.setClassId(targetClass.getId());
            en.setCourseId(bscCs.getId());
            en.setAcademicYearId(ay.getId());
            en.setSemester(3);
            en.setEnrolledDate(LocalDate.of(2026, 8, 5));
            en.setStatus("ACTIVE");
            en.setDemo(true);
            enrollments.add(en);
        }

        usersCol.insertMany(extraStudentUsers);
        database.getCollection(MongoSchemaManager.STUDENTS, Student.class).insertMany(students);
        database.getCollection(MongoSchemaManager.ENROLLMENTS, Enrollment.class).insertMany(enrollments);

        // 8. Attendance records for the past 10 school days
        List<Attendance> attendanceList = new ArrayList<>();
        LocalDate baseDate = LocalDate.now().minusDays(12);
        for (int day = 0; day < 10; day++) {
            LocalDate date = baseDate.plusDays(day);
            for (int i = 0; i < students.size(); i++) {
                Student st = students.get(i);
                Attendance att = new Attendance();
                att.setId(new ObjectId());
                att.setStudentId(st.getId());
                att.setClassId(st.getClassId());
                att.setSubjectId(day % 2 == 0 ? subDsa.getId() : subDbms.getId());
                att.setDate(date);
                // Keep Alex Rivera (index 0) at 90% attendance, some others lower to showcase low-attendance alerts
                AttendanceStatus status;
                if (i == 0) {
                    status = (day == 4) ? AttendanceStatus.LATE : AttendanceStatus.PRESENT;
                } else if (i % 5 == 0 && day >= 6) {
                    status = AttendanceStatus.ABSENT;
                } else if ((i + day) % 7 == 0) {
                    status = AttendanceStatus.ABSENT;
                } else {
                    status = AttendanceStatus.PRESENT;
                }
                att.setStatus(status);
                att.setMarkedByUserId(demoTeacherUser.getId());
                att.setRemarks(status == AttendanceStatus.LATE ? "Arrived 5 mins late" : "");
                att.setDemo(true);
                att.setCreatedAt(now);
                att.setUpdatedAt(now);
                attendanceList.add(att);
            }
        }
        database.getCollection(MongoSchemaManager.ATTENDANCE, Attendance.class).insertMany(attendanceList);

        // 9. Exams & Marks
        Exam midtermA = createExam("Midterm Examination 2026", "MIDTERM", bscCs.getId(), classA.getId(), ay.getId(), 3, LocalDate.now().minusDays(15), 100, 40, now);
        Exam midtermB = createExam("Midterm Examination 2026", "MIDTERM", bscCs.getId(), classB.getId(), ay.getId(), 3, LocalDate.now().minusDays(15), 100, 40, now);
        database.getCollection(MongoSchemaManager.EXAMS, Exam.class).insertMany(List.of(midtermA, midtermB));

        List<Mark> marksList = new ArrayList<>();
        List<Subject> csSubjects = List.of(subDsa, subDbms, subSe);
        for (int i = 0; i < students.size(); i++) {
            Student st = students.get(i);
            Exam exam = i < 8 ? midtermA : midtermB;
            for (int sIdx = 0; sIdx < csSubjects.size(); sIdx++) {
                Subject subj = csSubjects.get(sIdx);
                double score = Math.min(98.0, 66.0 + ((i * 5 + sIdx * 7) % 31));
                if (i == 0) {
                    score = switch (sIdx) {
                        case 0 -> 92.0;
                        case 1 -> 88.0;
                        default -> 85.0;
                    };
                }
                marksList.add(buildMark(st.getId(), exam.getId(), subj.getId(), st.getClassId(), score, 100.0, demoTeacherUser.getId(), now));
            }
        }
        database.getCollection(MongoSchemaManager.MARKS, Mark.class).insertMany(marksList);

        // 10. Timetable entries for CS-3A and CS-3B
        List<TimetableEntry> timetable = List.of(
                createSlot(classA.getId(), subDsa.getId(), demoTeacher.getId(), ay.getId(), "MONDAY", "09:00", "10:00", "Room 301", now),
                createSlot(classA.getId(), subDbms.getId(), demoTeacher.getId(), ay.getId(), "TUESDAY", "10:15", "11:15", "Lab 2", now),
                createSlot(classA.getId(), subSe.getId(), demoTeacher.getId(), ay.getId(), "WEDNESDAY", "09:00", "10:00", "Room 301", now),
                createSlot(classA.getId(), subDsa.getId(), demoTeacher.getId(), ay.getId(), "THURSDAY", "11:30", "12:30", "Room 304", now),
                createSlot(classA.getId(), subDbms.getId(), demoTeacher.getId(), ay.getId(), "FRIDAY", "09:00", "10:00", "Lab 2", now),
                createSlot(classB.getId(), subDsa.getId(), demoTeacher.getId(), ay.getId(), "MONDAY", "10:15", "11:15", "Room 302", now),
                createSlot(classB.getId(), subDbms.getId(), demoTeacher.getId(), ay.getId(), "WEDNESDAY", "10:15", "11:15", "Lab 1", now),
                createSlot(classB.getId(), subSe.getId(), demoTeacher.getId(), ay.getId(), "FRIDAY", "10:15", "11:15", "Room 302", now)
        );
        database.getCollection(MongoSchemaManager.TIMETABLE, TimetableEntry.class).insertMany(timetable);

        // 11. Fee Structure & Payments
        FeeStructure sem3Fee = new FeeStructure();
        sem3Fee.setId(new ObjectId());
        sem3Fee.setName("B.Sc. CS Semester 3 Tuition & Lab Fee");
        sem3Fee.setCourseId(bscCs.getId());
        sem3Fee.setAcademicYearId(ay.getId());
        sem3Fee.setSemester(3);
        sem3Fee.setTuitionFee(2200.0);
        sem3Fee.setLibraryFee(150.0);
        sem3Fee.setLabFee(300.0);
        sem3Fee.setExamFee(100.0);
        sem3Fee.setOtherFee(50.0);
        sem3Fee.recalculateTotal();
        sem3Fee.setDueDate(LocalDate.now().plusDays(20));
        sem3Fee.setDemo(true);
        sem3Fee.setCreatedAt(now);
        database.getCollection(MongoSchemaManager.FEES, FeeStructure.class).insertOne(sem3Fee);

        List<Payment> payments = new ArrayList<>();
        // Demo student Alex Rivera paid 2000 out of 2800 (800 pending)
        payments.add(createPayment("RCPT-2026-1001", students.get(0).getId(), sem3Fee.getId(), 2000.0, "CARD", "PARTIAL", "TXN-DEMO-8841", demoAdmin.getId(), now.minusSeconds(86400L * 10)));
        payments.add(createPayment("RCPT-2026-1002", students.get(1).getId(), sem3Fee.getId(), 2800.0, "BANK_TRANSFER", "PAID", "TXN-DEMO-8842", demoAdmin.getId(), now.minusSeconds(86400L * 8)));
        payments.add(createPayment("RCPT-2026-1003", students.get(2).getId(), sem3Fee.getId(), 1400.0, "ONLINE", "PARTIAL", "TXN-DEMO-8843", demoAdmin.getId(), now.minusSeconds(86400L * 5)));
        database.getCollection(MongoSchemaManager.PAYMENTS, Payment.class).insertMany(payments);

        // 12. Announcements
        Announcement a1 = new Announcement();
        a1.setId(new ObjectId());
        a1.setTitle("Semester 3 Lab Project Submissions");
        a1.setContent("Please upload your MongoDB & JavaFX project architecture proposals by Friday 5:00 PM.");
        a1.setTargetRole("STUDENT");
        a1.setTargetClassId(classA.getId());
        a1.setTargetDepartmentId(csDept.getId());
        a1.setAuthorUserId(demoTeacherUser.getId());
        a1.setAuthorName("Dr. Elena Carter");
        a1.setPriority("IMPORTANT");
        a1.setPinned(true);
        a1.setDemo(true);
        a1.setCreatedAt(now.minusSeconds(86400L * 2));

        Announcement a2 = new Announcement();
        a2.setId(new ObjectId());
        a2.setTitle("Midterm Grade Review Window Open");
        a2.setContent("Students can review their midterm scripts during office hours (Mon-Wed, 2:00 PM - 4:00 PM).");
        a2.setTargetRole("ALL");
        a2.setAuthorUserId(demoAdmin.getId());
        a2.setAuthorName("Morgan Vance (Demo Admin)");
        a2.setPriority("NORMAL");
        a2.setPinned(false);
        a2.setDemo(true);
        a2.setCreatedAt(now.minusSeconds(3600L * 12));
        database.getCollection(MongoSchemaManager.ANNOUNCEMENTS, Announcement.class).insertMany(List.of(a1, a2));

        // 12A. Learn Videos
        List<LearnVideo> videos = List.of(
                createVideo("Trees, Graphs & Shortest Paths (Dijkstra)",
                        "Visual walkthrough of BFS, DFS, and priority-queue Dijkstra implementation in Java.",
                        subDsa.getId(), classA.getId(), demoTeacher.getId(), "Dr. Elena Carter",
                        "https://www.youtube.com/watch?v=GazC3A4OQTE", 28, now.minusSeconds(86400L * 4)),
                createVideo("MongoDB Aggregation & Indexing Deep Dive",
                        "Designing compound indexes, $jsonSchema validation, and POJO codecs.",
                        subDbms.getId(), classA.getId(), demoTeacher.getId(), "Dr. Elena Carter",
                        "https://www.youtube.com/watch?v=-56x56UppqQ", 35, now.minusSeconds(86400L * 2)),
                createVideo("Layered MVC + Service Architecture in JavaFX",
                        "Structuring controllers, services, repositories, and clean separation of concerns.",
                        subSe.getId(), classB.getId(), demoTeacher.getId(), "Dr. Elena Carter",
                        "https://www.youtube.com/watch?v=1ab7R1A3xP0", 24, now.minusSeconds(86400L))
        );
        database.getCollection(MongoSchemaManager.LEARN_VIDEOS, LearnVideo.class).insertMany(videos);

        // 13. Initial Audit Log
        AuditLog seedLog = new AuditLog();
        seedLog.setId(new ObjectId());
        seedLog.setUsername("SYSTEM");
        seedLog.setRole("SYSTEM");
        seedLog.setAction("SEED_DEMO_DATA");
        seedLog.setModule("SYSTEM");
        seedLog.setDetails("Initialized demo dataset with 2 classes and 16 students.");
        seedLog.setDemo(true);
        seedLog.setTimestamp(now);
        database.getCollection(MongoSchemaManager.AUDIT_LOGS, AuditLog.class).insertOne(seedLog);

        LOG.info("Seeded demo accounts, 2 classes, 16 students, attendance, marks, timetable, fees, and announcements.");
    }

    private AcademicYear ensureAcademicYear(String name, LocalDate start, LocalDate end) {
        MongoCollection<AcademicYear> col = database.getCollection(MongoSchemaManager.ACADEMIC_YEARS, AcademicYear.class);
        AcademicYear existing = col.find(Filters.eq("name", name)).first();
        if (existing != null) {
            return existing;
        }
        AcademicYear ay = new AcademicYear();
        ay.setId(new ObjectId());
        ay.setName(name);
        ay.setStartDate(start);
        ay.setEndDate(end);
        ay.setCurrent(true);
        ay.setActive(true);
        col.insertOne(ay);
        return ay;
    }

    private Department ensureDepartment(String code, String name, String desc) {
        MongoCollection<Department> col = database.getCollection(MongoSchemaManager.DEPARTMENTS, Department.class);
        Department existing = col.find(Filters.eq("code", code)).first();
        if (existing != null) {
            return existing;
        }
        Department dept = new Department();
        dept.setId(new ObjectId());
        dept.setCode(code);
        dept.setName(name);
        dept.setDescription(desc);
        dept.setActive(true);
        dept.setCreatedAt(Instant.now());
        col.insertOne(dept);
        return dept;
    }

    private Course ensureCourse(String code, String name, ObjectId deptId, int semesters, int credits) {
        MongoCollection<Course> col = database.getCollection(MongoSchemaManager.COURSES, Course.class);
        Course existing = col.find(Filters.eq("code", code)).first();
        if (existing != null) {
            return existing;
        }
        Course course = new Course();
        course.setId(new ObjectId());
        course.setCode(code);
        course.setName(name);
        course.setDepartmentId(deptId);
        course.setDurationSemesters(semesters);
        course.setTotalCredits(credits);
        course.setDescription(name + " undergraduate program");
        course.setActive(true);
        course.setCreatedAt(Instant.now());
        col.insertOne(course);
        return course;
    }

    private Subject ensureSubject(String code, String name, ObjectId courseId, ObjectId deptId, int semester, int credits) {
        MongoCollection<Subject> col = database.getCollection(MongoSchemaManager.SUBJECTS, Subject.class);
        Subject existing = col.find(Filters.eq("code", code)).first();
        if (existing != null) {
            return existing;
        }
        Subject subject = new Subject();
        subject.setId(new ObjectId());
        subject.setCode(code);
        subject.setName(name);
        subject.setCourseId(courseId);
        subject.setDepartmentId(deptId);
        subject.setSemester(semester);
        subject.setCredits(credits);
        subject.setActive(true);
        subject.setCreatedAt(Instant.now());
        col.insertOne(subject);
        return subject;
    }

    private User createUser(String username, String password, String email, String fullName, Role role, boolean demo, Instant now) {
        User u = new User();
        u.setId(new ObjectId());
        u.setUsername(username);
        u.setPasswordHash(PasswordUtil.hash(password));
        u.setEmail(email);
        u.setFullName(fullName);
        u.setRole(role);
        u.setActive(true);
        u.setLocked(false);
        u.setFailedLoginAttempts(0);
        u.setMustChangePassword(false);
        u.setDemo(demo);
        u.setCreatedAt(now);
        u.setUpdatedAt(now);
        return u;
    }

    private ClassSection createClass(String name, ObjectId courseId, ObjectId deptId, ObjectId ayId,
                                     int semester, String section, ObjectId teacherId, int capacity, Instant now) {
        ClassSection cs = new ClassSection();
        cs.setId(new ObjectId());
        cs.setName(name);
        cs.setCourseId(courseId);
        cs.setDepartmentId(deptId);
        cs.setAcademicYearId(ayId);
        cs.setSemester(semester);
        cs.setSection(section);
        cs.setClassTeacherId(teacherId);
        cs.setCapacity(capacity);
        cs.setDemo(true);
        cs.setActive(true);
        cs.setCreatedAt(now);
        return cs;
    }

    private Exam createExam(String name, String type, ObjectId courseId, ObjectId classId, ObjectId ayId,
                            int semester, LocalDate date, double maxMarks, double passingMarks, Instant now) {
        Exam exam = new Exam();
        exam.setId(new ObjectId());
        exam.setName(name);
        exam.setExamType(type);
        exam.setCourseId(courseId);
        exam.setClassId(classId);
        exam.setAcademicYearId(ayId);
        exam.setSemester(semester);
        exam.setExamDate(date);
        exam.setMaxMarks(maxMarks);
        exam.setPassingMarks(passingMarks);
        exam.setDemo(true);
        exam.setCreatedAt(now);
        return exam;
    }

    private Mark buildMark(ObjectId studentId, ObjectId examId, ObjectId subjectId, ObjectId classId,
                           double obtained, double max, ObjectId enteredBy, Instant now) {
        double pct = (obtained / max) * 100.0;
        String grade;
        double gp;
        if (pct >= 90) {
            grade = "A+";
            gp = 4.0;
        } else if (pct >= 80) {
            grade = "A";
            gp = 3.7;
        } else if (pct >= 70) {
            grade = "B+";
            gp = 3.3;
        } else if (pct >= 60) {
            grade = "B";
            gp = 3.0;
        } else if (pct >= 50) {
            grade = "C";
            gp = 2.0;
        } else if (pct >= 40) {
            grade = "D";
            gp = 1.0;
        } else {
            grade = "F";
            gp = 0.0;
        }

        Mark mark = new Mark();
        mark.setId(new ObjectId());
        mark.setStudentId(studentId);
        mark.setExamId(examId);
        mark.setSubjectId(subjectId);
        mark.setClassId(classId);
        mark.setMarksObtained(obtained);
        mark.setMaxMarks(max);
        mark.setPercentage(Math.round(pct * 100.0) / 100.0);
        mark.setGrade(grade);
        mark.setGradePoint(gp);
        mark.setEnteredByUserId(enteredBy);
        mark.setRemarks(pct >= 85 ? "Excellent performance" : "Satisfactory");
        mark.setDemo(true);
        mark.setCreatedAt(now);
        mark.setUpdatedAt(now);
        return mark;
    }

    private TimetableEntry createSlot(ObjectId classId, ObjectId subjectId, ObjectId teacherId, ObjectId ayId,
                                      String day, String start, String end, String room, Instant now) {
        TimetableEntry entry = new TimetableEntry();
        entry.setId(new ObjectId());
        entry.setClassId(classId);
        entry.setSubjectId(subjectId);
        entry.setTeacherId(teacherId);
        entry.setAcademicYearId(ayId);
        entry.setDayOfWeek(day);
        entry.setStartTime(start);
        entry.setEndTime(end);
        entry.setRoom(room);
        entry.setDemo(true);
        entry.setCreatedAt(now);
        return entry;
    }

    private Payment createPayment(String receipt, ObjectId studentId, ObjectId feeId, double amount,
                                  String method, String status, String txnRef, ObjectId collectedBy, Instant paidAt) {
        Payment p = new Payment();
        p.setId(new ObjectId());
        p.setReceiptNumber(receipt);
        p.setStudentId(studentId);
        p.setFeeId(feeId);
        p.setAmountPaid(amount);
        p.setPaymentMethod(method);
        p.setStatus(status);
        p.setTransactionRef(txnRef);
        p.setCollectedByUserId(collectedBy);
        p.setPaidAt(paidAt);
        p.setRemarks("Seeded demo payment");
        p.setDemo(true);
        return p;
    }

    private LearnVideo createVideo(String title, String description, ObjectId subjectId, ObjectId classId,
                                   ObjectId teacherId, String teacherName, String url, int durationMins, Instant now) {
        LearnVideo v = new LearnVideo();
        v.setId(new ObjectId());
        v.setTitle(title);
        v.setDescription(description);
        v.setSubjectId(subjectId);
        v.setClassId(classId);
        v.setTeacherId(teacherId);
        v.setTeacherName(teacherName);
        v.setVideoUrl(url);
        v.setDurationMinutes(durationMins);
        v.setDemo(true);
        v.setCreatedAt(now);
        return v;
    }
}
