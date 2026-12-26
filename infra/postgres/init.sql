-- Database per service: every service gets its own database.
-- No service reads another service's database directly. It must call that service's API.
-- Runs only when the Postgres volume is empty (first start).
CREATE DATABASE user_db;
CREATE DATABASE vehicle_db;
CREATE DATABASE service_record_db;
CREATE DATABASE reminder_db;
CREATE DATABASE notification_db;
CREATE DATABASE report_db;
