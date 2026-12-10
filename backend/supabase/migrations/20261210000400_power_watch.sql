-- État du courant pour quelques quartiers seulement (les favoris de l'usager).
-- Appelé en arrière-plan environ une fois par heure pour l'alerte « le courant est revenu » :
-- la réponse tient en quelques centaines d'octets, bien moins que get_live_state.
create or replace function public.get_power_status(keys text[]) returns jsonb
language sql stable security definer set search_path = '' as $$
  select coalesce(jsonb_object_agg(quartier_key, jsonb_build_object(
           's', case when is_on then 'on' else 'off' end,
           'since', extract(epoch from since)::bigint)), '{}'::jsonb)
  from public.power_status
  where quartier_key = any((coalesce(keys, '{}'::text[]))[1:10])  -- 10 quartiers au plus
    and updated_at > now() - interval '24 hours'
$$;

revoke all on function public.get_power_status(text[]) from public, anon;
grant execute on function public.get_power_status(text[]) to authenticated;
