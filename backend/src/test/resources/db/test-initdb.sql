-- Test database setup. Mirrors deploy/postgres/initdb/10-roles-and-databases.sh
-- (same roles and ownership; test-only passwords).
CREATE ROLE core_vijaya_owner LOGIN PASSWORD 'test-owner';
CREATE ROLE core_vijaya_app   LOGIN PASSWORD 'test-app' NOINHERIT;
CREATE DATABASE core_vijaya OWNER core_vijaya_owner ENCODING 'UTF8' TEMPLATE template0;
REVOKE ALL ON DATABASE core_vijaya FROM PUBLIC;
GRANT CONNECT ON DATABASE core_vijaya TO core_vijaya_app;
\connect core_vijaya
REVOKE ALL ON SCHEMA public FROM PUBLIC;
ALTER SCHEMA public OWNER TO core_vijaya_owner;
