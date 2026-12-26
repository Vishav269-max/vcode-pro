-- Vcode Pro — reference relational schema (v1)
-- The Android v1 build keeps the same records in a local JSON document store
-- (filesDir/state.json) because it has no server. This SQL is the relational
-- equivalent for a future sync/backend phase and is NOT executed by the app.
-- Target dialect: PostgreSQL 15+ (portable to SQLite with minor type changes).

create extension if not exists pgcrypto;

create table if not exists users (
  id uuid primary key default gen_random_uuid(),
  created_at timestamptz not null default now()
);

create table if not exists workspaces (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references users(id) on delete cascade,
  name text not null check (char_length(name) between 1 and 80),
  slug text not null,
  storage_path text not null,
  created_at timestamptz not null default now(),
  unique (user_id, slug)
);
create index on workspaces (user_id);

create table if not exists providers (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references users(id) on delete cascade,
  name text not null check (char_length(name) between 1 and 80),
  protocol text not null check (protocol in ('offline','openai','anthropic','gemini')),
  base_url text not null default '',
  model text not null default '',
  api_key_ciphertext text,
  requires_key boolean not null default true,
  built_in boolean not null default false,
  accent_slot integer not null default 0 check (accent_slot between 0 and 5),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index on providers (user_id, protocol);

create table if not exists app_settings (
  user_id uuid primary key references users(id) on delete cascade,
  theme text not null default 'dark' check (theme in ('dark','light','system')),
  dynamic_color boolean not null default false,
  auto_approve_edits boolean not null default true,
  auto_approve_commands boolean not null default false,
  active_provider_id uuid references providers(id) on delete set null,
  updated_at timestamptz not null default now()
);

create table if not exists skills (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references users(id) on delete cascade,
  name text not null check (char_length(name) between 1 and 60),
  instructions text not null check (char_length(instructions) between 1 and 8000),
  created_at timestamptz not null default now(),
  unique (user_id, name)
);
create index on skills (user_id);

create table if not exists sessions (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references users(id) on delete cascade,
  workspace_id uuid references workspaces(id) on delete set null,
  provider_id uuid references providers(id) on delete set null,
  title text not null default 'Untitled session' check (char_length(title) between 1 and 160),
  mode text not null default 'build' check (mode in ('build','plan')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index on sessions (user_id, updated_at desc);
create index on sessions (workspace_id);
create index on sessions (provider_id);

create table if not exists messages (
  id uuid primary key default gen_random_uuid(),
  session_id uuid not null references sessions(id) on delete cascade,
  role text not null check (role in ('user','assistant')),
  body text not null default '',
  status text not null default 'complete'
    check (status in ('complete','thinking','streaming','error','stopped')),
  created_at timestamptz not null default now()
);
create index on messages (session_id, created_at);

create table if not exists tool_calls (
  id uuid primary key default gen_random_uuid(),
  message_id uuid not null references messages(id) on delete cascade,
  name text not null check (name in
    ('list_files','read_file','write_file','replace_in_file','run_command','fetch_url')),
  title text not null,
  detail text not null default '',
  output text not null default '',
  status text not null default 'running'
    check (status in ('running','awaiting_approval','completed','failed','denied')),
  undoable boolean not null default false,
  position integer not null default 0,
  created_at timestamptz not null default now()
);
create index on tool_calls (message_id, position);

-- Undo entries are local to a device session in v1; if synced, store only
-- metadata and keep file snapshots in encrypted object storage.
create table if not exists undo_entries (
  id uuid primary key default gen_random_uuid(),
  session_id uuid not null references sessions(id) on delete cascade,
  relative_path text not null,
  existed boolean not null,
  previous_content text,
  created_at timestamptz not null default now(),
  constraint undo_previous_content check (
    (existed and previous_content is not null) or (not existed)
  )
);
create index on undo_entries (session_id, created_at desc);

-- Access rule for a future Postgres backend: row level security on every table,
-- with policies of the form `user_id = auth.uid()` (joined through session_id
-- for messages/tool_calls/undo_entries). v1 has no server, so the Android app
-- enforces ownership by keeping everything inside its private app sandbox.
