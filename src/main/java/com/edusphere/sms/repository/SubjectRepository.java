package com.edusphere.sms.repository;

import com.edusphere.sms.model.Subject;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import org.bson.types.ObjectId;

import java.util.List;
import java.util.Optional;

/**
 * Repository for {@link Subject} documents in {@code subjects}.
 */
public class SubjectRepository extends BaseRepository<Subject> {

    protected SubjectRepository() {
        super();
    }

    public SubjectRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.SUBJECTS, Subject.class);
    }

    public SubjectRepository(MongoCollection<Subject> collection) {
        super(collection);
    }

    public Optional<Subject> findByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(collection.find(Filters.eq("code", code.trim().toUpperCase())).first());
    }

    public List<Subject> findByCourse(ObjectId courseId) {
        return findByFilter(Filters.eq("courseId", courseId), Sorts.ascending("semester", "code"), 0, 500);
    }

    public List<Subject> findByTeacher(ObjectId teacherId) {
        return findByFilter(Filters.eq("teacherId", teacherId), Sorts.ascending("code"), 0, 500);
    }

    public List<Subject> findAllSorted() {
        return findByFilter(new org.bson.Document(), Sorts.ascending("code"), 0, 500);
    }
}
