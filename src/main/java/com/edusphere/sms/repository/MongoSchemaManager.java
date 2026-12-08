package com.edusphere.sms.repository;

import com.mongodb.MongoCommandException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.CreateCollectionOptions;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.ValidationAction;
import com.mongodb.client.model.ValidationLevel;
import com.mongodb.client.model.ValidationOptions;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Ensures all required MongoDB collections, {@code $jsonSchema} validators,
 * unique indexes, compound indexes, and TTL indexes exist in {@code student_management}.
 */
public class MongoSchemaManager {

    private static final Logger LOG = LoggerFactory.getLogger(MongoSchemaManager.class);

    public static final String USERS = "users";
    public static final String STUDENTS = "students";
    public static final String TEACHERS = "teachers";
    public static final String DEPARTMENTS = "departments";
    public static final String COURSES = "courses";
    public static final String SUBJECTS = "subjects";
    public static final String ACADEMIC_YEARS = "academic_years";
    public static final String CLASSES = "classes";
    public static final String ENROLLMENTS = "enrollments";
    public static final String ATTENDANCE = "attendance";
    public static final String EXAMS = "exams";
    public static final String MARKS = "marks";
    public static final String TIMETABLE = "timetable";
    public static final String FEES = "fees";
    public static final String PAYMENTS = "payments";
    public static final String ANNOUNCEMENTS = "announcements";
    public static final String LEARN_VIDEOS = "learn_videos";
    public static final String AUDIT_LOGS = "audit_logs";
    public static final String SETTINGS = "settings";
    public static final String DEMO_SESSIONS = "demo_sessions";

    private static final List<String> ALL_COLLECTIONS = List.of(
            USERS, STUDENTS, TEACHERS, DEPARTMENTS, COURSES, SUBJECTS,
            ACADEMIC_YEARS, CLASSES, ENROLLMENTS, ATTENDANCE, EXAMS, MARKS,
            TIMETABLE, FEES, PAYMENTS, ANNOUNCEMENTS, LEARN_VIDEOS, AUDIT_LOGS, SETTINGS, DEMO_SESSIONS
    );

    private final MongoDatabase database;

    public MongoSchemaManager(MongoDatabase database) {
        this.database = database;
    }

    /**
     * Initializes collections, applies {@code $jsonSchema} validation rules on key
     * collections, and creates all required indexes idempotently.
     */
    public void initializeSchema() {
        Set<String> existing = database.listCollectionNames().into(new HashSet<>());

        for (String name : ALL_COLLECTIONS) {
            Document validator = getSchemaValidator(name);
            if (!existing.contains(name)) {
                if (validator != null) {
                    ValidationOptions validationOptions = new ValidationOptions()
                            .validator(validator)
                            .validationLevel(ValidationLevel.MODERATE)
                            .validationAction(ValidationAction.ERROR);
                    database.createCollection(name, new CreateCollectionOptions().validationOptions(validationOptions));
                } else {
                    database.createCollection(name);
                }
                LOG.info("Created collection '{}'", name);
            } else if (validator != null) {
                applyCollModValidator(name, validator);
            }
        }

        createIndexes();
        LOG.info("MongoDB schema validation and indexes verified across {} collections.", ALL_COLLECTIONS.size());
    }

    private void applyCollModValidator(String collectionName, Document validator) {
        try {
            Document cmd = new Document("collMod", collectionName)
                    .append("validator", validator)
                    .append("validationLevel", "moderate")
                    .append("validationAction", "error");
            database.runCommand(cmd);
        } catch (MongoCommandException e) {
            LOG.warn("Could not apply collMod validator on '{}': {}", collectionName, e.getMessage());
        }
    }

