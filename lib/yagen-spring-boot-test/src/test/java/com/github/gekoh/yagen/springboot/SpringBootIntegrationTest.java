package com.github.gekoh.yagen.springboot;

import com.github.gekoh.yagen.api.TemporalEntity;
import io.hypersistence.utils.hibernate.type.json.JsonBinaryType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Id;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Table;
import org.hibernate.annotations.Type;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(classes = SpringBootIntegrationTest.Application.class, properties = {
        "spring.datasource.url=jdbc:hsqldb:mem:yagen_boot",
        "spring.datasource.username=sa",
        "spring.jpa.hibernate.ddl-auto=create",
        "spring.jpa.properties.hibernate.hbm2ddl.halt_on_error=true",
        "spring.jpa.properties.hibernate.schema_management_tool=com.github.gekoh.yagen.hibernate.schema.SchemaManagementToolWrapper"
})
class SpringBootIntegrationTest {
    @SpringBootApplication
    static class Application {
    }

    @PersistenceContext
    private EntityManager entityManager;
    @Autowired
    private TransactionTemplate transactions;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void createsHistoryAndPersistsJackson3Json() {
        var dialect = entityManager.getEntityManagerFactory().unwrap(SessionFactoryImplementor.class)
                .getJdbcServices().getDialect();
        int[] databaseVersion = jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<int[]>) connection ->
                new int[]{connection.getMetaData().getDatabaseMajorVersion(), connection.getMetaData().getDatabaseMinorVersion()});
        assertEquals(databaseVersion[0], dialect.getVersion().getMajor());
        assertEquals(databaseVersion[1], dialect.getVersion().getMinor());
        transactions.executeWithoutResult(status -> entityManager.persist(new BootRecord("one", "first")));
        transactions.executeWithoutResult(status -> {
            BootRecord record = entityManager.find(BootRecord.class, "one");
            assertEquals("first", record.payload.get("value"));
            record.payload.put("value", "second");
        });
        transactions.executeWithoutResult(status -> {
            BootRecord record = entityManager.find(BootRecord.class, "one");
            assertEquals("second", record.payload.get("value"));
            entityManager.remove(record);
        });
        assertEquals(1, countHistory("I"));
        assertEquals(1, countHistory("U"));
        assertEquals(1, countHistory("D"));
    }

    private int countHistory(String operation) {
        return jdbc.queryForObject("select count(*) from BOOT_RECORD_HST where operation = ?", Integer.class, operation);
    }

    @Entity
    @Table(name = "BOOT_RECORD")
    @com.github.gekoh.yagen.api.Table(shortName = "BR")
    @TemporalEntity(historyTableName = "BOOT_RECORD_HST")
    public static class BootRecord {
        @Id
        private String id;
        @Type(JsonBinaryType.class)
        @Column(name = "payload", columnDefinition = "jsonb", nullable = false)
        private Map<String, Object> payload = new HashMap<>();

        protected BootRecord() {
        }

        BootRecord(String id, String value) {
            this.id = id;
            payload.put("value", value);
        }
    }

    @Entity
    @com.github.gekoh.yagen.api.Generated
    @Table(name = "BOOT_RECORD_HST")
    @com.github.gekoh.yagen.api.Table(shortName = "BRH")
    public static class BootRecordHst {
        @Id
        @Column(name = "hst_uuid", length = 32)
        private String id;
    }
}
