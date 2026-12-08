package com.edusphere.sms.repository;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.Attendance;
import com.mongodb.MongoException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOptions;
import com.mongodb.client.model.Sorts;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Repository for {@link Attendance} documents in {@code attendance}.
 */
public class AttendanceRepository extends BaseRepository<Attendance> {

    protected AttendanceRepository() {
        super();
    }

    public AttendanceRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.ATTENDANCE, Attendance.class);
    }

    public AttendanceRepository(MongoCollection<Attendance> collection) {
        super(collection);
    }

    public void upsertAttendance(Attendance attendance) {
        try {
            List<Bson> keyFilters = new ArrayList<>();
            keyFilters.add(Filters.eq("studentId", attendance.getStudentId()));
            keyFilters.add(Filters.eq("date", attendance.getDate()));
            keyFilters.add(attendance.getSubjectId() != null
                    ? Filters.eq("subjectId", attendance.getSubjectId())
                    : Filters.eq("subjectId", null));
            Bson filter = Filters.and(keyFilters);
            Attendance existing = collection.find(filter).first();
            if (existing != null) {
                attendance.setId(existing.getId());
                attendance.setCreatedAt(existing.getCreatedAt());
            } else if (attendance.getId() == null) {
                attendance.setId(new ObjectId());
            }
            collection.replaceOne(filter, attendance, new ReplaceOptions().upsert(true));
        } catch (MongoException e) {
            throw new DatabaseException("Failed to save attendance record", e);
        }
    }

    public List<Attendance> findByClassAndDate(ObjectId classId, LocalDate date, ObjectId subjectId) {
        List<Bson> filters = new ArrayList<>();
        filters.add(Filters.eq("classId", classId));
        filters.add(Filters.eq("date", date));
        if (subjectId != null) {
            filters.add(Filters.eq("subjectId", subjectId));
        }
        return findByFilter(Filters.and(filters), Sorts.ascending("studentId"), 0, 500);
    }

    public List<Attendance> findByStudent(ObjectId studentId) {
        return findByFilter(Filters.eq("studentId", studentId), Sorts.descending("date"), 0, 1000);
    }

    public List<Attendance> findByClass(ObjectId classId) {
        return findByFilter(Filters.eq("classId", classId), Sorts.descending("date"), 0, 5000);
    }
}
