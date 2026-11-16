#!/usr/bin/env bash
#
# Rebuilds the UAT database (data/uat/cbs.mv.db) from scratch:
#   db/uat/schema-h2.sql  ->  src/main/resources/data.sql  ->  db/uat/volume-data.sql  ->  db/uat/volume-data-4.8.sql
#
# Takes 5-10 minutes. EVERYTHING in the current UAT database is lost -- including
# anything you changed while investigating. Take a copy first if you need it:
#   ops/uat/refresh-uat-db.sh --backup
#
# Usage: ops/uat/refresh-uat-db.sh [--yes] [--backup]
#
set -euo pipefail

cd "$(dirname "$0")/../.."

DB_DIR=data/uat
DB_FILE=$DB_DIR/cbs.mv.db
H2_VERSION=1.4.200
H2_JAR=${H2_JAR:-$HOME/.m2/repository/com/h2database/h2/$H2_VERSION/h2-$H2_VERSION.jar}
JAVA=${JAVA_HOME:+$JAVA_HOME/bin/}java

ASSUME_YES=0
BACKUP=0
for arg in "$@"; do
  case "$arg" in
    --yes) ASSUME_YES=1 ;;
    --backup) BACKUP=1 ;;
    *) echo "unknown option: $arg" >&2; exit 2 ;;
  esac
done

if [ -f "$DB_DIR/cbs.lock.db" ]; then
  echo "UAT database is in use (found $DB_DIR/cbs.lock.db). Stop the application and any SQL clients first." >&2
  exit 1
fi

if [ ! -f "$H2_JAR" ]; then
  echo "H2 driver not found in the local Maven repository, fetching it..."
  mvn -q dependency:get -Dartifact=com.h2database:h2:$H2_VERSION
fi

if [ -f "$DB_FILE" ]; then
  if [ "$BACKUP" = 1 ]; then
    mkdir -p "$DB_DIR/backups"
    snap="$DB_DIR/backups/cbs-$(date +%Y%m%d-%H%M%S).mv.db"
    cp "$DB_FILE" "$snap"
    echo "Backed up current UAT database to $snap"
  fi
  if [ "$ASSUME_YES" != 1 ]; then
    echo "This will DESTROY the current UAT database ($DB_FILE)."
    read -r -p "Type REFRESH to continue: " answer
    [ "$answer" = "REFRESH" ] || { echo "Aborted."; exit 1; }
  fi
  rm -f "$DB_FILE" "$DB_DIR/cbs.trace.db"
fi

mkdir -p "$DB_DIR"
echo "Loading UAT database (this takes a few minutes)..."
start=$(date +%s)
"$JAVA" -Xmx2g -cp "$H2_JAR" org.h2.tools.RunScript \
  -url "jdbc:h2:file:./$DB_DIR/cbs;CACHE_SIZE=524288;LOG=0;UNDO_LOG=0" \
  -user sa -script db/uat/refresh.sql
echo "Done in $(( $(date +%s) - start ))s."

"$JAVA" -cp "$H2_JAR" org.h2.tools.Shell -url "jdbc:h2:file:./$DB_DIR/cbs" -user sa -sql "
SELECT 'customers' AS T, COUNT(*) AS ROWS FROM CUSTOMER UNION ALL
SELECT 'accounts', COUNT(*) FROM ACCOUNT UNION ALL
SELECT 'ledger rows', COUNT(*) FROM ACCT_TXN UNION ALL
SELECT 'loans', COUNT(*) FROM LOAN UNION ALL
SELECT 'term deposits', COUNT(*) FROM TERM_DEPOSIT UNION ALL
SELECT 'cards', COUNT(*) FROM CARD UNION ALL
SELECT 'external payments', COUNT(*) FROM EXTERNAL_PAYMENT UNION ALL
SELECT 'teller tills', COUNT(*) FROM TELLER_TILL UNION ALL
SELECT 'reversals', COUNT(*) FROM ACCT_TXN WHERE REVERSAL_OF_ID IS NOT NULL"

echo
echo "Start the application against it with:"
echo "  mvn spring-boot:run -Dspring-boot.run.profiles=uat"
