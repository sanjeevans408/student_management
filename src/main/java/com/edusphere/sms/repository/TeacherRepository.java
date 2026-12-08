package com.edusphere.sms.repository;

import com.edusphere.sms.model.Teacher;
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
 * Repository for {@link Teacher} documents in {@code teachers}.
 */
public class TeacherRepository extends BaseRepository<Teacher> {

    protected TeacherRepository() {
        super();
    }

    public TeacherRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.TEACHERS, Teacher.class);
    }

    public TeacherRepository(MongoCollection<Teacher> collection) {
        super(collection);
    }

    public Optional<Teacher> findByUserId(ObjectId userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(collection.find(Filters.eq("userId", userId)).first());
    }

    public Optional<Teacher> findByEmployeeId(String employeeId) {
        if (employeeId == null || employeeId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(collection.find(Filters.eq("employeeId", employeeId.trim())).first());
    }

    public List<Teacher> search(String query, ObjectId departmentId) {
        List<Bson> filters = new ArrayList<>();
        if (query != null && !query.isBlank()) {
            Pattern p = ValidationUtil.safeCaseInsensitiveContains(query);
            filters.add(Filters.or(
                    Filters.regex("employeeId", p),
                    Filters.regex("firstName", p),
                    Filters.regex("lastName", p),
                    Filters.regex("email", p),
                    Filters.regex("specialization", p)
            ));
        }
        if (departmentId != null) {
            filters.add(Filters.eq("departmentId", departmentId));
        }
        Bson combined = filters.isEmpty() ? new Document() : Filters.and(filters);
        return findByFilter(combined, Sorts.ascending("firstName", "lastName"), 0, 500);
    }
}
