-- Run this SQL in your Supabase Dashboard -> SQL Editor

create table if not exists public.bicha_rooms (
  id text primary key,
  name text not null,
  created_at timestamptz not null default now()
);

create table if not exists public.bicha_messages (
  id text primary key,
  room_id text not null references public.bicha_rooms(id) on delete cascade,
  sender_name text not null,
  sender_id text not null,
  content text not null,
  likes integer not null default 0,
  created_at timestamptz not null default now()
);

create index if not exists idx_bicha_messages_room_created
  on public.bicha_messages(room_id, created_at asc);

-- Starter room
insert into public.bicha_rooms (id, name)
values ('general', 'General')
on conflict (id) do nothing;

-- Enable Row Level Security (RLS)
alter table public.bicha_rooms enable row level security;
alter table public.bicha_messages enable row level security;

-- Open starter policies for quick testing with anon/publishable key.
-- For production apps, replace these with authenticated user policies.
drop policy if exists "bicha_rooms_read" on public.bicha_rooms;
create policy "bicha_rooms_read" on public.bicha_rooms for select using (true);

drop policy if exists "bicha_rooms_insert" on public.bicha_rooms;
create policy "bicha_rooms_insert" on public.bicha_rooms for insert with check (true);

drop policy if exists "bicha_rooms_update" on public.bicha_rooms;
create policy "bicha_rooms_update" on public.bicha_rooms for update using (true);

drop policy if exists "bicha_rooms_delete" on public.bicha_rooms;
create policy "bicha_rooms_delete" on public.bicha_rooms for delete using (true);

drop policy if exists "bicha_messages_read" on public.bicha_messages;
create policy "bicha_messages_read" on public.bicha_messages for select using (true);

drop policy if exists "bicha_messages_insert" on public.bicha_messages;
create policy "bicha_messages_insert" on public.bicha_messages for insert with check (true);

drop policy if exists "bicha_messages_update" on public.bicha_messages;
create policy "bicha_messages_update" on public.bicha_messages for update using (true);

drop policy if exists "bicha_messages_delete" on public.bicha_messages;
create policy "bicha_messages_delete" on public.bicha_messages for delete using (true);
