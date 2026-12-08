package com.edusphere.sms.repository;

import com.edusphere.sms.model.TimetableEntry;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import org.bson.Document;
import org.bson.types.ObjectId;

import java.util.List;

/**
 * Repository for {@link TimetableEntry} documents in {@code timetable}.
 */
public class TimetableRepository extends BaseRepository<TimetableEntry> {

    protected TimetableRepository() {
        super();
    }

    public TimetableRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.TIMETABLE, TimetableEntry.class);
    }

    public TimetableRepository(MongoCollection<TimetableEntry> collection) {
        super(collection);
    }

    public List<TimetableEntry> findByClass(ObjectId classId) {
        return findByFilter(Filters.eq("classId", classId),
                Sorts.ascending("dayOfWeek", "startTime"), 0, 200);
    }

    public List<TimetableEntry> findByTeacher(ObjectId teacherId) {
        return findByFilter(Filters.eq("teacherId", teacherId),
                Sorts.ascending("dayOfWeek", "startTime"), 0, 200);
    }

    public List<TimetableEntry> findByDay(String dayOfWeek) {
        return findByFilter(Filters.eq("dayOfWeek", dayOfWeek),
                Sorts.ascending("startTime"), 0, 500);
    }

    public List<TimetableEntry> findAllSorted() {
        return findByFilter(new Document(), Sorts.ascending("dayOfWeek", "startTime"), 0, 500);
    }
}
