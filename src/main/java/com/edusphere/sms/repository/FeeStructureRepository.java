package com.edusphere.sms.repository;

import com.edusphere.sms.model.FeeStructure;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import org.bson.Document;
import org.bson.types.ObjectId;

import java.util.List;

/**
 * Repository for {@link FeeStructure} documents in {@code fees}.
 */
public class FeeStructureRepository extends BaseRepository<FeeStructure> {

    protected FeeStructureRepository() {
        super();
    }

    public FeeStructureRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.FEES, FeeStructure.class);
    }

    public FeeStructureRepository(MongoCollection<FeeStructure> collection) {
        super(collection);
    }

    public List<FeeStructure> findByCourse(ObjectId courseId) {
        return findByFilter(Filters.eq("courseId", courseId), Sorts.ascending("semester"), 0, 100);
    }

    public List<FeeStructure> findAllSorted() {
        return findByFilter(new Document(), Sorts.descending("createdAt"), 0, 200);
    }
}
