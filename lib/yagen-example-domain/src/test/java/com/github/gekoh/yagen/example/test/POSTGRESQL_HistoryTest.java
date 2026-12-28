/*
 Copyright 2014 Georg Kohlweiss

 Licensed under the Apache License, Version 2.0 (the License);
 you may not use this file except in compliance with the License.
 You may obtain a copy of the License at

 http://www.apache.org/licenses/LICENSE-2.0

 Unless required by applicable law or agreed to in writing, software
 distributed under the License is distributed on an AS IS BASIS,
 WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 See the License for the specific language governing permissions and
 limitations under the License.
*/
package com.github.gekoh.yagen.example.test;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.Ignore;
import org.junit.Test;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * @author Mario Ivankovits
 */
public class POSTGRESQL_HistoryTest extends HistoryTest {

    private EmbeddedPostgres pg;

    @Override
    protected String getPersistenceUnitName() {
        return "example-domain-test-postgres";
    }

    protected void setupDatabase() {
        try {
            pg = EmbeddedPostgres.builder()
                    .setCleanDataDirectory(true)
                    .setPGStartupWait(Duration.ofSeconds(20L))
                    .start();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    protected Map<String, ?> getPersistenceProperties() {
        return Map.of("hibernate.connection.url", pg.getJdbcUrl("postgres", "postgres"));
    }

    protected void shutdownDatabase() {
        try {
            if (emf != null) {
                emf.close();
                emf = null;
            }
        } finally {
            try {
                if (pg != null) {
                    pg.close();
                }
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
    }

    @Override
    protected String getDbUserName() {
        return "postgres";
    }

    @Test
    public void usesConfiguredPostgresqlVersion() {
        Number version = (Number) em.createNativeQuery("select cast(current_setting('server_version_num') as integer)")
                .getSingleResult();
        String configuredVersion = System.getProperty("yagen.test.postgres.version");
        if (configuredVersion == null) {
            assertTrue("Hibernate 7.4 requires PostgreSQL 14 or later", version.intValue() >= 140000);
        } else {
            String[] parts = configuredVersion.split("\\.");
            assertEquals(Integer.parseInt(parts[0]) * 10000 + Integer.parseInt(parts[1]), version.intValue());
        }
    }

    @Ignore("test does not work with oracle or postgresql")
    @Test
    public void testHistoryCollectionTableLimitation() {
    }
}