    private void createIndexes() {
        // users
        MongoCollection<Document> users = database.getCollection(USERS);
        users.createIndex(Indexes.ascending("username"), new IndexOptions().unique(true).name("uq_users_username"));
        users.createIndex(Indexes.ascending("email"), new IndexOptions().name("idx_users_email"));
        users.createIndex(Indexes.ascending("role", "active"), new IndexOptions().name("idx_users_role_active"));

        // students
        MongoCollection<Document> students = database.getCollection(STUDENTS);
        students.createIndex(Indexes.ascending("rollNumber"), new IndexOptions().unique(true).name("uq_students_rollNumber"));
        students.createIndex(Indexes.ascending("userId"), new IndexOptions().name("idx_students_userId"));
        students.createIndex(Indexes.ascending("classId", "active"), new IndexOptions().name("idx_students_class_active"));
        students.createIndex(Indexes.ascending("departmentId", "courseId"), new IndexOptions().name("idx_students_dept_course"));

        // teachers
        MongoCollection<Document> teachers = database.getCollection(TEACHERS);
        teachers.createIndex(Indexes.ascending("employeeId"), new IndexOptions().unique(true).name("uq_teachers_employeeId"));
        teachers.createIndex(Indexes.ascending("userId"), new IndexOptions().name("idx_teachers_userId"));
        teachers.createIndex(Indexes.ascending("departmentId"), new IndexOptions().name("idx_teachers_dept"));

        // departments, courses, subjects, academic_years
        database.getCollection(DEPARTMENTS).createIndex(Indexes.ascending("code"), new IndexOptions().unique(true).name("uq_departments_code"));
        database.getCollection(COURSES).createIndex(Indexes.ascending("code"), new IndexOptions().unique(true).name("uq_courses_code"));
        database.getCollection(SUBJECTS).createIndex(Indexes.ascending("code"), new IndexOptions().unique(true).name("uq_subjects_code"));
        database.getCollection(SUBJECTS).createIndex(Indexes.ascending("courseId", "semester"), new IndexOptions().name("idx_subjects_course_sem"));
        database.getCollection(ACADEMIC_YEARS).createIndex(Indexes.ascending("name"), new IndexOptions().unique(true).name("uq_academic_years_name"));

        // classes & enrollments
        database.getCollection(CLASSES).createIndex(
                Indexes.compoundIndex(Indexes.ascending("name"), Indexes.ascending("academicYearId")),
                new IndexOptions().unique(true).name("uq_classes_name_year"));
        database.getCollection(ENROLLMENTS).createIndex(
                Indexes.compoundIndex(Indexes.ascending("studentId"), Indexes.ascending("classId"), Indexes.ascending("academicYearId")),
                new IndexOptions().unique(true).name("uq_enrollments_student_class_year"));

        // attendance
        MongoCollection<Document> attendance = database.getCollection(ATTENDANCE);
        attendance.createIndex(
                Indexes.compoundIndex(Indexes.ascending("studentId"), Indexes.ascending("date"), Indexes.ascending("subjectId")),
                new IndexOptions().unique(true).name("uq_attendance_student_date_subject"));
        attendance.createIndex(
                Indexes.compoundIndex(Indexes.ascending("classId"), Indexes.ascending("date")),
                new IndexOptions().name("idx_attendance_class_date"));

        // exams & marks
        database.getCollection(EXAMS).createIndex(
                Indexes.compoundIndex(Indexes.ascending("classId"), Indexes.ascending("examDate")),
                new IndexOptions().name("idx_exams_class_date"));
        MongoCollection<Document> marks = database.getCollection(MARKS);
        marks.createIndex(
                Indexes.compoundIndex(Indexes.ascending("studentId"), Indexes.ascending("examId"), Indexes.ascending("subjectId")),
                new IndexOptions().unique(true).name("uq_marks_student_exam_subject"));
        marks.createIndex(
                Indexes.compoundIndex(Indexes.ascending("examId"), Indexes.ascending("classId")),
                new IndexOptions().name("idx_marks_exam_class"));

        // timetable
        MongoCollection<Document> timetable = database.getCollection(TIMETABLE);
        timetable.createIndex(
                Indexes.compoundIndex(Indexes.ascending("classId"), Indexes.ascending("dayOfWeek"), Indexes.ascending("startTime")),
                new IndexOptions().name("idx_timetable_class_slot"));
        timetable.createIndex(
                Indexes.compoundIndex(Indexes.ascending("teacherId"), Indexes.ascending("dayOfWeek"), Indexes.ascending("startTime")),
                new IndexOptions().name("idx_timetable_teacher_slot"));

        // fees & payments
        database.getCollection(FEES).createIndex(
                Indexes.compoundIndex(Indexes.ascending("courseId"), Indexes.ascending("academicYearId"), Indexes.ascending("semester")),
                new IndexOptions().name("idx_fees_course_year_sem"));
        MongoCollection<Document> payments = database.getCollection(PAYMENTS);
        payments.createIndex(Indexes.ascending("receiptNumber"), new IndexOptions().unique(true).name("uq_payments_receipt"));
        payments.createIndex(
                Indexes.compoundIndex(Indexes.ascending("studentId"), Indexes.ascending("feeId")),
                new IndexOptions().name("idx_payments_student_fee"));

        // announcements, learn_videos, audit_logs, settings
        database.getCollection(ANNOUNCEMENTS).createIndex(
                Indexes.compoundIndex(Indexes.descending("pinned"), Indexes.descending("createdAt")),
                new IndexOptions().name("idx_announcements_pinned_created"));
        database.getCollection(LEARN_VIDEOS).createIndex(
                Indexes.compoundIndex(Indexes.ascending("classId"), Indexes.descending("createdAt")),
                new IndexOptions().name("idx_learn_videos_class_created"));
        database.getCollection(AUDIT_LOGS).createIndex(
                Indexes.descending("timestamp"),
                new IndexOptions().name("idx_audit_logs_timestamp"));
        database.getCollection(AUDIT_LOGS).createIndex(
                Indexes.compoundIndex(Indexes.ascending("username"), Indexes.descending("timestamp")),
                new IndexOptions().name("idx_audit_logs_user_ts"));
        database.getCollection(SETTINGS).createIndex(Indexes.ascending("key"), new IndexOptions().unique(true).name("uq_settings_key"));

        // demo_sessions TTL index: expires automatically when expiresAt <= current UTC time
        MongoCollection<Document> demoSessions = database.getCollection(DEMO_SESSIONS);
        demoSessions.createIndex(Indexes.ascending("sessionToken"), new IndexOptions().unique(true).name("uq_demo_sessions_token"));
        demoSessions.createIndex(
                Indexes.ascending("expiresAt"),
                new IndexOptions().expireAfter(0L, TimeUnit.SECONDS).name("ttl_demo_sessions_expiresAt"));
    }

