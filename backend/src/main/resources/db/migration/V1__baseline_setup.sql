-- Phase 2 Baseline Migration
-- Ensures PostgreSQL cryptographic UUID extension is available before Phase 3 schema migrations.

CREATE EXTENSION IF NOT EXISTS pgcrypto;
