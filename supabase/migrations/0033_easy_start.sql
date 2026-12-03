-- =====================================================================
-- Apticks · 0033_easy_start
-- Every subject starts easy: a player's first 3 duels in Coding, English
-- or GK are basic (difficulty 1) questions, as Aptitude's have been since
-- 0031, and a newcomer isn't raced on someone else's recorded run there
-- either. After 3 games, sets are as before. Safe to run more than once.
-- =====================================================================

-- Games played in a subject (Aptitude: as _aptitude_games in 0031).
create or replace function public._subject_games(p_user uuid, p_subject text) returns int
language sql stable security definer set search_path = '' as $$
  select case when p_subject = 'aptitude' then public._aptitude_games(p_user)
              else coalesce((select games from public.subject_ratings where user_id = p_user and subject = p_subject), 0) end
$$;
revoke execute on function public._subject_games(uuid, text) from public, anon, authenticated;

-- Coding, English and GK sets (0032), easy for a newcomer to the subject.
create or replace function public._new_set(p_users uuid[], p_subject text) returns bigint
language plpgsql security definer set search_path = '' as $$
declare
  ids bigint[];
  sid bigint;
  sec text;
  -- A newcomer to the subject (fewer than 3 games in it) gets easy questions.
  lvl real := case when exists (select 1 from unnest(p_users) u where public._subject_games(u, p_subject) < 3) then 1 end;
begin
  if p_subject = 'aptitude' then
    return public._new_set(p_users);
  end if;
  sec := case p_subject when 'coding' then 'coding' when 'english' then 'verbal' when 'gk' then 'gk' end;
  if sec is null then
    raise exception 'Unknown subject.';
  end if;

  select array_agg(id order by random()) into ids from (
    select id from (
      select distinct on (q.topic) c.id, c.ord
        from unnest(array(select public._pick(p_users, sec, 60, null, null, lvl))) with ordinality as c (id, ord)
        join public.questions q on q.id = c.id
       order by q.topic, c.ord) per_topic
     order by ord
     limit 5) chosen;
  if coalesce(array_length(ids, 1), 0) < 5 then
    raise exception 'Questions for this subject aren''t loaded yet.';
  end if;
  insert into public.duel_sets (question_ids, subject) values (ids, p_subject) returning id into sid;
  return sid;
end $$;

-- quick_match (0032): a newcomer in any subject skips recorded runs.
create or replace function public.quick_match(p_subject text)
returns json
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := public._require_player();
  my_rating int;
  existing uuid;
  existing_player uuid;
  existing_subject text;
  ghost public.duel_players;
  ghost_set bigint;
  bot uuid;
  d public.duels;
  new_player uuid;
  -- A newcomer's first Aptitude duels use fresh basic questions, so
  -- they aren't raced on someone else's recorded set.
  beginner boolean := public._subject_games(uid, p_subject) < 3;
