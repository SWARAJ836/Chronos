-- Enable pgcrypto for gen_random_uuid
CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  username TEXT UNIQUE NOT NULL,
  email TEXT,
  created_at TIMESTAMPTZ DEFAULT now()
);

-- Remove PostgreSQL ENUM types; use VARCHAR for portability and Hibernate compatibility

CREATE TABLE jobs (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id UUID REFERENCES users(id),
  name TEXT NOT NULL,
  description TEXT,

  -- Replaced job_type ENUM with VARCHAR
  type VARCHAR(32) NOT NULL,

  schedule_expression TEXT,

  -- JSONB fields (works with Hibernate Types)
  payload JSONB,
  retry_policy JSONB,

  -- Replaced job_status ENUM with VARCHAR
  status VARCHAR(32) DEFAULT 'SCHEDULED',

  next_run_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ DEFAULT now(),
  updated_at TIMESTAMPTZ DEFAULT now()
);

CREATE TABLE executions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  job_id UUID REFERENCES jobs(id) ON DELETE CASCADE,

  started_at TIMESTAMPTZ,
  finished_at TIMESTAMPTZ,

  -- Execution status logging (text is fine)
  status TEXT,
  attempt INT,

  response JSONB,
  logs TEXT
);

CREATE INDEX idx_jobs_next_run_at ON jobs(next_run_at);
