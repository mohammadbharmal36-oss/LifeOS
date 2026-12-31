begin;
insert into auth.users(id) values ('76117101-7418-4d2d-8f43-c662fcfe382a'),('76117101-7418-4d2d-8f43-c662fcfe382b');
set local role authenticated;
set local request.jwt.claim.sub='76117101-7418-4d2d-8f43-c662fcfe382a';
do $$begin
perform public.lifeos_sync('{}','{"l1":{"t":2,"days":["Mon"]},"w1":{"a":100}}');
if public.lifeos_sync('{"l1":{"t":2,"days":[]}}','{"l1":{"t":2,"days":["Tue"]}}') <> '{"l1":{"t":2,"days":["Mon","Tue"]},"w1":{"a":100}}'::jsonb then raise exception 'merge failed'; end if;
if public.lifeos_sync('{"w1":{"a":100}}','{}') ? 'w1' then raise exception 'delete failed'; end if;
perform public.lifeos_sync('{}','{"w2":{"a":900,"p":[{"uid":"x","a":100}]}}');
if jsonb_array_length(public.lifeos_sync('{"w2":{"a":900,"p":[]}}','{"w2":{"a":900,"p":[{"uid":"y","a":200}]}}')->'w2'->'p') <> 2 then raise exception 'repayment merge'; end if;
end$$;
set local request.jwt.claim.sub='76117101-7418-4d2d-8f43-c662fcfe382b';
select public.lifeos_sync('{}','{}') as other_user, has_function_privilege('anon','public.lifeos_sync(jsonb,jsonb)','execute') as anon_access;
rollback;
