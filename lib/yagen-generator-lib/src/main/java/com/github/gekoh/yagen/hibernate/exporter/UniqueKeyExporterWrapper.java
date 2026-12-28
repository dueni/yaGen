package com.github.gekoh.yagen.hibernate.exporter;

import com.github.gekoh.yagen.hibernate.DdlPatchHelper;
import org.hibernate.boot.Metadata;
import org.hibernate.boot.model.relational.SqlStringGenerationContext;
import org.hibernate.mapping.UniqueKey;
import org.hibernate.tool.schema.spi.Exporter;

public class UniqueKeyExporterWrapper implements Exporter<UniqueKey>  {

    private final Exporter<UniqueKey> delegate;

    public UniqueKeyExporterWrapper(Exporter<UniqueKey> delegate) {
        this.delegate = delegate;
    }

    @Override
    public String[] getSqlCreateStrings(UniqueKey constraint, Metadata metadata, SqlStringGenerationContext context) {
        return DdlPatchHelper.afterConstraintSqlString(true, constraint, metadata, delegate.getSqlCreateStrings(constraint, metadata, context));
    }

    @Override
    public String[] getSqlDropStrings(UniqueKey constraint, Metadata metadata, SqlStringGenerationContext context) {
        return DdlPatchHelper.afterConstraintSqlString(false, constraint, metadata, delegate.getSqlDropStrings(constraint, metadata, context));
    }
}
