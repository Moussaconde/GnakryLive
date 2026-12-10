-- =====================================================================
-- Conakry en direct : schéma initial (Supabase = Postgres + PostGIS)
-- Principes :
--   * aucune table n'est écrite directement par l'appli : tout passe par
--     des fonctions (RPC) qui valident, limitent les abus et dédoublonnent ;
--   * identité anonyme (auth.users « anonymous »), pas de nom ni de numéro ;
--   * mesures réseau stockées sans identifiant d'usager.
-- =====================================================================

create extension if not exists postgis with schema extensions;

-- ---------- Référentiels géographiques -------------------------------

create table public.quartiers (
  id        text primary key,                 -- ex. 'ratoma-kipe'
  nom       text not null,
  commune   text not null,
  geom      extensions.geometry(MultiPolygon, 4326)
);
create index quartiers_geom_idx on public.quartiers using gist (geom);

-- Grands axes routiers colorés vert / orange / rouge.
create table public.axes (
  id    text primary key,                      -- ex. 'route-le-prince'
  nom   text not null,
  geom  extensions.geometry(LineString, 4326) not null
);
create index axes_geom_idx on public.axes using gist (geom);

-- ---------- Contributeurs et confiance -------------------------------

create table public.contributors (
  user_id          uuid primary key references auth.users (id) on delete cascade,
  reports_count    int  not null default 0,
  confirmed_count  int  not null default 0,
  rejected_count   int  not null default 0,
  -- score de Laplace : (confirmés + 1) / (total jugés + 2), démarre à 0,5
  trust_score      real not null default 0.5,
  is_trusted       boolean not null default false,
  created_at       timestamptz not null default now()
);

-- ---------- Signalements ---------------------------------------------

create type public.report_type as enum
  ('traffic_jam', 'accident', 'flooded', 'police', 'road_clear', 'power_off', 'power_on');

create table public.reports (
  id           bigint generated always as identity primary key,
  client_id    uuid not null unique,              -- idempotence (renvoi hors ligne)
  user_id      uuid not null references auth.users (id) on delete cascade,
  type         public.report_type not null,
  geom         extensions.geometry(Point, 4326),
  quartier_id  text references public.quartiers (id),
  quartier_txt text,                              -- quartier déclaré si pas de position
  axis_id      text references public.axes (id),
  reported_at  timestamptz not null,              -- heure côté téléphone (peut être différée)
  created_at   timestamptz not null default now(),
  expires_at   timestamptz not null,
  status       text not null default 'pending'
               check (status in ('pending', 'confirmed', 'rejected', 'expired'))
);
create index reports_live_idx on public.reports (status, expires_at);
create index reports_geom_idx on public.reports using gist (geom);
create index reports_user_idx on public.reports (user_id, created_at desc);

create table public.report_votes (
  report_id  bigint not null references public.reports (id) on delete cascade,
  user_id    uuid   not null references auth.users (id) on delete cascade,
  agree      boolean not null,
  created_at timestamptz not null default now(),
  primary key (report_id, user_id)
);

-- État du courant par quartier (dernier état confirmé).
create table public.power_status (
  quartier_key text primary key,                 -- quartiers.id, ou texte déclaré en attendant le référentiel
  is_on        boolean not null,
  since        timestamptz not null,
  updated_at   timestamptz not null default now()
);

-- ---------- Mesures réseau (anonymes) --------------------------------

create table public.network_measurements (
  id           bigint generated always as identity primary key,
  quartier_key text,
  operator     text,
  mcc_mnc      text,
  tech         text not null check (tech in ('2G', '3G', '4G', '5G', 'none', 'unknown')),
  dbm          smallint,
  level        smallint check (level between 0 and 4),
  down_kbps    int,
  latency_ms   int,
  measured_at  timestamptz not null,
  received_at  timestamptz not null default now()
);
create index network_measurements_q_idx on public.network_measurements (quartier_key, measured_at desc);

-- ---------- Sécurité : RLS partout, lecture publique des référentiels -

alter table public.quartiers            enable row level security;
alter table public.axes                 enable row level security;
alter table public.contributors         enable row level security;
alter table public.reports              enable row level security;
alter table public.report_votes         enable row level security;
alter table public.power_status         enable row level security;
alter table public.network_measurements enable row level security;

create policy "lecture publique" on public.quartiers for select using (true);
create policy "lecture publique" on public.axes      for select using (true);
-- Aucune autre policy : les autres tables ne sont accessibles qu'au travers des fonctions ci-dessous.

-- =====================================================================
-- Règles métier
-- =====================================================================

-- Durée de vie d'un signalement.
create function public.report_ttl(t public.report_type) returns interval
language sql immutable set search_path = '' as $$
  select case t
    when 'traffic_jam' then interval '30 minutes'
    when 'road_clear'  then interval '30 minutes'
    when 'police'      then interval '45 minutes'
    when 'accident'    then interval '60 minutes'
    when 'flooded'     then interval '3 hours'
    when 'power_off'   then interval '12 hours'
    when 'power_on'    then interval '12 hours'
  end
$$;

