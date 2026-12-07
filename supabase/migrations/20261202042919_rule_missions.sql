-- The rule routes (results, leaderboard, lobby) read rule_missions: the missions without their
-- preview photos and booth logos, a few KB instead of up to ~1.3 MB per request.
-- Only GET /rooms/:code, which a phone calls once when it joins, sends the photos.
create function public.missions_without_media(missions jsonb) returns jsonb
language sql immutable parallel safe set search_path = ''
as $$
  select coalesce(jsonb_agg(m #- '{kind,preview}' #- '{kind,logo}' order by i), '[]'::jsonb)
  from jsonb_array_elements(missions) with ordinality as t(m, i)
$$;

revoke execute on function public.missions_without_media(jsonb) from public, anon, authenticated;
grant execute on function public.missions_without_media(jsonb) to service_role;

alter table public.rooms
  add column rule_missions jsonb generated always as (public.missions_without_media(missions)) stored;
