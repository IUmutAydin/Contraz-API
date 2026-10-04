#!/bin/sh
set -eu

psql -v ON_ERROR_STOP=1 \
  --username "$POSTGRES_USER" \
  --dbname "$POSTGRES_DEBATE_DB" \
  -v database="$POSTGRES_DEBATE_DB" \
  -v role=debate_svc \
  -v role_password="$POSTGRES_DEBATE_DB_PASSWORD" \
  -v debezium_password="$DEBEZIUM_DB_PASSWORD" <<'EOSQL'
SELECT format('CREATE ROLE %I LOGIN PASSWORD %L', :'role', :'role_password')
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = :'role')
\gexec
SELECT format('ALTER ROLE %I WITH LOGIN PASSWORD %L', :'role', :'role_password')
\gexec
SELECT format('ALTER DATABASE %I OWNER TO %I', :'database', :'role')
\gexec
GRANT CONNECT ON DATABASE :"database" TO :"role";
GRANT ALL ON SCHEMA public TO :"role";

SELECT format('CREATE ROLE %I WITH REPLICATION LOGIN PASSWORD %L', 'debezium', :'debezium_password')
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'debezium')
\gexec
SELECT format('ALTER ROLE %I WITH REPLICATION LOGIN PASSWORD %L', 'debezium', :'debezium_password')
\gexec
GRANT CONNECT ON DATABASE :"database" TO debezium;
GRANT USAGE ON SCHEMA public TO debezium;
ALTER DEFAULT PRIVILEGES FOR ROLE :"role" IN SCHEMA public GRANT SELECT ON TABLES TO debezium;
EOSQL
