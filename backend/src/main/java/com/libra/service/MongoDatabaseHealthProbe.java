package com.libra.service;

import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * Executes a credential-safe MongoDB {@code ping} command when {@code MONGODB_URI} is configured.
 */
@Service
public class MongoDatabaseHealthProbe implements DatabaseHealthProbe {

    private static final Logger log = LoggerFactory.getLogger(MongoDatabaseHealthProbe.class);
    private static final String UNCONFIGURED_MARKER = "unconfigured.invalid";

    private final MongoTemplate mongoTemplate;
    private final String configuredMongoUri;

    public MongoDatabaseHealthProbe(
            MongoTemplate mongoTemplate,
            @Value("${spring.mongodb.uri:}") String configuredMongoUri) {
        this.mongoTemplate = mongoTemplate;
        this.configuredMongoUri = configuredMongoUri;
    }

    @Override
    public DatabaseHealthResult checkDatabaseHealth() {
        if (!StringUtils.hasText(configuredMongoUri) || configuredMongoUri.contains(UNCONFIGURED_MARKER)) {
            return DatabaseHealthResult.down(
                    "Database connectivity awaits MONGODB_URI environment variable configuration.");
        }

        try {
            Document result = mongoTemplate.executeCommand(new Document("ping", 1));
            Object okValue = result != null ? result.get("ok") : null;
            if (okValue instanceof Number number && number.doubleValue() == 1.0d) {
                return DatabaseHealthResult.up("MongoDB deployment is reachable.");
            }
            return DatabaseHealthResult.down("MongoDB ping returned an unexpected response.");
        } catch (RuntimeException ex) {
            log.warn("MongoDB ping failed ({})", ex.getClass().getSimpleName());
            return DatabaseHealthResult.down("MongoDB deployment is currently unreachable.");
        }
    }
}
