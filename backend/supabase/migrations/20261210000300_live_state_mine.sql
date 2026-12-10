-- get_live_state indique quels signalements sont ceux de l'appelant (« me »),
-- pour que l'appli ne lui propose pas de confirmer ses propres signalements
-- (submit_votes les ignorerait de toute façon).
create or replace function public.get_live_state() returns jsonb
language sql stable security definer set search_path = '' as $$
  select jsonb_build_object(
    't', extract(epoch from now())::bigint,
    -- couleur des axes : bouchons/accidents/inondations confirmés des 30 dernières minutes
    'axes', coalesce((
      select jsonb_object_agg(axis_id, case when score >= 2 then 'red' when score >= 1 then 'orange' else 'green' end)
      from (
        select axis_id,
               sum(case when type in ('traffic_jam', 'accident', 'flooded') then 1
                        when type = 'road_clear' then -1 else 0 end) as score
        from public.reports
        where axis_id is not null and status = 'confirmed' and expires_at > now()
        group by axis_id
      ) s), '{}'::jsonb),
    'power', coalesce((
      select jsonb_object_agg(quartier_key, jsonb_build_object(
               's', case when is_on then 'on' else 'off' end,
               'since', extract(epoch from since)::bigint))
      from public.power_status where updated_at > now() - interval '24 hours'), '{}'::jsonb),
    'reports', coalesce((
      select jsonb_agg(jsonb_build_object(
               'id', id, 'type', type,
               'lat', round(extensions.st_y(geom)::numeric, 5), 'lon', round(extensions.st_x(geom)::numeric, 5),
               'ok', status = 'confirmed',
               -- mon propre signalement : l'appli ne me propose pas de voter dessus
               'me', user_id is not distinct from auth.uid()))
      from (select * from public.reports
            where status in ('pending', 'confirmed') and expires_at > now() and geom is not null
            order by created_at desc limit 300) r), '[]'::jsonb),
    -- note réseau par quartier et opérateur sur 7 jours (niveau moyen 0..4)
    'network', coalesce((
      select jsonb_object_agg(quartier_key, ops) from (
        select quartier_key, jsonb_object_agg(operator, jsonb_build_object(
                 'lvl', round(avg_level::numeric, 1), 'n', n, 'kbps', kbps)) as ops
        from (
          select quartier_key, operator, avg(level) as avg_level, count(*) as n,
                 percentile_cont(0.5) within group (order by down_kbps)::int as kbps
          from public.network_measurements
          where measured_at > now() - interval '7 days' and quartier_key is not null and operator is not null
          group by quartier_key, operator having count(*) >= 5
        ) a group by quartier_key
      ) b), '{}'::jsonb)
  )
$$;

revoke all on function public.get_live_state() from public, anon;
grant execute on function public.get_live_state() to authenticated;
