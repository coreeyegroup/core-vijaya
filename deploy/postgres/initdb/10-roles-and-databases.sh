#!/bin/sh
# Runs once, on an empty data directory only.
#   core_vijaya_owner : owns the application database and schemas; used by Flyway
#   core_vijaya_app   : runtime role; data access only, no DDL, subject to row-level security
#   keycloak        : owns the identity database
set -eu
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
     -v owner_pw="$CN_OWNER_PASSWORD" -v app_pw="$CN_APP_PASSWORD" -v kc_pw="$KC_DB_PASSWORD" <<'SQL'
CREATE ROLE core_vijaya_owner LOGIN PASSWORD :'owner_pw';
CREATE ROLE core_vijaya_app   LOGIN PASSWORD :'app_pw' NOINHERIT;
CREATE ROLE keycloak        LOGIN PASSWORD :'kc_pw';
CREATE DATABASE core_vijaya OWNER core_vijaya_owner ENCODING 'UTF8' TEMPLATE template0;
CREATE DATABASE keycloak  OWNER keycloak        ENCODING 'UTF8' TEMPLATE template0;
REVOKE ALL ON DATABASE core_vijaya FROM PUBLIC;
REVOKE ALL ON DATABASE keycloak  FROM PUBLIC;
GRANT CONNECT ON DATABASE core_vijaya TO core_vijaya_app;
SQL
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname core_vijaya <<'SQL'
REVOKE ALL ON SCHEMA public FROM PUBLIC;
ALTER SCHEMA public OWNER TO core_vijaya_owner;
SQL
echo "core-vijaya: roles and databases created"
