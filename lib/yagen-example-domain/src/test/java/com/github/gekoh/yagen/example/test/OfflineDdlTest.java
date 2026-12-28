package com.github.gekoh.yagen.example.test;

import com.github.gekoh.yagen.ddl.CoreDDLGenerator;
import com.github.gekoh.yagen.ddl.DDLGenerator;
import com.github.gekoh.yagen.hibernate.DdlPatchHelper;
import com.github.gekoh.yagen.util.DBHelper;
import org.hibernate.boot.Metadata;
import org.hibernate.mapping.PersistentClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class OfflineDdlTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void preservesXmlOnlyMappings() {
        Metadata metadata = new DDLGenerator.SchemaExportHelper("offline-xml-mapping-test").createSchemaExportMetadata();
        try {
            PersistentClass entity = metadata.getEntityBinding(XmlMappedEntity.class.getName());
            assertNotNull(entity);
            assertEquals("XML_MAPPED_TABLE", entity.getTable().getName());
            assertEquals("XML_VALUE", entity.getProperty("value").getColumns().get(0).getName());
        } finally {
            metadata.getDatabase().getServiceRegistry().close();
        }
    }

    @Test
    public void reportsMissingMappingFile() {
        RuntimeException failure = assertThrows(RuntimeException.class,
                () -> new DDLGenerator.SchemaExportHelper("offline-missing-mapping-test").createSchemaExportMetadata());
        StringBuilder messages = new StringBuilder();
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            messages.append(cause.getMessage()).append('\n');
        }
        assertTrue(messages.toString().contains("missing-offline-mapping.orm.xml"));
    }

    @Test
    public void usesExplicitDialectInsteadOfMismatchedDriver() {
        Metadata metadata = new DDLGenerator.SchemaExportHelper("offline-mismatched-driver-test").createSchemaExportMetadata();
        try {
            DdlPatchHelper.initDialect(metadata);
            assertTrue(DBHelper.isOracle(metadata.getDatabase().getDialect()));
            assertFalse(DBHelper.isPostgres(metadata.getDatabase().getDialect()));
        } finally {
            metadata.getDatabase().getServiceRegistry().close();
        }
    }

    @Test
    public void generatesOracleDdlWithSelectedProfile() throws Exception {
        Path output = temporaryFolder.getRoot().toPath().resolve("schema.sql");
        DDLGenerator.Profile profile = CoreDDLGenerator.createProfileFrom(new String[]{
                "--profile-name", "addImportTimestampProfile",
                "--persistence-unit-name", "generation-unit",
                "--output-file", output.toString()
        });
        assertEquals("addImportTimestampProfile", profile.getName());
        CoreDDLGenerator.generateFrom(profile);

        String ddl = Files.readString(output).toLowerCase(Locale.ROOT);
        assertTrue(ddl.contains("create or replace function get_audit_user"));
        assertTrue(ddl.contains("authid current_user"));
        assertFalse(ddl.contains("create extension \"uuid-ossp\""));
        assertTrue(ddl.contains("create table aircraft_hst"));
        assertTrue(ddl.matches("(?s).*max_fuel_volume\\s+binary_double\\s+default null.*"));
        assertTrue(ddl.matches("(?s).*create table aircraft_hst\\s*\\([^;]*wing_span\\s+binary_float\\s*,.*"));
        assertTrue(ddl.contains("alter table aircraft_hst add import_timestamp"));
        assertTrue(ddl.contains("imp_board_book_v"));
    }

    public static class XmlMappedEntity {
        private Long id;
        private String value;
    }
}
