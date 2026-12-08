package com.edusphere.sms.repository;

import com.edusphere.sms.model.Department;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;

import java.util.List;
import java.util.Optional;

/**
 * Repository for {@link Department} documents in {@code departments}.
 */
public class DepartmentRepository extends BaseRepository<Department> {

    protected DepartmentRepository() {
        super();
    }

    public DepartmentRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.DEPARTMENTS, Department.class);
    }

    public DepartmentRepository(MongoCollection<Department> collection) {
        super(collection);
    }

    public Optional<Department> findByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(collection.find(Filters.eq("code", code.trim().toUpperCase())).first());
    }

    public List<Department> findAllSorted() {
        return findByFilter(new org.bson.Document(), Sorts.ascending("name"), 0, 500);
    }
}
