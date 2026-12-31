create table public.lifeos_items (
 owner uuid not null default auth.uid() references auth.users(id) on delete cascade,
 item text not null check (length(item) between 2 and 100),
 body jsonb not null check (jsonb_typeof(body)='object'),
 created_at timestamptz not null default now(),
 primary key(owner,item)
);
alter table public.lifeos_items enable row level security;
revoke all on public.lifeos_items from public, anon, authenticated;
grant select, insert, update, delete on public.lifeos_items to authenticated;
create policy own_lifeos on public.lifeos_items for all to authenticated
 using ((select auth.uid())=owner) with check ((select auth.uid())=owner);

create or replace function public.lifeos_sync(previous jsonb, current_data jsonb)
returns jsonb language plpgsql security invoker set search_path='' as $$
declare u uuid:=auth.uid(); k text; v jsonb; remote_body jsonb; days jsonb;
begin
 if u is null or jsonb_typeof(previous) is distinct from 'object' or jsonb_typeof(current_data) is distinct from 'object' then raise exception 'Invalid sync'; end if;
 perform pg_advisory_xact_lock(hashtextextended(u::text,0));
 delete from public.lifeos_items where owner=u and previous ? item and not(current_data ? item);
 for k,v in select key,value from jsonb_each(current_data) order by key loop
  if (previous->k) is not distinct from v then continue; end if;
  select body into remote_body from public.lifeos_items where owner=u and item=k;
  if v->>'t'='2' and remote_body is not null then
    select coalesce(jsonb_agg(d order by d),'[]') into days from (
      (select jsonb_array_elements_text(remote_body->'days') d except select jsonb_array_elements_text((previous->k)->'days'))
      union (select jsonb_array_elements_text(v->'days') except select jsonb_array_elements_text(previous->k->'days'))
      union (select jsonb_array_elements_text(v->'days') intersect select jsonb_array_elements_text(remote_body->'days'))
    ) merged;
    v:=jsonb_set(v,'{days}',days);
  end if;
  if left(k,1)='w' and remote_body is not null and v ? 'p' then
    -- Keep independent repayment additions and propagate removals from either side.
    with prior as (select value as p from jsonb_array_elements(previous->k->'p')),
         cloud as (select value as p from jsonb_array_elements(remote_body->'p')),
         phone as (select value as p from jsonb_array_elements(v->'p')),
         combined as (
           (select p from cloud except select p from prior)
           union (select p from phone except select p from prior)
           union (select p from phone intersect select p from cloud)
         )
    select coalesce(jsonb_agg(p order by p->>'d',p->>'uid'),'[]') into days from combined;
    v:=jsonb_set(v,'{p}',days);
    if ((previous->k)-'p') is not distinct from (v-'p') then v:=(remote_body-'p')||jsonb_build_object('p',days); end if;
  end if;
  insert into public.lifeos_items(owner,item,body) values(u,k,v)
    on conflict(owner,item) do update set body=excluded.body;
 end loop;
 return coalesce((select jsonb_object_agg(item,body) from public.lifeos_items where owner=u),'{}'::jsonb);
end $$;
revoke all on function public.lifeos_sync(jsonb,jsonb) from public,anon;
grant execute on function public.lifeos_sync(jsonb,jsonb) to authenticated;
