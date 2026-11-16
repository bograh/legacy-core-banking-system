#!/usr/bin/env bash
#
# (Re)loads the local MySQL database used by the `mysql` profile:
#   db/mysql/schema-mysql.sql, then the data copied from an H2 database.
#
#   --source uat   (default) the UAT database, data/uat/cbs.mv.db. Build it first
#                  with ops/uat/refresh-uat-db.sh. ~1.4M ledger rows, a few minutes.
#   --source dev   the small dev seed (src/main/resources/data.sql), a few seconds.
#
# EVERYTHING in the MySQL `cbs` database is replaced. Start MySQL first:
#   docker compose up -d mysql
#
# Usage: ops/mysql/load-mysql.sh [--source uat|dev] [--yes]
#
set -euo pipefail

cd "$(dirname "$0")/../.."

CONTAINER=${MYSQL_CONTAINER:-cbs-mysql}
MYSQL_URL=${MYSQL_URL:-"jdbc:mysql://localhost:3306/cbs?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&rewriteBatchedStatements=true"}
M2=$HOME/.m2/repository
H2_JAR=${H2_JAR:-$M2/com/h2database/h2/1.4.200/h2-1.4.200.jar}
MYSQL_JAR=${MYSQL_JAR:-$M2/mysql/mysql-connector-java/8.0.25/mysql-connector-java-8.0.25.jar}
JAVA=${JAVA_HOME:+$JAVA_HOME/bin/}java
JAVAC=${JAVA_HOME:+$JAVA_HOME/bin/}javac
TOOLS=target/ops-tools

SOURCE=uat
ASSUME_YES=0
while [ $# -gt 0 ]; do
  case "$1" in
    --source) SOURCE=${2:-}; shift 2 ;;
    --yes) ASSUME_YES=1; shift ;;
    *) echo "unknown option: $1" >&2; exit 2 ;;
  esac
done

for jar in "$H2_JAR" "$MYSQL_JAR"; do
  [ -f "$jar" ] || { echo "$jar not found -- run 'mvn package' once to fetch the drivers." >&2; exit 1; }
done

if ! docker exec "$CONTAINER" mysqladmin ping -h 127.0.0.1 -ucbs -pcbs --silent >/dev/null 2>&1; then
  echo "MySQL is not running in container '$CONTAINER'. Start it with: docker compose up -d mysql" >&2
  echo "(on first start it needs ~20 s to initialise)" >&2
  exit 1
fi

case "$SOURCE" in
  uat)
    [ -f data/uat/cbs.mv.db ] || { echo "data/uat/cbs.mv.db not found -- run ops/uat/refresh-uat-db.sh first." >&2; exit 1; }
    H2_URL="jdbc:h2:file:./data/uat/cbs;AUTO_SERVER=TRUE"
    ;;
  dev)
    rm -rf target/mysql-seed && mkdir -p target/mysql-seed
    "$JAVA" -cp "$H2_JAR" org.h2.tools.RunScript -url "jdbc:h2:file:./target/mysql-seed/dev" -user sa -script db/uat/schema-h2.sql
    "$JAVA" -cp "$H2_JAR" org.h2.tools.RunScript -url "jdbc:h2:file:./target/mysql-seed/dev" -user sa -script src/main/resources/data.sql
    H2_URL="jdbc:h2:file:./target/mysql-seed/dev"
    ;;
  *) echo "--source must be uat or dev" >&2; exit 2 ;;
esac

if [ "$ASSUME_YES" != 1 ]; then
  echo "This will REPLACE everything in the MySQL database 'cbs' (container $CONTAINER) with the $SOURCE data."
  read -r -p "Type LOAD to continue: " answer
  [ "$answer" = "LOAD" ] || { echo "Aborted."; exit 1; }
fi

start=$(date +%s)
echo "Recreating schema..."
docker exec "$CONTAINER" sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -e "
  DROP DATABASE IF EXISTS cbs;
  CREATE DATABASE cbs CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  GRANT ALL ON cbs.* TO '"'"'cbs'"'"'@'"'"'%'"'"';"' 2>&1 | grep -v "Using a password" || true
docker exec -i "$CONTAINER" mysql -ucbs -pcbs cbs < db/mysql/schema-mysql.sql 2>&1 | grep -v "Using a password" || true

echo "Copying data from $SOURCE..."
mkdir -p "$TOOLS"
"$JAVAC" -nowarn -d "$TOOLS" ops/mysql/H2ToMySql.java
"$JAVA" -Xmx1g -Duser.timezone=UTC -cp "$TOOLS:$H2_JAR:$MYSQL_JAR" H2ToMySql "$H2_URL" "$MYSQL_URL" cbs cbs

docker exec "$CONTAINER" mysql -ucbs -pcbs cbs -e "ANALYZE TABLE acct_txn, account, gl_entry, card_txn, external_payment;" >/dev/null 2>&1 || true
echo "Done in $(( $(date +%s) - start ))s."
echo
echo "Start the application against it with:"
echo "  java -jar target/core-banking.war --spring.profiles.active=mysql"
