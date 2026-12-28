package com.github.gekoh.yagen.hibernate.exporter;

import org.hibernate.boot.Metadata;
import org.hibernate.boot.model.relational.SqlStringGenerationContext;
import org.hibernate.mapping.ForeignKey;
import org.hibernate.mapping.UniqueKey;
import org.hibernate.tool.schema.spi.Exporter;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;

public class ConstraintExporterWrapperTest {
    @Test
    public void uniqueKeyDropDelegatesToDropExporter() {
        Exporter<UniqueKey> exporter = new UniqueKeyExporterWrapper(new TestExporter<>());
        assertArrayEquals(new String[]{"drop"}, exporter.getSqlDropStrings(null, null, null));
    }

    @Test
    public void foreignKeyDropDelegatesToDropExporter() {
        Exporter<ForeignKey> exporter = new ForeignKeyExporterWrapper(new TestExporter<>());
        assertArrayEquals(new String[]{"drop"}, exporter.getSqlDropStrings(null, null, null));
    }

    private static class TestExporter<T extends org.hibernate.boot.model.relational.Exportable> implements Exporter<T> {
        @Override
        public String[] getSqlCreateStrings(T object, Metadata metadata, SqlStringGenerationContext context) {
            return new String[]{"create"};
        }

        @Override
        public String[] getSqlDropStrings(T object, Metadata metadata, SqlStringGenerationContext context) {
            return new String[]{"drop"};
        }
    }
}
