package com.libra.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.libra.service.DatabaseHealthProbe.DatabaseHealthResult;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;

class MongoDatabaseHealthProbeTest {

    @Test
    void returnsDownImmediatelyWhenUriIsUnconfigured() {
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        MongoDatabaseHealthProbe probe = new MongoDatabaseHealthProbe(
                mongoTemplate,
                "mongodb://unconfigured.invalid:27017/libra_db");

        DatabaseHealthResult result = probe.checkDatabaseHealth();

        assertFalse(result.reachable());
        assertTrue(result.message().contains("MONGODB_URI"));
        verifyNoInteractions(mongoTemplate);
    }

    @Test
    void returnsUpWhenPingCommandSucceeds() {
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        when(mongoTemplate.executeCommand(any(Document.class)))
                .thenReturn(new Document("ok", 1.0d));

        MongoDatabaseHealthProbe probe = new MongoDatabaseHealthProbe(
                mongoTemplate,
                "mongodb+srv://user:pass@libracluster.example.mongodb.net/libra_db");

        DatabaseHealthResult result = probe.checkDatabaseHealth();

        assertTrue(result.reachable());
    }

    @Test
    void hidesConnectionDetailsWhenMongoPingThrows() {
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        when(mongoTemplate.executeCommand(any(Document.class)))
                .thenThrow(new RuntimeException("Timed out connecting to secret-cluster:27017"));

        MongoDatabaseHealthProbe probe = new MongoDatabaseHealthProbe(
                mongoTemplate,
                "mongodb+srv://user:secretpass@libracluster.example.mongodb.net/libra_db");

        DatabaseHealthResult result = probe.checkDatabaseHealth();

        assertFalse(result.reachable());
        assertFalse(result.message().contains("secret-cluster"));
        assertFalse(result.message().contains("secretpass"));
    }
}
