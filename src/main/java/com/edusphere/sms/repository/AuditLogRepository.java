package com.edusphere.sms.repository;

import com.edusphere.sms.model.AuditLog;
import com.edusphere.sms.util.ValidationUtil;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import org.bson.Document;
import org.bson.conversions.Bson;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Repository for {@link AuditLog} documents in {@code audit_logs}.
 */
public class AuditLogRepository extends BaseRepository<AuditLog> {

    protected AuditLogRepository() {
        super();
    }

    public AuditLogRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.AUDIT_LOGS, AuditLog.class);
    }

    public AuditLogRepository(MongoCollection<AuditLog> collection) {
        super(collection);
    }

    public List<AuditLog> search(String usernameOrAction, String moduleFilter, Boolean demoOnly, int limit) {
        List<Bson> filters = new ArrayList<>();
        if (usernameOrAction != null && !usernameOrAction.isBlank()) {
            Pattern p = ValidationUtil.safeCaseInsensitiveContains(usernameOrAction);
            filters.add(Filters.or(
                    Filters.regex("username", p),
                    Filters.regex("action", p),
                    Filters.regex("details", p)
            ));
        }
        if (moduleFilter != null && !moduleFilter.isBlank() && !"ALL".equalsIgnoreCase(moduleFilter)) {
            filters.add(Filters.eq("module", moduleFilter));
        }
        if (Boolean.TRUE.equals(demoOnly)) {
            filters.add(Filters.eq("demo", true));
        }
        Bson combined = filters.isEmpty() ? new Document() : Filters.and(filters);
        return findByFilter(combined, Sorts.descending("timestamp"), 0, limit > 0 ? limit : 200);
    }
}
