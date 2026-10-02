-- citext : emails insensibles à la casse (app_user.email).
-- btree_gist (prévu par le plan pour ScheduleSlot) n'est volontairement pas créé : ScheduleSlot est reporté en V2 (§12.6).
CREATE EXTENSION IF NOT EXISTS citext;
