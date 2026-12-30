-- BICHA v2.0.0 — WhatsApp-style 1:1 Chat Schema (Supabase + Google Auth)
-- Run this in Supabase Dashboard -> SQL Editor

-- 1. User profiles (synced automatically after Google Sign-In)
create table if not exists public.bicha_profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  email text unique not null,
  display_name text not null,
  avatar_url text default '',
  updated_at timestamptz not null default now()
);

-- 2. Private 1:1 conversations between two users
create table if not exists public.bicha_conversations (
  id text primary key,
  user_a uuid not null references public.bicha_profiles(id) on delete cascade,
  user_b uuid not null references public.bicha_profiles(id) on delete cascade,
  last_message text not null default '',
  last_message_at timestamptz not null default now(),
  constraint bicha_unique_pair unique (user_a, user_b)
);

-- 3. Private 1:1 messages
create table if not exists public.bicha_dm_messages (
  id text primary key,
  conversation_id text not null references public.bicha_conversations(id) on delete cascade,
  sender_id uuid not null references public.bicha_profiles(id) on delete cascade,
  sender_name text not null,
  content text not null,
  likes integer not null default 0,
  created_at timestamptz not null default now()
);

create index if not exists idx_bicha_dm_messages_conv_created
  on public.bicha_dm_messages(conversation_id, created_at asc);

create index if not exists idx_bicha_conversations_users
  on public.bicha_conversations(user_a, user_b);

-- Enable Row Level Security (RLS)
alter table public.bicha_profiles enable row level security;
alter table public.bicha_conversations enable row level security;
alter table public.bicha_dm_messages enable row level security;

-- Profiles: authenticated users can search friends by email, and edit only their own profile
drop policy if exists "bicha_profiles_select" on public.bicha_profiles;
create policy "bicha_profiles_select" on public.bicha_profiles
  for select to authenticated using (true);

drop policy if exists "bicha_profiles_insert" on public.bicha_profiles;
create policy "bicha_profiles_insert" on public.bicha_profiles
  for insert to authenticated with check (auth.uid() = id);

drop policy if exists "bicha_profiles_update" on public.bicha_profiles;
create policy "bicha_profiles_update" on public.bicha_profiles
  for update to authenticated using (auth.uid() = id);

-- Conversations: only the two participants can read/create/update/delete
drop policy if exists "bicha_conv_select" on public.bicha_conversations;
create policy "bicha_conv_select" on public.bicha_conversations
  for select to authenticated using (auth.uid() = user_a or auth.uid() = user_b);

drop policy if exists "bicha_conv_insert" on public.bicha_conversations;
create policy "bicha_conv_insert" on public.bicha_conversations
  for insert to authenticated with check (auth.uid() = user_a or auth.uid() = user_b);

drop policy if exists "bicha_conv_update" on public.bicha_conversations;
create policy "bicha_conv_update" on public.bicha_conversations
  for update to authenticated using (auth.uid() = user_a or auth.uid() = user_b);

drop policy if exists "bicha_conv_delete" on public.bicha_conversations;
create policy "bicha_conv_delete" on public.bicha_conversations
  for delete to authenticated using (auth.uid() = user_a or auth.uid() = user_b);

-- Messages: only participants in that conversation can access messages
drop policy if exists "bicha_dm_select" on public.bicha_dm_messages;
create policy "bicha_dm_select" on public.bicha_dm_messages
  for select to authenticated using (
    exists (
      select 1 from public.bicha_conversations c
      where c.id = conversation_id and (auth.uid() = c.user_a or auth.uid() = c.user_b)
    )
  );

drop policy if exists "bicha_dm_insert" on public.bicha_dm_messages;
create policy "bicha_dm_insert" on public.bicha_dm_messages
  for insert to authenticated with check (
    sender_id = auth.uid() and exists (
      select 1 from public.bicha_conversations c
      where c.id = conversation_id and (auth.uid() = c.user_a or auth.uid() = c.user_b)
    )
  );

drop policy if exists "bicha_dm_update" on public.bicha_dm_messages;
create policy "bicha_dm_update" on public.bicha_dm_messages
  for update to authenticated using (
    exists (
      select 1 from public.bicha_conversations c
      where c.id = conversation_id and (auth.uid() = c.user_a or auth.uid() = c.user_b)
    )
  );

drop policy if exists "bicha_dm_delete" on public.bicha_dm_messages;
create policy "bicha_dm_delete" on public.bicha_dm_messages
  for delete to authenticated using (
    sender_id = auth.uid()
  );
