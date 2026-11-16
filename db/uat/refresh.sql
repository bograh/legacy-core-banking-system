-- Run by ops/uat/refresh-uat-db.sh from the repository root. Order matters.
RUNSCRIPT FROM 'db/uat/schema-h2.sql' CHARSET 'UTF-8';
-- secondary indexes are rebuilt after the bulk load (much faster than maintaining them row by row)
DROP INDEX IDX_TXN_CREATED;
RUNSCRIPT FROM 'src/main/resources/data.sql' CHARSET 'UTF-8';
RUNSCRIPT FROM 'db/uat/volume-data.sql' CHARSET 'UTF-8';
RUNSCRIPT FROM 'db/uat/volume-data-4.8.sql' CHARSET 'UTF-8';
CREATE INDEX IDX_TXN_CREATED ON ACCT_TXN (CREATED_AT);
ANALYZE;
