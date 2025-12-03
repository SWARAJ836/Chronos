-- Enable pgcrypto for gen_random_uuid (requires appropriate Postgres permissions)
CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  username TEXT UNIQUE NOT NULL,
  email TEXT,
  created_at TIMESTAMPTZ DEFAULT now()
);

CREATE TYPE job_type AS ENUM ('ONE_TIME', 'INTERVAL', 'CRON');
CREATE TYPE job_status AS ENUM ('SCHEDULED','PAUSED','RUNNING','COMPLETED','FAILED','CANCELLED');

CREATE TABLE jobs (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_id UUID REFERENCES users(id),
  name TEXT NOT NULL,
  description TEXT,
  type job_type NOT NULL,
  schedule_expression TEXT,
  payload JSONB,
  retry_policy JSONB,
  status job_status DEFAULT 'SCHEDULED',
  next_run_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ DEFAULT now(),
  updated_at TIMESTAMPTZ DEFAULT now()
);

CREATE TABLE executions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  job_id UUID REFERENCES jobs(id) ON DELETE CASCADE,
  started_at TIMESTAMPTZ,
  finished_at TIMESTAMPTZ,
  status TEXT,
  attempt INT,
  response JSONB,
  logs TEXT
);

CREATE INDEX idx_jobs_next_run_at ON jobs(next_run_at);
