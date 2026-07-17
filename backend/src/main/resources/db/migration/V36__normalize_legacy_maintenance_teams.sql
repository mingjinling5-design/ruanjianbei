UPDATE users u
JOIN maintenance_teams legacy_team ON legacy_team.id=u.team_id
JOIN maintenance_teams target_team ON target_team.team_code='GENERAL' AND target_team.deleted=0
SET u.team_id=target_team.id,
    u.group_name=target_team.team_name
WHERE u.deleted=0
  AND legacy_team.team_name IN ('Maintenance Team', 'Default Group', '维修班组');

UPDATE maintenance_teams t
SET t.deleted=1,
    t.team_status='DISABLED'
WHERE t.team_name IN ('Maintenance Team', 'Default Group', '维修班组')
  AND t.team_code<>'GENERAL'
  AND NOT EXISTS (
      SELECT 1 FROM users u WHERE u.team_id=t.id AND u.deleted=0
  );
