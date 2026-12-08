package com.edusphere.sms.config;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.MongoException;
import com.mongodb.ServerApi;
import com.mongodb.ServerApiVersion;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;
import org.bson.codecs.configuration.CodecRegistries;
import org.bson.codecs.configuration.CodecRegistry;
import org.bson.codecs.pojo.PojoCodecProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.TimeUnit;

/**
 * Manages the singleton {@link MongoClient} and POJO-enabled {@link MongoDatabase}
 * connection to MongoDB Atlas with retry support.
 */
public final class MongoConfig {

    private static final Logger LOG = LoggerFactory.getLogger(MongoConfig.class);
    private static final int DEFAULT_MAX_RETRIES = 3;
    private static final long RETRY_DELAY_MS = 1500L;

    private static volatile MongoConfig instance;

    private MongoClient mongoClient;
    private MongoDatabase database;
    private CodecRegistry pojoCodecRegistry;

    private MongoConfig() {
    }

    public static MongoConfig getInstance() {
        if (instance == null) {
            synchronized (MongoConfig.class) {
                if (instance == null) {
                    instance = new MongoConfig();
                }
            }
        }
        return instance;
    }

    /**
     * Initializes the MongoDB Atlas connection and verifies connectivity with retries.
     *
     * @throws DatabaseException if the connection string is missing or Atlas is unreachable
     */
    public synchronized void connect() {
        if (mongoClient != null && isHealthy()) {
            return;
        }

        AppConfig config = AppConfig.getInstance();
        String uri = config.getMongoUri();
        if (uri == null || uri.isBlank() || uri.contains("<username>") || uri.contains("<password>")) {
            throw new DatabaseException(
                    "MongoDB Atlas connection string is not configured. "
                    + "Please set mongodb.uri in config.properties or MONGO_URI environment variable.");
        }

        this.pojoCodecRegistry = CodecRegistries.fromRegistries(
                MongoClientSettings.getDefaultCodecRegistry(),
                CodecRegistries.fromProviders(
                        PojoCodecProvider.builder()
                                .automatic(true)
                                .build()
                )
        );

        DatabaseException lastException = null;
        for (int attempt = 1; attempt <= DEFAULT_MAX_RETRIES; attempt++) {
            try {
                closeQuietly();

                ConnectionString connectionString = new ConnectionString(uri);
                MongoClientSettings settings = MongoClientSettings.builder()
                        .applyConnectionString(connectionString)
                        .serverApi(ServerApi.builder().version(ServerApiVersion.V1).build())
                        .codecRegistry(pojoCodecRegistry)
                        .applyToSocketSettings(builder ->
                                builder.connectTimeout(config.getConnectTimeoutMs(), TimeUnit.MILLISECONDS))
                        .applyToClusterSettings(builder ->
                                builder.serverSelectionTimeout(config.getServerSelectionTimeoutMs(), TimeUnit.MILLISECONDS))
                        .build();

                this.mongoClient = MongoClients.create(settings);
                this.database = mongoClient.getDatabase(config.getMongoDatabase())
                        .withCodecRegistry(pojoCodecRegistry);

                // Ping Atlas to confirm cluster reachability and credentials
                this.database.runCommand(new Document("ping", 1));
                LOG.info("Successfully connected to MongoDB Atlas database '{}'", config.getMongoDatabase());
                return;
            } catch (MongoException | IllegalArgumentException ex) {
                lastException = new DatabaseException(
                        "Unable to reach database (attempt " + attempt + "/" + DEFAULT_MAX_RETRIES + "): " + ex.getMessage(),
                        ex);
                LOG.warn("MongoDB connection attempt {}/{} failed: {}", attempt, DEFAULT_MAX_RETRIES, ex.getMessage());
                if (attempt < DEFAULT_MAX_RETRIES) {
                    try {
                        Thread.sleep(RETRY_DELAY_MS);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new DatabaseException("Database connection interrupted", ie);
                    }
                }
            }
        }

        closeQuietly();
        throw lastException != null
                ? lastException
                : new DatabaseException("Unable to reach database.");
    }

    /**
     * Checks if the active database connection responds to a ping command.
     */
    public boolean isHealthy() {
        if (database == null) {
            return false;
        }
        try {
            database.runCommand(new Document("ping", 1));
            return true;
        } catch (Exception e) {
            LOG.debug("Database health check failed: {}", e.getMessage());
            return false;
        }
    }

    public MongoDatabase getDatabase() {
        if (database == null) {
            connect();
        }
        return database;
    }

    public CodecRegistry getPojoCodecRegistry() {
        return pojoCodecRegistry;
    }

    public synchronized void close() {
        closeQuietly();
        LOG.info("MongoDB Atlas connection closed.");
    }

    private void closeQuietly() {
        if (mongoClient != null) {
            try {
                mongoClient.close();
            } catch (Exception ignored) {
            }
            mongoClient = null;
            database = null;
        }
    }
}
