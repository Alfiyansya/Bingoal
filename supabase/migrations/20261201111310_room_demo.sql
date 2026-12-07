-- Demo rooms also take gallery photos, so judges can play on a simulator.
alter table public.rooms add column demo boolean not null default false;
