~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~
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
~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~

# yaGen

yet another Generator writing enhanced schema DDL script

Requires Java 17 or later and Jakarta Persistence 3.2.
Version 7 targets Hibernate 7.4 and Spring Boot 4.2. Integration has been verified with
Spring Boot 4.2.1, Hibernate 7.4.18 and Jackson 3.1.9 on HSQLDB; other Spring Boot 4
releases have not been verified. Spring Boot is optional; the separate Spring Boot module
only tests integration compatibility.

About
-
This is no stand-alone DDL generator but uses Hibernate hbm2ddl generation tool
and just extends functionality and enhances DDL output.

Since yaGen is facilitating Hibernate's hbm2ddl functionality we get all the enhancements 
in dumped DDL as well as with initialized in-memory-DBs. 

yaGen kicks in during Hibernate schema creation, including offline DDL export and
`hibernate.hbm2ddl.auto` schema creation.

## Initialization

### Hibernate Schema Management Tool
Yagen works by extending the standard `HibernateSchemaManagementTool` provided by Hibernate.
You need to put 
~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~
    <property name="hibernate.schema_management_tool" value="com.github.gekoh.yagen.hibernate.schema.SchemaManagementToolWrapper"/>
~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~
as one of the `<persistence-unit>/<properties>` in your `persistence.xml`

For Spring Boot, set the equivalent property in `application.properties`:
~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~
spring.jpa.properties.hibernate.schema_management_tool=com.github.gekoh.yagen.hibernate.schema.SchemaManagementToolWrapper
~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~

### PostgreSQL and Zonky tests

Hibernate 7.4 requires PostgreSQL 14 or later. For an existing PostgreSQL server, configure the
PostgreSQL JDBC driver and connection normally; Zonky is not needed at runtime.

To use Zonky's embedded PostgreSQL in Maven tests, select its binaries with the Zonky BOM. For
example, this runs PostgreSQL 15.20:

```xml
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>io.zonky.test.postgres</groupId>
            <artifactId>embedded-postgres-binaries-bom</artifactId>
            <version>15.20.0</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>
<dependencies>
    <dependency>
        <groupId>io.zonky.test</groupId>
        <artifactId>embedded-postgres</artifactId>
        <version>2.2.3</version>
        <scope>test</scope>
    </dependency>
</dependencies>
```

Choose another published [Zonky binaries BOM version](https://repo.maven.apache.org/maven2/io/zonky/test/postgres/embedded-postgres-binaries-bom/)
for a different PostgreSQL version; see the [binary releases](https://github.com/zonkyio/embedded-postgres-binaries/releases).
Binary availability depends on the platform and architecture;
see [Zonky's additional architectures guidance](https://github.com/zonkyio/embedded-postgres#additional-architectures).
Ensure another dependency-management entry does not override the binary versions; check with
`mvn dependency:tree "-Dincludes=io.zonky.test.postgres"`. Test the target version: not every
PostgreSQL release has been verified with yaGen.

The example-domain tests default to 17.12. Override their BOM version from the repository root:

```sh
mvn -pl :yagen-example-domain -am test "-Dtest=POSTGRESQL_HistoryTest" "-Dsurefire.failIfNoSpecifiedTests=false" "-Dembedded-postgres-binaries.version=15.20.0"
```

## Configuration
### Persistence Unit properties

* `yagen.generator.profile.providerClass` name of subclass from `com.github.gekoh.yagen.ddl.ProfileProvider` which will
  be called for creating a generation profile as config container for DDL creation where e.g. additional DDLs can be 
  added. This is optional if no further DDL snippets are required or any other tweak is needed. 
* `yagen.generator.bypass.implement` when set to `true` yaGen will generate trigger bypass functionality into the
  trigger sources to be able to disable particular (or all) triggers at runtime (see static
  helper method `com.github.gekoh.yagen.util.DBHelper.setBypass`)
* `hibernate.schema_management_tool` must be set to `com.github.gekoh.yagen.hibernate.schema.SchemaManagementToolWrapper` 
  in order for Yagen to do its magic.


### System properties

* `yagen.bypass` only for HSQLDB: if set (any value) all triggers (audit, history, i18n-view, cascade-null) will be
  bypassed, this is mainly for junit tests. Note that bypass functionality needs to be enabled, see
  PU property `yagen.generator.bypass.implement`

### Static configuration
* `com.github.gekoh.yagen.util.DBHelper.setBypass` specify regular expression matching trigger names (audit, history,
  i18n-view, cascade-null) which will be bypassed. Note that bypass functionality needs to be enabled, see
  Persistence Unit property `yagen.generator.bypass.implement`

## Create history entity classes
yaGen is able to generate entity classes mapped to history tables which in turn are automatically created along with the
DDL if any entity class has been annotated with `@com.github.gekoh.yagen.api.TemporalEntity`.
In that case we can use the maven plugin exec:java to create these entities transparently during maven build.  
See generator class `com.github.gekoh.yagen.hst.CreateEntities` used in maven module `lib/yagen-example-domain/pom.xml`.  
Also orm.xml mapping file will be created to be able to use these history entity classes within JPA queries 
(e.g. `com.github.gekoh.yagen.example.test.HistoryTest.testHistory`).

## DDL output

### Plain dump
If only DDL output is required this can be done via executing java class
`com.github.gekoh.yagen.ddl.CoreDDLGenerator`
e.g. with maven plugin (see profile `ddl-gen` within `lib/yagen-example-domain/pom.xml`).
Note that you need a working JPA configuration using hibernate in classpath.
Use `--profile-name` to select the profile supplied by the configured `ProfileProvider`.
The generated DDL is appended to the output file if it already exists.

## Hibernate 7.4 migration changes

* Version 7.0 targets Java 17, Jakarta Persistence 3.2 and Hibernate 7.4.18.Final. The example
  uses Hypersistence Utils for Hibernate 7.3+ and Jackson 3; applications using those features
  should align their dependencies with their Hibernate and Spring Boot versions.
* The Hibernate schema-management and exporter wrappers use the Hibernate 7 APIs, including
  schema population and sequence synchronization. Foreign-key and unique-key drops now delegate
  to Hibernate's drop exporters.
* Dialect proxies use the database resolution information or configured database version. Custom
  dialects are reconstructed, so arbitrary state on a supplied dialect instance is not guaranteed
  to survive; verify custom dialects when upgrading.
* Offline generation uses Hibernate's persistence XML parser and retains XML mappings. Parsing,
  metadata bootstrap and export errors are reported instead of silently producing incomplete
  output. If the named persistence unit is not found in `persistence.xml`, the existing
  annotation-only fallback remains. For offline use, configure
  `hibernate.boot.allow_jdbc_metadata_access=false` and an explicit dialect. `--profile-name`
  now selects the requested profile, which may change the generated DDL.
* History generation recognizes nested column check constraints and Oracle `binary_float` and
  `binary_double` columns. Compared with Hibernate 6, generated Oracle DDL uses these floating
  types and may use `timestamp(9)` rather than `timestamp(6)`; enum checks may have extra
  parentheses. Review generated DDL and existing schema migrations before upgrading.

The HSQLDB and PostgreSQL recorded DDL comparison showed only enum-check parentheses differences
for the example's recorded objects. Behavior tests have run against PostgreSQL 14.25, 15.20 and
17.12; Hibernate 7.4 requires PostgreSQL 14 or later. Spring Boot 4.2.1 integration was exercised on HSQLDB with
Hibernate 7.4.18 and Jackson 3.1.9. Oracle DDL was generated offline but not verified against a
live Oracle database.
