package com.edusphere.sms.repository;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.Mark;
import com.mongodb.MongoException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOptions;
import com.mongodb.client.model.Sorts;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;

import java.util.List;

/**
 * Repository for {@link Mark} documents in {@code marks}.
 */
public class MarkRepository extends BaseRepository<Mark> {

    protected MarkRepository() {
        super();
    }

    public MarkRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.MARKS, Mark.class);
    }

    public MarkRepository(MongoCollection<Mark> collection) {
        super(collection);
    }

    public void upsertMark(Mark mark) {
        try {
            Bson key = Filters.and(
                    Filters.eq("studentId", mark.getStudentId()),
                    Filters.eq("examId", mark.getExamId()),
                    Filters.eq("subjectId", mark.getSubjectId())
            );
            Mark existing = collection.find(key).first();
            if (existing != null) {
                mark.setId(existing.getId());
                mark.setCreatedAt(existing.getCreatedAt());
            } else if (mark.getId() == null) {
                mark.setId(new ObjectId());
            }
            collection.replaceOne(key, mark, new ReplaceOptions().upsert(true));
        } catch (MongoException e) {
            throw new DatabaseException("Failed to save mark entry", e);
        }
    }

    public List<Mark> findByStudent(ObjectId studentId) {
        return findByFilter(Filters.eq("studentId", studentId), Sorts.descending("createdAt"), 0, 500);
    }

    public List<Mark> findByExam(ObjectId examId) {
        return findByFilter(Filters.eq("examId", examId), Sorts.descending("percentage"), 0, 1000);
    }

    public List<Mark> findByExamAndSubject(ObjectId examId, ObjectId subjectId) {
        return findByFilter(
                Filters.and(Filters.eq("examId", examId), Filters.eq("subjectId", subjectId)),
                Sorts.descending("marksObtained"), 0, 500);
    }
}
