package com.edusphere.sms.repository;

import com.edusphere.sms.model.ClassSection;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import org.bson.types.ObjectId;

import java.util.List;

/**
 * Repository for {@link ClassSection} documents in {@code classes}.
 */
public class ClassSectionRepository extends BaseRepository<ClassSection> {

    protected ClassSectionRepository() {
        super();
    }

    public ClassSectionRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.CLASSES, ClassSection.class);
    }

    public ClassSectionRepository(MongoCollection<ClassSection> collection) {
        super(collection);
    }

    public List<ClassSection> findByTeacher(ObjectId teacherId) {
        return findByFilter(Filters.eq("classTeacherId", teacherId), Sorts.ascending("name"), 0, 200);
    }

    public List<ClassSection> findByIds(List<ObjectId> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return findByFilter(Filters.in("_id", ids), Sorts.ascending("name"), 0, 200);
    }

    public List<ClassSection> findAllSorted() {
        return findByFilter(new org.bson.Document(), Sorts.ascending("name"), 0, 500);
    }
}