-- Nombre d'usagers différents nécessaires pour confirmer.
create function public.confirmations_needed(t public.report_type) returns int
language sql immutable set search_path = '' as $$
  select case when t in ('power_off', 'power_on') then 3 else 2 end
$$;

create function public.refresh_trust(p_user uuid) returns void
language sql security definer set search_path = '' as $$
  update public.contributors c set
    trust_score = (c.confirmed_count + 1)::real / (c.confirmed_count + c.rejected_count + 2),
    is_trusted  = c.confirmed_count >= 20
                  and (c.confirmed_count + 1)::real / (c.confirmed_count + c.rejected_count + 2) >= 0.8
  where c.user_id = p_user;
$$;

-- Réévalue un signalement : confirmé si assez d'usagers différents disent la même chose
-- au même endroit (300 m, ou même quartier pour le courant), ou si l'auteur est de confiance.
create function public.evaluate_report(p_id bigint) returns text
language plpgsql security definer set search_path = '' as $$
declare
  r        public.reports;
  n_users  int;
  n_no     int;
  trusted  boolean;
  ids      bigint[];
begin
  select * into r from public.reports where id = p_id;
  if r.status <> 'pending' then return r.status; end if;

  select coalesce(bool_or(c.is_trusted), false) into trusted
  from public.contributors c where c.user_id = r.user_id;

  -- signalements « jumeaux » encore valides
  select array_agg(o.id), count(distinct o.user_id) into ids, n_users
  from public.reports o
  where o.type = r.type
    and o.status in ('pending', 'confirmed')
    and o.expires_at > now()
    and (
      (r.type in ('power_off', 'power_on')
         and coalesce(o.quartier_id, o.quartier_txt) = coalesce(r.quartier_id, r.quartier_txt))
      or (r.type not in ('power_off', 'power_on') and o.geom is not null and r.geom is not null
         and extensions.st_dwithin(o.geom::extensions.geography, r.geom::extensions.geography, 300))
    );

  -- votes « oui, toujours vrai » d'autres usagers
  n_users := n_users + (select count(distinct v.user_id) from public.report_votes v
                        where v.report_id = r.id and v.agree and v.user_id <> r.user_id);
  select count(*) into n_no from public.report_votes v where v.report_id = r.id and not v.agree;

  if n_no >= 3 and n_no > n_users then
    update public.reports set status = 'rejected' where id = r.id;
    update public.contributors set rejected_count = rejected_count + 1 where user_id = r.user_id;
    perform public.refresh_trust(r.user_id);
    return 'rejected';
  end if;

  if trusted or n_users >= public.confirmations_needed(r.type) then
    update public.contributors c set confirmed_count = confirmed_count + 1
    where c.user_id in (select user_id from public.reports where id = any(ids) and status = 'pending');
    update public.reports set status = 'confirmed' where id = any(ids) and status = 'pending';
    perform public.refresh_trust(u) from unnest(array(select distinct user_id from public.reports where id = any(ids))) u;

    if r.type in ('power_off', 'power_on') and coalesce(r.quartier_id, r.quartier_txt) is not null then
      insert into public.power_status as p (quartier_key, is_on, since)
      values (coalesce(r.quartier_id, r.quartier_txt), r.type = 'power_on', now())
      on conflict (quartier_key) do update
        set is_on = excluded.is_on,
            since = case when p.is_on = excluded.is_on then p.since else excluded.since end,
            updated_at = now();
      -- TODO(MVP) : notifier les usagers ayant ce quartier en favori (Edge Function + FCM).
    end if;
    return 'confirmed';
  end if;
  return 'pending';
end;
$$;

-- ---------- RPC appelées par l'appli ---------------------------------

-- Reçoit un lot de signalements ; renvoie la liste des client_id traités
-- (acceptés OU refusés définitivement) pour que le téléphone vide sa file.
create function public.submit_reports(items jsonb) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
  uid      uuid := auth.uid();
  it       jsonb;
  done     jsonb := '[]'::jsonb;
  t        public.report_type;
  pt       extensions.geometry;
  at_time  timestamptz;
  q_id     text;
  a_id     text;
  new_id   bigint;
  recent   int;
