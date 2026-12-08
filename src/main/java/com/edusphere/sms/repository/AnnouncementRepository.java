package com.edusphere.sms.repository;

import com.edusphere.sms.model.Announcement;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Sorts;
import org.bson.Document;

import java.util.List;

/**
 * Repository for {@link Announcement} documents in {@code announcements}.
 */
public class AnnouncementRepository extends BaseRepository<Announcement> {

    protected AnnouncementRepository() {
        super();
    }

    public AnnouncementRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.ANNOUNCEMENTS, Announcement.class);
    }

    public AnnouncementRepository(MongoCollection<Announcement> collection) {
        super(collection);
    }

    public List<Announcement> findAllSorted() {
        return findByFilter(
                new Document(),
                Sorts.orderBy(Sorts.descending("pinned"), Sorts.descending("createdAt")),
                0,
                200
        );
    }
}
