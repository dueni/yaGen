package com.github.gekoh.yagen.hibernate.schema;

import com.github.gekoh.yagen.hibernate.DDLEnhancerAware;
import com.github.gekoh.yagen.hibernate.exporter.ForeignKeyExporterWrapper;
import com.github.gekoh.yagen.hibernate.exporter.UniqueKeyExporterWrapper;
import com.github.gekoh.yagen.util.DBHelper;
import org.hibernate.boot.Metadata;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.dialect.DatabaseVersion;
import org.hibernate.dialect.PostgreSQLDialect;
import org.hibernate.tool.schema.TargetType;
import org.hibernate.tool.schema.spi.SchemaManagementTool;
import org.hibernate.tool.schema.spi.ScriptTargetOutput;
import org.hibernate.tool.schema.spi.TargetDescriptor;
import org.junit.Test;

import java.util.Collections;
import java.util.EnumSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class SchemaManagementIntegrationTest {
    @Test
    public void preservesExplicitDialectInstanceVersion() {
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", new PostgreSQLDialect(DatabaseVersion.make(16, 2)))
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .applySetting("hibernate.schema_management_tool", SchemaManagementToolWrapper.class.getName())
                .build();
        try {
            DatabaseVersion version = new MetadataSources(registry).buildMetadata().getDatabase().getDialect().getVersion();
            assertEquals(16, version.getMajor());
            assertEquals(2, version.getMinor());
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    @Test
    public void initializesDialectAndExposesHibernate7Operations() {
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.HSQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .applySetting("hibernate.schema_management_tool", SchemaManagementToolWrapper.class.getName())
                .applySetting("yagen.test.setting", "configured")
                .build();
        try {
            Metadata metadata = new MetadataSources(registry).buildMetadata();
            assertEquals("configured", DBHelper.getConfigurationValues(metadata).get("yagen.test.setting"));
            assertEquals("legacy", DBHelper.getConfigurationValues(metadata).get("hibernate.column_ordering_strategy"));

            SchemaManagementTool tool = registry.getService(SchemaManagementTool.class);
            assertTrue(tool instanceof SchemaManagementToolWrapper);
            assertNotNull(tool.getSchemaPopulator(Collections.emptyMap()));
            assertNotNull(tool.getSequenceSynchronizer(Collections.emptyMap()));

            DDLEnhancerAware dialect = (DDLEnhancerAware) metadata.getDatabase().getDialect();
            assertTrue(metadata.getDatabase().getDialect().getUniqueKeyExporter() instanceof UniqueKeyExporterWrapper);
            assertTrue(metadata.getDatabase().getDialect().getForeignKeyExporter() instanceof ForeignKeyExporterWrapper);
            tool.getSchemaCreator(Collections.emptyMap()).doCreation(metadata, null, null, null, new TargetDescriptor() {
                @Override
                public EnumSet<TargetType> getTargetTypes() {
                    return EnumSet.noneOf(TargetType.class);
                }

                @Override
                public ScriptTargetOutput getScriptTargetOutput() {
                    return null;
                }
            });
            assertNotNull(dialect.getDDLEnhancer());
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }
}
