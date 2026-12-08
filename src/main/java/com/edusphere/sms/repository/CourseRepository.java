package com.edusphere.sms.repository;

import com.edusphere.sms.model.Course;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import org.bson.types.ObjectId;

import java.util.List;
import java.util.Optional;

/**
 * Repository for {@link Course} documents in {@code courses}.
 */
public class CourseRepository extends BaseRepository<Course> {

    protected CourseRepository() {
        super();
    }

    public CourseRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.COURSES, Course.class);
    }

    public CourseRepository(MongoCollection<Course> collection) {
        super(collection);
    }

    public Optional<Course> findByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(collection.find(Filters.eq("code", code.trim().toUpperCase())).first());
    }

    public List<Course> findByDepartment(ObjectId departmentId) {
        return findByFilter(Filters.eq("departmentId", departmentId), Sorts.ascending("name"), 0, 500);
    }

    public List<Course> findAllSorted() {
        return findByFilter(new org.bson.Document(), Sorts.ascending("name"), 0, 500);
    }
}
