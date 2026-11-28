SELECT 'CREATE DATABASE auth_db' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname='auth_db')\gexec
SELECT 'CREATE DATABASE patient_db' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname='patient_db')\gexec
SELECT 'CREATE DATABASE appointment_db' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname='appointment_db')\gexec
SELECT 'CREATE DATABASE billing_db' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname='billing_db')\gexec