begin
  if uid is null then raise exception 'non authentifié' using errcode = '28000'; end if;
  if jsonb_array_length(items) > 50 then raise exception 'lot trop gros' using errcode = '22023'; end if;

  insert into public.contributors (user_id) values (uid) on conflict do nothing;

  for it in select * from jsonb_array_elements(items) loop
    done := done || to_jsonb(it->>'client_id');

    -- 1. Validation de base
    begin
      t := (it->>'type')::public.report_type;
    exception when others then continue;
    end;
    at_time := to_timestamp((it->>'reported_at')::double precision);
    if at_time > now() + interval '5 minutes' or at_time < now() - interval '6 hours' then continue; end if;

    pt := null;
    if it ? 'lat' and it ? 'lon' then
      pt := extensions.st_setsrid(extensions.st_makepoint((it->>'lon')::float8, (it->>'lat')::float8), 4326);
      -- hors du Grand Conakry : position incohérente, on ignore
      if not extensions.st_intersects(pt, extensions.st_makeenvelope(-13.95, 9.35, -13.30, 9.95, 4326)) then continue; end if;
    end if;
    if pt is null and t not in ('power_off', 'power_on') then continue; end if;  -- le trafic exige une position

    -- 2. Anti-abus : 10 signalements max par 10 minutes et par usager
    select count(*) into recent from public.reports
    where user_id = uid and created_at > now() - interval '10 minutes';
    if recent >= 10 then continue; end if;

    -- même usager, même type, même endroit, moins de 10 min : doublon
    if exists (
      select 1 from public.reports o
      where o.user_id = uid and o.type = t and o.created_at > now() - interval '10 minutes'
        and (pt is null or o.geom is null
             or extensions.st_dwithin(o.geom::extensions.geography, pt::extensions.geography, 200))
    ) then continue; end if;

    -- 3. Rattachement au quartier et à l'axe le plus proche (150 m)
    q_id := null; a_id := null;
    if pt is not null then
      select id into q_id from public.quartiers where extensions.st_contains(geom, pt) limit 1;
      if t not in ('power_off', 'power_on') then
        select id into a_id from public.axes
        where extensions.st_dwithin(geom::extensions.geography, pt::extensions.geography, 150)
        order by geom operator(extensions.<->) pt limit 1;
      end if;
    end if;

    insert into public.reports (client_id, user_id, type, geom, quartier_id, quartier_txt, axis_id, reported_at, expires_at)
    values ((it->>'client_id')::uuid, uid, t, pt, q_id, nullif(trim(it->>'quartier'), ''), a_id,
            at_time, at_time + public.report_ttl(t))
    on conflict (client_id) do nothing
    returning id into new_id;

    if new_id is not null then
      update public.contributors set reports_count = reports_count + 1 where user_id = uid;
      perform public.evaluate_report(new_id);
    end if;
  end loop;
  return done;
end;
$$;

-- « Toujours bouché ? » oui / non
create function public.submit_votes(items jsonb) returns int
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := auth.uid();
  it  jsonb;
  n   int := 0;
  rid bigint;
begin
  if uid is null then raise exception 'non authentifié' using errcode = '28000'; end if;
  if jsonb_array_length(items) > 50 then raise exception 'lot trop gros' using errcode = '22023'; end if;
  for it in select * from jsonb_array_elements(items) loop
    rid := (it->>'report_id')::bigint;
    insert into public.report_votes (report_id, user_id, agree)
    select rid, uid, (it->>'agree')::boolean
    from public.reports r where r.id = rid and r.user_id <> uid and r.status in ('pending', 'confirmed')
    on conflict do nothing;
    if found then
      n := n + 1;
      -- un « non » sur un signalement confirmé raccourcit sa durée de vie
      update public.reports set expires_at = least(expires_at, now() + interval '10 minutes')
      where id = rid and status = 'confirmed' and not (it->>'agree')::boolean;
      perform public.evaluate_report(rid);
    end if;
  end loop;
  return n;
end;
$$;

create function public.submit_measurements(items jsonb) returns int
language plpgsql security definer set search_path = '' as $$
declare n int;
begin
  if auth.uid() is null then raise exception 'non authentifié' using errcode = '28000'; end if;
  if jsonb_array_length(items) > 500 then raise exception 'lot trop gros' using errcode = '22023'; end if;
  insert into public.network_measurements
    (quartier_key, operator, mcc_mnc, tech, dbm, level, down_kbps, latency_ms, measured_at)
  select nullif(trim(e->>'quartier'), ''), e->>'operator', e->>'mcc_mnc',
         case when e->>'tech' in ('2G','3G','4G','5G','none') then e->>'tech' else 'unknown' end,
         (e->>'dbm')::smallint,
         case when (e->>'level')::int between 0 and 4 then (e->>'level')::smallint end,
         (e->>'down_kbps')::int, (e->>'latency_ms')::int,
         to_timestamp((e->>'measured_at')::double precision)
  from jsonb_array_elements(items) e
  where to_timestamp((e->>'measured_at')::double precision) between now() - interval '8 days' and now() + interval '5 minutes';
  get diagnostics n = row_count;
  return n;
end;
$$;

-- État de la ville en une seule réponse compacte (quelques Ko compressés).
create function public.get_live_state() returns jsonb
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
               'ok', status = 'confirmed'))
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

-- Expiration automatique (appelée toutes les 5 min par pg_cron).
create function public.expire_reports() returns int
language sql security definer set search_path = '' as $$
  with u as (
    update public.reports set status = 'expired'
    where status in ('pending', 'confirmed') and expires_at < now()
    returning 1
  ) select count(*)::int from u
$$;

-- ---------- Droits ----------------------------------------------------

revoke all on function public.evaluate_report(bigint), public.refresh_trust(uuid), public.expire_reports()
  from public, anon, authenticated;
revoke all on function public.submit_reports(jsonb), public.submit_votes(jsonb),
  public.submit_measurements(jsonb), public.get_live_state() from public, anon;
grant execute on function public.submit_reports(jsonb), public.submit_votes(jsonb),
  public.submit_measurements(jsonb), public.get_live_state() to authenticated;
