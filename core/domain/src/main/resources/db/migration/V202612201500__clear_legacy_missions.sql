DELETE FROM stone WHERE daily_mission_id IS NOT NULL;
DELETE FROM mission_record;
DELETE FROM daily_mission;
DELETE FROM mission;
