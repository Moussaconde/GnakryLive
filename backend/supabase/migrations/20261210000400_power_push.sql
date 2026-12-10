-- Alerte « 💡 Le courant est revenu » par notification push (remplace le TODO de evaluate_report).
-- Quand le courant d'un quartier passe de coupé à revenu, une ligne est ajoutée à cette file ;
-- la fonction Edge notify-power la vide chaque minute et publie sur le sujet FCM « power_<quartier> ».
-- Aucun identifiant de téléphone n'est stocké ici : les téléphones s'abonnent aux sujets chez Google.
create table public.power_push_queue (
  id           bigint generated always as identity primary key,
  quartier_key text not null,
  since        timestamptz not null,
  created_at   timestamptz not null default now(),
  sent_at      timestamptz
);
create index power_push_queue_pending_idx on public.power_push_queue (id) where sent_at is null;
alter table public.power_push_queue enable row level security;  -- aucune règle : inaccessible aux appareils

create function public.queue_power_push() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  -- Seulement coupé -> revenu : pas d'alerte pour un premier état connu ni pour un courant déjà là.
  if tg_op = 'UPDATE' and new.is_on and not old.is_on then
    -- Les anciennes versions déclaraient le quartier en texte libre (« Madina ») : on publie
    -- sous l'id du référentiel quand le nom correspond, car les téléphones s'abonnent par id.
    insert into public.power_push_queue (quartier_key, since)
    values (coalesce(
      (select q.id from public.quartiers q where lower(q.nom) = lower(trim(new.quartier_key)) order by q.id limit 1),
      new.quartier_key), new.since);
  end if;
  return new;
end;
$$;

create trigger power_status_push after update of is_on on public.power_status
  for each row execute function public.queue_power_push();

-- Lot à envoyer (réservé au serveur). Marqué « envoyé » d'avance : au plus une alerte par retour du courant.
-- Les retours de plus de 30 min sont abandonnés (alerte trompeuse) ; la file est purgée après 7 jours.
create function public.take_power_pushes(max_rows int default 50)
returns table (quartier_key text, since bigint)
language plpgsql security definer set search_path = '' as $$
begin
  delete from public.power_push_queue where created_at < now() - interval '7 days';
  return query
    update public.power_push_queue q set sent_at = now()
    where q.id in (
      select p.id from public.power_push_queue p
      where p.sent_at is null and p.created_at > now() - interval '30 minutes'
      order by p.id limit least(greatest(max_rows, 1), 200)
      for update skip locked)
    returning q.quartier_key, extract(epoch from q.since)::bigint;
end;
$$;

revoke all on function public.queue_power_push() from public, anon, authenticated;
revoke all on function public.take_power_pushes(int) from public, anon, authenticated;
grant execute on function public.take_power_pushes(int) to service_role;

-- Y a-t-il quelque chose à envoyer ? (évite d'appeler la fonction Edge pour rien chaque minute)
create function public.power_pushes_pending() returns boolean
language sql stable security definer set search_path = '' as $$
  select exists (select 1 from public.power_push_queue where sent_at is null and created_at > now() - interval '30 minutes')
$$;
revoke all on function public.power_pushes_pending() from public, anon, authenticated;
