package com.edusphere.sms.repository;

import com.edusphere.sms.model.Student;
import com.edusphere.sms.util.ValidationUtil;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Repository for {@link Student} documents in {@code students}.
 */
public class StudentRepository extends BaseRepository<Student> {

    protected StudentRepository() {
        super();
    }

    public StudentRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.STUDENTS, Student.class);
    }

    public StudentRepository(MongoCollection<Student> collection) {
        super(collection);
    }

    public Optional<Student> findByUserId(ObjectId userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(collection.find(Filters.eq("userId", userId)).first());
    }

    public Optional<Student> findByRollNumber(String rollNumber) {
        if (rollNumber == null || rollNumber.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(collection.find(Filters.eq("rollNumber", rollNumber.trim())).first());
    }

    public List<Student> findByClassId(ObjectId classId) {
        return findByFilter(Filters.eq("classId", classId), Sorts.ascending("rollNumber"), 0, 500);
    }

    public List<Student> findByClassIds(List<ObjectId> classIds) {
        if (classIds == null || classIds.isEmpty()) {
            return List.of();
        }
        return findByFilter(Filters.in("classId", classIds), Sorts.ascending("rollNumber"), 0, 1000);
    }

    public List<Student> search(String query, ObjectId departmentId, ObjectId courseId, ObjectId classId, Boolean activeOnly) {
        List<Bson> filters = new ArrayList<>();
        if (query != null && !query.isBlank()) {
            Pattern p = ValidationUtil.safeCaseInsensitiveContains(query);
            filters.add(Filters.or(
                    Filters.regex("rollNumber", p),
                    Filters.regex("firstName", p),
                    Filters.regex("lastName", p),
                    Filters.regex("email", p),
                    Filters.regex("phone", p)
            ));
        }
        if (departmentId != null) {
            filters.add(Filters.eq("departmentId", departmentId));
        }
        if (courseId != null) {
            filters.add(Filters.eq("courseId", courseId));
        }
        if (classId != null) {
            filters.add(Filters.eq("classId", classId));
        }
        if (Boolean.TRUE.equals(activeOnly)) {
            filters.add(Filters.eq("active", true));
        }
        Bson combined = filters.isEmpty() ? new Document() : Filters.and(filters);
        return findByFilter(combined, Sorts.ascending("rollNumber"), 0, 1000);
    }
}
