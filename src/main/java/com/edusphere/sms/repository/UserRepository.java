package com.edusphere.sms.repository;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.Role;
import com.edusphere.sms.model.User;
import com.edusphere.sms.util.ValidationUtil;
import com.mongodb.MongoException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.Updates;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Repository for {@link User} documents in the {@code users} collection.
 */
public class UserRepository extends BaseRepository<User> {

    protected UserRepository() {
        super();
    }

    public UserRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.USERS, User.class);
    }

    public UserRepository(MongoCollection<User> collection) {
        super(collection);
    }

    public Optional<User> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(
                    collection.find(Filters.eq("username", username.trim())).first());
        } catch (MongoException e) {
            throw new DatabaseException("Failed to look up user by username", e);
        }
    }

    public List<User> search(String query, Role roleFilter) {
        List<Bson> filters = new ArrayList<>();
        if (query != null && !query.isBlank()) {
            Pattern p = ValidationUtil.safeCaseInsensitiveContains(query);
            filters.add(Filters.or(
                    Filters.regex("username", p),
                    Filters.regex("fullName", p),
                    Filters.regex("email", p)
            ));
        }
        if (roleFilter != null) {
            filters.add(Filters.eq("role", roleFilter.name()));
        }
        Bson combined = filters.isEmpty() ? new org.bson.Document() : Filters.and(filters);
        return findByFilter(combined, Sorts.ascending("username"), 0, 500);
    }

    public void recordFailedAttempt(ObjectId userId, int newCount, boolean lock) {
        try {
            collection.updateOne(
                    Filters.eq("_id", userId),
                    Updates.combine(
                            Updates.set("failedLoginAttempts", newCount),
                            Updates.set("locked", lock),
                            Updates.set("updatedAt", Instant.now())
                    )
            );
        } catch (MongoException e) {
            throw new DatabaseException("Failed to record failed login attempt", e);
        }
    }

    public void recordSuccessfulLogin(ObjectId userId) {
        try {
            Instant now = Instant.now();
            collection.updateOne(
                    Filters.eq("_id", userId),
                    Updates.combine(
                            Updates.set("failedLoginAttempts", 0),
                            Updates.set("lastLoginAt", now),
                            Updates.set("updatedAt", now)
                    )
            );
        } catch (MongoException e) {
            throw new DatabaseException("Failed to update login timestamp", e);
        }
    }

    public void updatePassword(ObjectId userId, String passwordHash, boolean mustChangePassword) {
        try {
            collection.updateOne(
                    Filters.eq("_id", userId),
                    Updates.combine(
                            Updates.set("passwordHash", passwordHash),
                            Updates.set("mustChangePassword", mustChangePassword),
                            Updates.set("updatedAt", Instant.now())
                    )
            );
        } catch (MongoException e) {
            throw new DatabaseException("Failed to update password", e);
        }
    }

    public void setLockState(ObjectId userId, boolean locked) {
        try {
            collection.updateOne(
                    Filters.eq("_id", userId),
                    Updates.combine(
                            Updates.set("locked", locked),
                            Updates.set("failedLoginAttempts", locked ? 5 : 0),
                            Updates.set("updatedAt", Instant.now())
                    )
            );
        } catch (MongoException e) {
            throw new DatabaseException("Failed to update account lock state", e);
        }
    }

    public void setActiveState(ObjectId userId, boolean active) {
        try {
            collection.updateOne(
                    Filters.eq("_id", userId),
                    Updates.combine(
                            Updates.set("active", active),
                            Updates.set("updatedAt", Instant.now())
                    )
            );
        } catch (MongoException e) {
            throw new DatabaseException("Failed to update active state", e);
        }
    }
}
