-- The lobby: a room waits until its Room Master starts it; players pick an avatar and say they're ready.
-- Rooms made before the lobby were already being played, so they count as started.
alter table public.rooms add column started_at bigint;
update public.rooms set started_at = extract(epoch from now())::bigint;

alter table public.players
  add column avatar text not null default '⭐',
  add column ready boolean not null default false;
