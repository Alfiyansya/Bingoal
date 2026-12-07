-- Bingoal rooms, read and written only by the `bingoal` Edge Function with the secret key.
-- RLS is on with no policies and anon/authenticated have no grants, so the public API can't reach them.
-- Times are epoch seconds, like the app protocol.

create table public.rooms (
  code text primary key,
  name text not null,
  line_bonus int not null,
  missions jsonb not null,
  master_key text not null,
  closed_at bigint
);

create table public.booths (
  code text primary key,
  room_code text not null references public.rooms (code) on delete cascade,
  booth_id text not null,
  booth_name text not null,
  secret text not null,
  unique (room_code, booth_id)
);

create table public.players (
  room_code text not null references public.rooms (code) on delete cascade,
  player_id text not null,
  name text not null,
  primary key (room_code, player_id)
);

-- token_id is the booth QR that proved the mission; the unique key lets each QR count only once.
create table public.completions (
  room_code text not null,
  player_id text not null,
  mission_id text not null,
  accepted_at bigint not null,
  token_id text,
  primary key (room_code, player_id, mission_id),
  unique (room_code, token_id),
  foreign key (room_code, player_id) references public.players (room_code, player_id) on delete cascade
);

alter table public.rooms enable row level security;
alter table public.booths enable row level security;
alter table public.players enable row level security;
alter table public.completions enable row level security;

revoke all on public.rooms, public.booths, public.players, public.completions from anon, authenticated;
grant all on public.rooms, public.booths, public.players, public.completions to service_role;
