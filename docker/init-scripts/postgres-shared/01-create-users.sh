#!/bin/sh
set -eu

psql -v ON_ERROR_STOP=1 \
  --username "$POSTGRES_USER" \
  --dbname "$POSTGRES_FILE_DB" \
  -v file_db="$POSTGRES_FILE_DB" \
  -v file_role="$POSTGRES_FILE_DB_USER" \
  -v file_password="$POSTGRES_FILE_DB_PASSWORD" \
  -v notification_db="$POSTGRES_NOTIFICATION_DB" \
  -v notification_role="$POSTGRES_NOTIFICATION_DB_USER" \
  -v notification_password="$POSTGRES_NOTIFICATION_DB_PASSWORD" \
  -v debezium_password="$DEBEZIUM_DB_PASSWORD" <<'EOSQL'
SELECT format('CREATE ROLE %I LOGIN PASSWORD %L', :'file_role', :'file_password')
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = :'file_role')
\gexec
SELECT format('ALTER ROLE %I WITH LOGIN PASSWORD %L', :'file_role', :'file_password')
\gexec
SELECT format('ALTER DATABASE %I OWNER TO %I', :'file_db', :'file_role')
\gexec
GRANT ALL ON SCHEMA public TO :"file_role";

SELECT format('CREATE ROLE %I WITH REPLICATION LOGIN PASSWORD %L', 'debezium', :'debezium_password')
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'debezium')
\gexec
SELECT format('ALTER ROLE %I WITH REPLICATION LOGIN PASSWORD %L', 'debezium', :'debezium_password')
\gexec

SELECT format('CREATE ROLE %I LOGIN PASSWORD %L', :'notification_role', :'notification_password')
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = :'notification_role')
\gexec
SELECT format('ALTER ROLE %I WITH LOGIN PASSWORD %L', :'notification_role', :'notification_password')
\gexec
SELECT format('CREATE DATABASE %I OWNER %I', :'notification_db', :'notification_role')
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = :'notification_db')
\gexec
SELECT format('ALTER DATABASE %I OWNER TO %I', :'notification_db', :'notification_role')
\gexec
GRANT CONNECT ON DATABASE :"file_db" TO :"file_role";
GRANT CONNECT ON DATABASE :"file_db" TO debezium;
GRANT USAGE ON SCHEMA public TO debezium;
ALTER DEFAULT PRIVILEGES FOR ROLE :"file_role" IN SCHEMA public GRANT SELECT ON TABLES TO debezium;
EOSQL

psql -v ON_ERROR_STOP=1 \
  --username "$POSTGRES_USER" \
  --dbname "$POSTGRES_NOTIFICATION_DB" \
  -v notification_db="$POSTGRES_NOTIFICATION_DB" \
  -v notification_role="$POSTGRES_NOTIFICATION_DB_USER" <<'EOSQL'
GRANT ALL ON SCHEMA public TO :"notification_role";
GRANT CONNECT ON DATABASE :"notification_db" TO :"notification_role";
GRANT CONNECT ON DATABASE :"notification_db" TO debezium;
GRANT USAGE ON SCHEMA public TO debezium;
ALTER DEFAULT PRIVILEGES FOR ROLE :"notification_role" IN SCHEMA public GRANT SELECT ON TABLES TO debezium;
EOSQL