    /**
     * Returns {@code $jsonSchema} validation documents for key collections.
     */
    private Document getSchemaValidator(String collection) {
        return switch (collection) {
            case USERS -> jsonSchema(
                    List.of("username", "passwordHash", "fullName", "role", "active"),
                    new Document()
                            .append("username", prop("string", "Unique login username").append("minLength", 3))
                            .append("passwordHash", prop("string", "BCrypt hash"))
                            .append("email", prop("string", "Email address"))
                            .append("fullName", prop("string", "Display name").append("minLength", 1))
                            .append("role", new Document("enum", Arrays.asList("ADMIN", "TEACHER", "STUDENT")))
                            .append("active", prop("bool", "Account active flag"))
                            .append("locked", prop("bool", "Account lock flag"))
                            .append("failedLoginAttempts", prop("int", "Failed login counter").append("minimum", 0))
                            .append("mustChangePassword", prop("bool", "Force password change flag"))
                            .append("demo", prop("bool", "Demo account flag"))
            );
            case STUDENTS -> jsonSchema(
                    List.of("rollNumber", "firstName", "lastName", "email", "active"),
                    new Document()
                            .append("userId", prop("objectId", "Linked user _id"))
                            .append("rollNumber", prop("string", "Unique student roll number").append("minLength", 2))
                            .append("firstName", prop("string", "First name").append("minLength", 1))
                            .append("lastName", prop("string", "Last name").append("minLength", 1))
                            .append("email", prop("string", "Student email"))
                            .append("phone", prop("string", "Contact phone"))
                            .append("departmentId", prop("objectId", "Department reference"))
                            .append("courseId", prop("objectId", "Course reference"))
                            .append("classId", prop("objectId", "Class reference"))
                            .append("guardian", new Document("bsonType", "object")
                                    .append("properties", new Document()
                                            .append("name", prop("string", "Guardian name"))
                                            .append("relationship", prop("string", "Relationship"))
                                            .append("phone", prop("string", "Guardian phone"))))
                            .append("demo", prop("bool", "Demo student flag"))
                            .append("active", prop("bool", "Active flag"))
            );
            case TEACHERS -> jsonSchema(
                    List.of("employeeId", "firstName", "lastName", "email", "active"),
                    new Document()
                            .append("userId", prop("objectId", "Linked user _id"))
                            .append("employeeId", prop("string", "Unique employee ID"))
                            .append("firstName", prop("string", "First name"))
                            .append("lastName", prop("string", "Last name"))
                            .append("email", prop("string", "Email"))
                            .append("departmentId", prop("objectId", "Department reference"))
                            .append("assignedSubjectIds", new Document("bsonType", "array"))
                            .append("demo", prop("bool", "Demo teacher flag"))
                            .append("active", prop("bool", "Active flag"))
            );
            case ATTENDANCE -> jsonSchema(
                    List.of("studentId", "classId", "date", "status"),
                    new Document()
                            .append("studentId", prop("objectId", "Student _id"))
                            .append("classId", prop("objectId", "Class _id"))
                            .append("subjectId", prop("objectId", "Subject _id"))
                            .append("date", prop("date", "Attendance date"))
                            .append("status", new Document("enum", Arrays.asList("PRESENT", "ABSENT", "LATE", "EXCUSED")))
                            .append("demo", prop("bool", "Demo record flag"))
            );
            case MARKS -> jsonSchema(
                    List.of("studentId", "examId", "subjectId", "marksObtained", "maxMarks"),
                    new Document()
                            .append("studentId", prop("objectId", "Student _id"))
                            .append("examId", prop("objectId", "Exam _id"))
                            .append("subjectId", prop("objectId", "Subject _id"))
                            .append("classId", prop("objectId", "Class _id"))
                            .append("marksObtained", prop("number", "Score obtained").append("minimum", 0))
                            .append("maxMarks", prop("number", "Maximum marks").append("minimum", 1))
                            .append("percentage", prop("number", "Calculated percentage"))
                            .append("grade", prop("string", "Letter grade"))
                            .append("gradePoint", prop("number", "GPA grade point"))
                            .append("demo", prop("bool", "Demo record flag"))
            );
            case PAYMENTS -> jsonSchema(
                    List.of("receiptNumber", "studentId", "feeId", "amountPaid", "paymentMethod", "status"),
                    new Document()
                            .append("receiptNumber", prop("string", "Unique receipt number"))
                            .append("studentId", prop("objectId", "Student _id"))
                            .append("feeId", prop("objectId", "Fee structure _id"))
                            .append("amountPaid", prop("number", "Amount paid").append("minimum", 0))
                            .append("paymentMethod", new Document("enum", Arrays.asList("CASH", "CARD", "BANK_TRANSFER", "UPI", "ONLINE")))
                            .append("status", new Document("enum", Arrays.asList("PAID", "PARTIAL", "REFUNDED")))
                            .append("demo", prop("bool", "Demo record flag"))
            );
            case AUDIT_LOGS -> jsonSchema(
                    List.of("username", "action", "module", "timestamp"),
                    new Document()
                            .append("username", prop("string", "Actor username"))
                            .append("action", prop("string", "Action name"))
                            .append("module", prop("string", "Module name"))
                            .append("demo", prop("bool", "Demo session action flag"))
                            .append("timestamp", prop("date", "Event UTC timestamp"))
            );
            default -> null;
        };
    }

    private Document jsonSchema(List<String> required, Document properties) {
        return new Document("$jsonSchema", new Document()
                .append("bsonType", "object")
                .append("required", required)
                .append("properties", properties));
    }

    private Document prop(String bsonType, String description) {
        return new Document("bsonType", bsonType).append("description", description);
    }
}
