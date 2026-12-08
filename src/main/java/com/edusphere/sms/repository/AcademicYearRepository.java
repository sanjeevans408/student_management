package com.edusphere.sms.repository;

import com.edusphere.sms.model.AcademicYear;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.Updates;
import org.bson.types.ObjectId;

import java.util.List;
import java.util.Optional;

/**
 * Repository for {@link AcademicYear} documents in {@code academic_years}.
 */
public class AcademicYearRepository extends BaseRepository<AcademicYear> {

    protected AcademicYearRepository() {
        super();
    }

    public AcademicYearRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.ACADEMIC_YEARS, AcademicYear.class);
    }

    public AcademicYearRepository(MongoCollection<AcademicYear> collection) {
        super(collection);
    }

    public Optional<AcademicYear> findByName(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(collection.find(Filters.eq("name", name.trim())).first());
    }

    public Optional<AcademicYear> findCurrent() {
        return Optional.ofNullable(collection.find(Filters.eq("current", true)).first());
    }

    public void markCurrent(ObjectId academicYearId) {
        collection.updateMany(new org.bson.Document(), Updates.set("current", false));
        collection.updateOne(Filters.eq("_id", academicYearId), Updates.set("current", true));
    }

    public List<AcademicYear> findAllSorted() {
        return findByFilter(new org.bson.Document(), Sorts.descending("startDate"), 0, 100);
    }
}
