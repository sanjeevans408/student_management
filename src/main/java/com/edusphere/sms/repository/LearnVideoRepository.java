package com.edusphere.sms.repository;

import com.edusphere.sms.model.LearnVideo;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import org.bson.Document;
import org.bson.types.ObjectId;

import java.util.List;

/**
 * Repository for {@link LearnVideo} documents in {@code learn_videos}.
 */
public class LearnVideoRepository extends BaseRepository<LearnVideo> {

    protected LearnVideoRepository() {
        super();
    }

    public LearnVideoRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.LEARN_VIDEOS, LearnVideo.class);
    }

    public LearnVideoRepository(MongoCollection<LearnVideo> collection) {
        super(collection);
    }

    public List<LearnVideo> findByClassId(ObjectId classId) {
        return findByFilter(Filters.eq("classId", classId), Sorts.descending("createdAt"), 0, 200);
    }

    public List<LearnVideo> findByTeacherId(ObjectId teacherId) {
        return findByFilter(Filters.eq("teacherId", teacherId), Sorts.descending("createdAt"), 0, 200);
    }

    public List<LearnVideo> findAllSorted() {
        return findByFilter(new Document(), Sorts.descending("createdAt"), 0, 300);
    }
}
