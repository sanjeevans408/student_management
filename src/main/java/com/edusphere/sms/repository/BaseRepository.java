package com.edusphere.sms.repository;

import com.edusphere.sms.config.DatabaseException;
import com.mongodb.MongoException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Generic base MongoDB repository using typed {@link Filters} and POJO codec support.
 *
 * @param <T> the POJO entity type
 */
public abstract class BaseRepository<T> {

    protected final MongoCollection<T> collection;

    protected BaseRepository() {
        this.collection = null;
    }

    protected BaseRepository(MongoDatabase database, String collectionName, Class<T> entityClass) {
        this.collection = database.getCollection(collectionName, entityClass);
    }

    protected BaseRepository(MongoCollection<T> collection) {
        this.collection = collection;
    }

    public Optional<T> findById(ObjectId id) {
        if (id == null) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(collection.find(Filters.eq("_id", id)).first());
        } catch (MongoException e) {
            throw new DatabaseException("Failed to fetch record by id", e);
        }
    }

    public List<T> findAll() {
        try {
            return collection.find().into(new ArrayList<>());
        } catch (MongoException e) {
            throw new DatabaseException("Failed to list records", e);
        }
    }

    public List<T> findByFilter(Bson filter) {
        try {
            return collection.find(filter).into(new ArrayList<>());
        } catch (MongoException e) {
            throw new DatabaseException("Failed to query records", e);
        }
    }

    public List<T> findByFilter(Bson filter, Bson sort, int skip, int limit) {
        try {
            var iterable = collection.find(filter);
            if (sort != null) {
                iterable = iterable.sort(sort);
            }
            if (skip > 0) {
                iterable = iterable.skip(skip);
            }
            if (limit > 0) {
                iterable = iterable.limit(limit);
            }
            return iterable.into(new ArrayList<>());
        } catch (MongoException e) {
            throw new DatabaseException("Failed to query sorted/paged records", e);
        }
    }

    public long count(Bson filter) {
        try {
            return filter == null ? collection.countDocuments() : collection.countDocuments(filter);
        } catch (MongoException e) {
            throw new DatabaseException("Failed to count records", e);
        }
    }

    public T insert(T entity) {
        try {
            collection.insertOne(entity);
            return entity;
        } catch (MongoException e) {
            throw new DatabaseException("Failed to insert record: " + e.getMessage(), e);
        }
    }

    public void replace(ObjectId id, T entity) {
        try {
            collection.replaceOne(Filters.eq("_id", id), entity);
        } catch (MongoException e) {
            throw new DatabaseException("Failed to update record: " + e.getMessage(), e);
        }
    }

    public boolean deleteById(ObjectId id) {
        if (id == null) {
            return false;
        }
        try {
            return collection.deleteOne(Filters.eq("_id", id)).getDeletedCount() > 0;
        } catch (MongoException e) {
            throw new DatabaseException("Failed to delete record: " + e.getMessage(), e);
        }
    }
}
