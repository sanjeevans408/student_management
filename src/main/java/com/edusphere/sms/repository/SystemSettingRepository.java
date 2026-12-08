package com.edusphere.sms.repository;

import com.edusphere.sms.config.DatabaseException;
import com.edusphere.sms.model.SystemSetting;
import com.mongodb.MongoException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOptions;

import java.util.Optional;

/**
 * Repository for {@link SystemSetting} documents in {@code settings}.
 */
public class SystemSettingRepository extends BaseRepository<SystemSetting> {

    public static final String DEFAULT_KEY = "SYSTEM_CONFIG";

    protected SystemSettingRepository() {
        super();
    }

    public SystemSettingRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.SETTINGS, SystemSetting.class);
    }

    public SystemSettingRepository(MongoCollection<SystemSetting> collection) {
        super(collection);
    }

    public Optional<SystemSetting> findDefaultConfig() {
        try {
            return Optional.ofNullable(collection.find(Filters.eq("key", DEFAULT_KEY)).first());
        } catch (MongoException e) {
            throw new DatabaseException("Failed to load system settings", e);
        }
    }

    public void saveConfig(SystemSetting setting) {
        try {
            setting.setKey(DEFAULT_KEY);
            collection.replaceOne(
                    Filters.eq("key", DEFAULT_KEY),
                    setting,
                    new ReplaceOptions().upsert(true)
            );
        } catch (MongoException e) {
            throw new DatabaseException("Failed to save system settings", e);
        }
    }
}
