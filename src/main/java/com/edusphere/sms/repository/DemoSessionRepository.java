package com.edusphere.sms.repository;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.DemoSession;
import com.mongodb.MongoException;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;

import java.time.Instant;
import java.util.Optional;

/**
 * Repository for TTL-backed {@link DemoSession} documents in {@code demo_sessions}.
 */
public class DemoSessionRepository extends BaseRepository<DemoSession> {

    protected DemoSessionRepository() {
        super();
    }

    public DemoSessionRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.DEMO_SESSIONS, DemoSession.class);
    }

    public Optional<DemoSession> findActiveByToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(collection.find(Filters.and(
                    Filters.eq("sessionToken", token),
                    Filters.gt("expiresAt", Instant.now())
            )).first());
        } catch (MongoException e) {
            throw new DatabaseException("Failed to verify demo session", e);
        }
    }

    public void deleteByToken(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        try {
            collection.deleteOne(Filters.eq("sessionToken", token));
        } catch (MongoException e) {
            throw new DatabaseException("Failed to remove demo session", e);
        }
    }
}
