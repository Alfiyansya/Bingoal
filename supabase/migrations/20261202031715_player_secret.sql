-- Meet missions: each player's phone signs its own QR with this secret, sent once when it joins.
-- Players who joined before have none, so their QR can't count for a meet mission.
alter table public.players add column secret text;