begin
  if p_subject is null or p_subject not in ('aptitude', 'coding', 'english', 'gk') then
    raise exception 'Unknown subject.';
  end if;

  -- One at a time per player, so a double tap (or a retried request)
  -- can't start two quick matches at once.
  perform pg_advisory_xact_lock(hashtext('quick match:' || uid::text));
  -- Finish an open quick match before starting another, so a bad run
  -- can't be dodged.
  select x.id, me.id, coalesce(xs.subject, 'aptitude') into existing, existing_player, existing_subject
    from public.duels x
    join public.duel_players me on me.duel_id = x.id and me.user_id = uid
    left join public.duel_sets xs on xs.id = x.set_id
   where x.mode = 'quick' and not me.is_replay and me.finished_at is null
   order by x.created_at desc
   limit 1;
  if found then
    -- A run in another subject ends as it stands: you asked for this
    -- subject, so that's what you get. So does a run whose open question
    -- ran out (with the same 1.5 s grace as submit_answer). Otherwise
    -- carry on with it.
    if existing_subject <> p_subject or exists (
      select 1 from public.answers a join public.questions q on q.id = a.question_id
       where a.player_id = existing_player and a.answered_at is null
         and now() > a.sent_at + make_interval(secs => q.time_limit_s + 1.5)) then
      perform public._forfeit_run(existing_player);
    else
      return json_build_object('duel_id', existing, 'resumed', true);
    end if;
  end if;

  if (select count(*) from public.duels
       where created_by = uid and mode = 'quick'
         and created_at > now() - interval '1 hour') >= 60 then
    raise exception 'That''s a lot of matches. Take a short break and come back.';
  end if;

  my_rating := public._rating(uid, p_subject);

  select p.* into ghost
    from public.duel_players p
    join public.duels gd on gd.id = p.duel_id
    join public.duel_sets gs on gs.id = gd.set_id
    join public.profiles gp on gp.id = p.user_id
   where p.user_id <> uid
     and gs.subject = p_subject
     -- Aptitude no longer has a verbal question (English does): older
     -- Aptitude sets that have one aren't raced again.
     and (p_subject <> 'aptitude' or not exists (
           select 1 from unnest(gs.question_ids) qi join public.questions q on q.id = qi
            where q.section = 'verbal'))
     and not beginner
     and not gp.is_bot
     and gp.deleted_at is null
     and not p.is_replay
     and p.finished_at is not null
     and p.finished_at > now() - interval '60 days'
     and gd.mode <> 'daily'
     -- Only runs someone really played: an answer chosen on at least 4
     -- of the 5 questions, and at least one right.
     and p.correct >= 1
     and (select count(*) from public.answers ga
           where ga.player_id = p.id and ga.chosen_idx is not null) >= 4
     -- Never today's daily set: playing it early would spoil the daily.
     and not exists (select 1 from public.daily_sets ds
                      where ds.set_id = gd.set_id and ds.day >= public._today())
     and abs(coalesce(p.rating_before, public._rating(gp.id, p_subject)) - my_rating) <= 300
     and not exists (
       select 1 from public.duel_players mine
         join public.duels md on md.id = mine.duel_id
        where mine.user_id = uid and md.set_id = gd.set_id)
   order by abs(coalesce(p.rating_before, public._rating(gp.id, p_subject)) - my_rating) + random() * 150
   limit 1;

  if found then
    select set_id into ghost_set from public.duels where id = ghost.duel_id;
    insert into public.duels (code, mode, set_id, created_by)
    values (public._new_code(), 'quick', ghost_set, uid)
    returning * into d;

    insert into public.duel_players
      (duel_id, user_id, seat, is_replay, current_q, score, correct, total_ms, started_at, finished_at)
    values
      (d.id, ghost.user_id, 1, true, ghost.current_q, ghost.score, ghost.correct, ghost.total_ms,
       ghost.started_at, ghost.finished_at)
    returning id into new_player;

    insert into public.answers
      (player_id, q_index, question_id, sent_at, answered_at, chosen_idx, is_correct, points)
    select new_player, q_index, question_id, sent_at, answered_at, chosen_idx, is_correct, points
      from public.answers where player_id = ghost.id;
  else
    -- A bot of this subject near your rating: Coding and English bots
    -- have a rating in their subject; Aptitude's bots have none.
    select p.id into bot
      from public.profiles p
      left join public.subject_ratings r on r.user_id = p.id and r.subject = p_subject
     where p.is_bot and p.deleted_at is null
       and case when p_subject = 'aptitude'
                then not exists (select 1 from public.subject_ratings x where x.user_id = p.id)
                else r.user_id is not null end
     order by abs(coalesce(r.rating, p.rating) - my_rating) + random() * 140
     limit 1;
    if bot is null then
      select id into bot
        from public.profiles
       where is_bot
       order by abs(rating - my_rating) + random() * 140
       limit 1;
    end if;

    insert into public.duels (code, mode, set_id, created_by)
    values (public._new_code(), 'quick', public._new_set(array[uid], p_subject), uid)
    returning * into d;
    perform public._bot_run(d.id, bot);
  end if;

  insert into public.duel_players (duel_id, user_id, seat) values (d.id, uid, 2);
  return json_build_object('duel_id', d.id, 'resumed', false);
end $$;

notify pgrst, 'reload schema';
