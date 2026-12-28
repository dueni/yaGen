package com.github.gekoh.yagen.ddl;

import com.github.gekoh.yagen.api.AuditInfo;
import org.hibernate.dialect.OracleDialect;
import org.junit.Assert;
import org.junit.Test;

import java.util.Collection;
import java.util.regex.Pattern;

/**
 * @author Georg Kohlweiss
 */
public class CreateDDLTest {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(CreateDDLTest.class);

    @Test
    public void testModifyDdl() {
        DDLGenerator.Profile profile = new DDLGenerator.Profile("default");
        OracleDialect dialect = new OracleDialect();
        CreateDDL createDDL = new CreateDDL(profile, dialect);

        TableConfig.add(createDDL, "AMP_JOB_CONFIGS")
                .withTableAnnotation("AMPJC")
                .withTemporalEntityAnnotation()
                .withAuditableAnnotation();

        Collection<String> sql = createDDL.enhanceCreateTableDdl(dialect, "CREATE TABLE AMP_JOB_CONFIGS ( ID varchar2(36) NOT NULL, PRIORITY number(10) NOT NULL, MEMORY_USAGE_MB number(10) NOT NULL, CPU_USAGE number(3,1) NOT NULL, RETRY_MAX_COUNT number(10) NOT NULL, RETRY_DELAY_SECONDS number(10) constraint AMJC_retry_delay_seconds_NN NOT NULL, TIMEOUT_SECONDS number(10) NOT NULL, AUTO_TRANSACTIONAL number(1) NOT NULL, JOBS_ID varchar2(36) NOT NULL, constraint AJC_PK PRIMARY KEY (ID));");

        boolean historyTableCreated = false;
        boolean historyTriggerCreated = false;
        boolean auditTriggerCreated = false;
        boolean auditColumnsCreated = true;
        boolean hstConstraintNamed = false;
        boolean existingNnContraint = false;
        boolean existingPkContraint = false;

        for (String s : sql) {
            LOG.info(s);

            String lowerCase = s.toLowerCase();
            if (lowerCase.contains("AMP_JOB_CONFIGS_HST".toLowerCase())) {
                historyTableCreated = true;
            }
            if (lowerCase.contains("amp_job_configs_htr".toLowerCase())) {
                historyTriggerCreated = true;
                assertHtrUpdateInvalidatedAtSql(lowerCase);
            }
            if (lowerCase.contains("amp_job_configs_ATR".toLowerCase())) {
                auditTriggerCreated = true;
            }
            if (lowerCase.contains("create table ")) {
                if (auditColumnsCreated &&
                        lowerCase.contains(AuditInfo.CREATED_AT.toLowerCase()) &&
                        lowerCase.contains(AuditInfo.CREATED_BY.toLowerCase()) &&
                        lowerCase.contains(AuditInfo.LAST_MODIFIED_AT.toLowerCase()) &&
                        lowerCase.contains(AuditInfo.LAST_MODIFIED_BY.toLowerCase())) {
                }
                else {
                    auditColumnsCreated = false;
                }
            }
            if (lowerCase.contains("AMPJCH_operation_NN".toLowerCase())) {
                hstConstraintNamed = true;
            }
            if (lowerCase.contains("amjc_retry_delay_seconds_nn".toLowerCase())) {
                existingNnContraint = true;
            }
            if (lowerCase.contains("ajc_pk".toLowerCase())) {
                existingPkContraint = true;
            }
        }

        Assert.assertTrue(historyTableCreated);
        Assert.assertTrue(historyTriggerCreated);
        Assert.assertTrue(auditTriggerCreated);
        Assert.assertTrue(auditColumnsCreated);
        Assert.assertTrue(hstConstraintNamed);
        Assert.assertTrue(existingNnContraint);
        Assert.assertTrue(existingPkContraint);

    }

    @Test
    public void historyColumnsDropNestedAndSimpleChecksAndNotNull() {
        OracleDialect dialect = new OracleDialect();
        CreateDDL createDDL = new CreateDDL(new DDLGenerator.Profile("default"), dialect);
        TableConfig.add(createDDL, "TEST_HISTORY")
                .withTableAnnotation("TH")
                .withTemporalEntityAnnotation();

        Collection<String> statements = createDDL.enhanceCreateTableDdl(dialect,
                "create table TEST_HISTORY (id varchar2(36) not null, "
                        + "engine_type varchar2(30) not null check (((((engine_type in ('piston(a)','it''s jet')))))), "
                        + "price number(10) constraint TH_price_NN not null constraint TH_price_CK check(price >= 0), "
                        + "wings binary_float not null, fuel binary_double not null, "
                        + "following_col varchar2(20) not null, primary key (id))");

        String live = statements.stream()
                .filter(s -> s.toLowerCase().contains("create table test_history ("))
                .findFirst().orElseThrow(AssertionError::new).toLowerCase();
        Assert.assertTrue(live.contains("check (((((engine_type in ('piston(a)','it''s jet'))))))"));
        Assert.assertTrue(live.contains("constraint th_price_ck check(price >= 0)"));

        String history = statements.stream()
                .filter(s -> s.toLowerCase().contains("create table test_history_hst"))
                .findFirst().orElseThrow(AssertionError::new).toLowerCase();
        Assert.assertTrue(history.matches("(?s).*engine_type\\s+varchar2\\(30\\)\\s*,.*"));
        Assert.assertTrue(history.matches("(?s).*price\\s+number\\(10\\)\\s*,.*"));
        Assert.assertTrue(history.matches("(?s).*wings\\s+binary_float\\s*,.*"));
        Assert.assertTrue(history.matches("(?s).*fuel\\s+binary_double\\s*,.*"));
        Assert.assertTrue(history.matches("(?s).*following_col\\s+varchar2\\(20\\)\\s*,.*"));
        Assert.assertFalse(history.contains("check("));
        Assert.assertFalse(history.contains("check ("));
        Assert.assertTrue(history.matches("(?s).*operation\\s+[^,]+not null\\s*,.*"));
        Assert.assertTrue(history.matches("(?s).*transaction_timestamp\\s+[^,]+not null\\s*,.*"));
    }

    private void assertHtrUpdateInvalidatedAtSql(String lowerCase) {
        lowerCase = Pattern.compile("\\s\\s*", Pattern.MULTILINE | Pattern.DOTALL).matcher(lowerCase).replaceAll(" ");

        Assert.assertTrue(lowerCase.contains("update amp_job_configs_hst h set invalidated_at=transaction_timestamp_found where transaction_timestamp < transaction_timestamp_found and operation <> 'd' and id=:old.id and invalidated_at is null;"));
    }
}