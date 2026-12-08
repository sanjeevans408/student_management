package com.edusphere.sms.repository;

import com.edusphere.sms.model.Exam;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import org.bson.Document;
import org.bson.types.ObjectId;

import java.util.List;

/**
 * Repository for {@link Exam} documents in {@code exams}.
 */
public class ExamRepository extends BaseRepository<Exam> {

    protected ExamRepository() {
        super();
    }

    public ExamRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.EXAMS, Exam.class);
    }

    public ExamRepository(MongoCollection<Exam> collection) {
        super(collection);
    }

    public List<Exam> findByClassIds(List<ObjectId> classIds) {
        if (classIds == null || classIds.isEmpty()) {
            return List.of();
        }
        return findByFilter(Filters.in("classId", classIds), Sorts.descending("examDate"), 0, 500);
    }

    public List<Exam> findAllSorted() {
        return findByFilter(new Document(), Sorts.descending("examDate"), 0, 500);
    }
}
