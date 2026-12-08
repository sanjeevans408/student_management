package com.edusphere.sms.repository;

import com.edusphere.sms.model.Enrollment;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import org.bson.types.ObjectId;

import java.util.List;

/**
 * Repository for {@link Enrollment} documents in {@code enrollments}.
 */
public class EnrollmentRepository extends BaseRepository<Enrollment> {

    protected EnrollmentRepository() {
        super();
    }

    public EnrollmentRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.ENROLLMENTS, Enrollment.class);
    }

    public EnrollmentRepository(MongoCollection<Enrollment> collection) {
        super(collection);
    }

    public List<Enrollment> findByStudent(ObjectId studentId) {
        return findByFilter(Filters.eq("studentId", studentId), Sorts.descending("enrolledDate"), 0, 100);
    }

    public List<Enrollment> findByClass(ObjectId classId) {
        return findByFilter(Filters.eq("classId", classId), Sorts.ascending("enrolledDate"), 0, 500);
    }
}
