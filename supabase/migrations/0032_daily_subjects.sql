-- =====================================================================
-- Apticks · 0032_daily_subjects
--
-- 1. GK becomes the fourth subject: static GK questions (section 'gk',
--    supabase/seed-gk-*.sql) in Quick Match, friend duels and the boards,
--    with its own rating and 50 GK bots. Questions can now carry a
--    valid_until date (for current affairs later); after it they're
--    never picked again.
-- 2. The Daily, one per subject: Aptitude, Coding, English and GK each
--    have their own five questions a day, the same for everyone in that
--    subject, easy to hard with a "boss" question last. daily_today()
--    gives Home everything about today in one call; daily_result() puts a
--    finished Daily next to everyone else's (rank, share beaten, college,
--    how many got each question). Any one Daily keeps your streak, as a
--    duel always has. daily_challenge() with no subject (the apps already
--    out) still opens the Aptitude Daily.
-- 3. The Daily Puzzle: one of the five games each day, seeded so everyone
--    gets the same puzzles, one try, a board for the day.
-- 4. Sprint: three minutes, as many questions as you can, combos, a
--    weekly board (Aptitude, English, GK).
--
-- Additive: nothing the apps already out call changes shape.
-- Safe to run more than once. Load supabase/seed-gk-1..2.sql after it.
-- =====================================================================

-- GK as a subject ---------------------------------------------------------------

alter table public.questions drop constraint if exists questions_section_check;
alter table public.questions add constraint questions_section_check
  check (section in ('quant', 'reasoning', 'verbal', 'coding', 'gk'));
alter table public.questions add column if not exists valid_until date;

alter table public.duel_sets drop constraint if exists duel_sets_subject_check;
alter table public.duel_sets add constraint duel_sets_subject_check
  check (subject in ('aptitude', 'coding', 'english', 'gk'));
alter table public.subject_ratings drop constraint if exists subject_ratings_subject_check;
alter table public.subject_ratings add constraint subject_ratings_subject_check
  check (subject in ('coding', 'english', 'gk'));

-- A Daily per subject: today's Aptitude set (and every earlier one) keeps
-- its row as 'aptitude'.
alter table public.daily_sets add column if not exists subject text not null default 'aptitude';
alter table public.daily_sets drop constraint if exists daily_sets_subject_check;
alter table public.daily_sets add constraint daily_sets_subject_check
  check (subject in ('aptitude', 'coding', 'english', 'gk'));
do $$
begin
  if exists (select 1 from pg_constraint where conname = 'daily_sets_pkey'
              and pg_get_constraintdef(oid) = 'PRIMARY KEY (day)') then
    alter table public.daily_sets drop constraint daily_sets_pkey;
    alter table public.daily_sets add primary key (day, subject);
  end if;
end $$;

-- _pick (0031) skips questions past their valid_until.
create or replace function public._pick(p_users uuid[], p_section text, p_n int, p_visual boolean default null,
                                        p_company text default null, p_level real default null)
returns setof bigint
language sql security definer set search_path = '' as $$
  with history as (
    select a.question_id,
           max(coalesce(a.answered_at, a.sent_at)) as last_seen,
           bool_or(a.is_correct is not true) as missed
      from public.answers a
      join public.duel_players dp on dp.id = a.player_id
     where dp.user_id = any(p_users) and not dp.is_replay
     group by a.question_id
  ),
  pool as (
    select q.id, q.difficulty,
           h.question_id is not null as seen, h.missed, h.last_seen,
           (p_level <= 1 and q.template like 'basic\_%') as basic_first
      from public.questions q
      left join history h on h.question_id = q.id
     where q.status = 'active'
       and q.section = p_section
       and (q.valid_until is null or q.valid_until >= public._today())
       and (p_visual is null or (q.option_figures is not null) = p_visual)
       and (p_company is null or p_company = any(q.company_tags))
  ),
  weights as (
    select greatest(0, 1 - abs(1 - p_level)) as w1,
           greatest(0, 1 - abs(2 - p_level)) as w2,
           greatest(0, 1 - abs(3 - p_level)) as w3
  ),
  slots as (
    select case when s.r * (w.w1 + w.w2 + w.w3) < w.w1 then 1
                when s.r * (w.w1 + w.w2 + w.w3) < w.w1 + w.w2 then 2
                else 3 end as d
      from (select random() as r from generate_series(1, p_n)) s, weights w
     where p_level is not null
  ),
  need as (select d, count(*) as n from slots group by d),
  ranked as (
    select p.id, p.difficulty,
           row_number() over (partition by p.difficulty
                              order by p.seen, p.missed desc, p.last_seen, p.basic_first desc, random()) as rn
      from pool p
  ),
  chosen as (
    select r.id, 0 as pass, r.rn as k
      from ranked r join need n on n.d = r.difficulty and r.rn <= n.n
    union all
    select p.id, 1, row_number() over (
             order by p.seen, p.missed desc, p.last_seen,
                      case when p_level is null then 0 else abs(p.difficulty - p_level) end, random())
      from pool p
  )
  select id from chosen group by id order by min(pass), min(k) limit p_n
$$;

-- Coding, English and GK sets (0024, plus GK).
create or replace function public._new_set(p_users uuid[], p_subject text) returns bigint
language plpgsql security definer set search_path = '' as $$
declare
  ids bigint[];
  sid bigint;
  sec text;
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
        from unnest(array(select public._pick(p_users, sec, 60))) with ordinality as c (id, ord)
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

-- quick_match (0031), create_room and set_room_subject (0024) and the
-- subject boards (0025), with GK.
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
  beginner boolean := p_subject = 'aptitude' and public._aptitude_games(uid) < 3;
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

create or replace function public.create_room(p_subject text) returns json
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := public._require_member();
  d public.duels;
begin
  if p_subject is null or p_subject not in ('aptitude', 'coding', 'english', 'gk') then
    raise exception 'Unknown subject.';
  end if;
  if (select count(*) from public.duels
       where created_by = uid and parent_id is null
         and created_at > now() - interval '1 hour') >= 30 then
    raise exception 'Too many new duels. Try again in a few minutes.';
  end if;

  insert into public.duels (code, mode, set_id, created_by)
  values (public._new_code(), 'live', public._new_set(array[uid], p_subject), uid)
  returning * into d;
  insert into public.duel_players (duel_id, user_id, seat, seen_at) values (d.id, uid, 1, now());
  return json_build_object('duel_id', d.id, 'code', d.code, 'subject', p_subject);
end $$;

create or replace function public.set_room_subject(p_duel_id uuid, p_subject text) returns json
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := public._require_member();
  d public.duels;
begin
  if p_subject is null or p_subject not in ('aptitude', 'coding', 'english', 'gk') then
    raise exception 'Unknown subject.';
  end if;
  select * into d from public.duels where id = p_duel_id for update;
  if not found or d.mode <> 'live' or not exists (
       select 1 from public.duel_players where duel_id = d.id and user_id = uid and seat = 1) then
    raise exception 'Only the player who opened the room can change it.';
  end if;
  if d.starts_at is not null or d.expires_at <= now()
     or exists (select 1 from public.duel_players where duel_id = d.id and seat = 2) then
    raise exception 'Your friend is already in, so the subject is set.';
  end if;

  if public._set_subject(d.set_id) <> p_subject then
    update public.duels set set_id = public._new_set(array[uid], p_subject) where id = d.id;
  end if;
  return json_build_object('subject', p_subject);
end $$;

create or replace function public.leaderboard(p_scope text, p_limit int, p_subject text)
returns json
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := public._require_player();
  my_college int;
  week_start timestamptz :=
    date_trunc('week', now() at time zone 'Asia/Kolkata') at time zone 'Asia/Kolkata';
  r json;
begin
  if p_scope not in ('college', 'india') then
    raise exception 'Unknown leaderboard.';
  end if;
  if p_subject is null or p_subject not in ('aptitude', 'coding', 'english', 'gk') then
    raise exception 'Unknown subject.';
  end if;
  select college_id into my_college from public.profiles where id = uid;

  with players as (
    select pr.id, pr.display_name, pr.grad_year, pr.college_id,
           case when p_subject = 'aptitude' then pr.rating else sr.rating end as rating
      from public.profiles pr
      left join public.subject_ratings sr on sr.user_id = pr.id and sr.subject = p_subject
     where not pr.is_bot
       and pr.deleted_at is null
       and (p_scope = 'india' or pr.college_id = my_college)
       and case when p_subject = 'aptitude' then pr.last_played_on is not null
                else coalesce(sr.games, 0) > 0 end
  ), ranked as (
    select x.*, c.name as college, rank() over (order by x.rating desc) as rnk
      from players x
      left join public.colleges c on c.id = x.college_id
  ), shown as (
    select * from ranked order by rnk, display_name limit least(greatest(p_limit, 1), 100)
  )
  select json_build_object(
           'scope',   p_scope,
           'subject', p_subject,
           'college', (select name from public.colleges where id = my_college),
           'players', (select count(*) from ranked),
           'rows',    coalesce((select json_agg(json_build_object(
                                         'id',         x.id,
                                         'rank',       x.rnk,
                                         'name',       x.display_name,
                                         'rating',     x.rating,
                                         'college',    x.college,
                                         'grad_year',  x.grad_year,
                                         'week_delta', public._week_delta(x.id, week_start, p_subject),
                                         'is_me',      x.id = uid)
                                       order by x.rnk, x.display_name)
                                  from shown x),
                               '[]'::json),
           'me',      (select json_build_object(
                                'id',         x.id,
                                'rank',       x.rnk,
                                'name',       x.display_name,
                                'rating',     x.rating,
                                'college',    x.college,
                                'grad_year',  x.grad_year,
                                'week_delta', public._week_delta(x.id, week_start, p_subject),
                                'is_me',      true)
                         from ranked x where x.id = uid)
         ) into r;
  return r;
end $$;

create or replace function public._subjects_json(p_user uuid) returns json
language sql stable security definer set search_path = '' as $$
  select json_build_object(
    'aptitude', json_build_object(
                  'rating', p.rating,
                  'games',  greatest(0, p.games_played - coalesce((select sum(games) from public.subject_ratings where user_id = p.id), 0))::int),
    'coding',   json_build_object(
                  'rating', public._rating(p.id, 'coding'),
                  'games',  coalesce((select games from public.subject_ratings where user_id = p.id and subject = 'coding'), 0)),
    'english',  json_build_object(
                  'rating', public._rating(p.id, 'english'),
                  'games',  coalesce((select games from public.subject_ratings where user_id = p.id and subject = 'english'), 0)),
    'gk',       json_build_object(
                  'rating', public._rating(p.id, 'gk'),
                  'games',  coalesce((select games from public.subject_ratings where user_id = p.id and subject = 'gk'), 0)))
    from public.profiles p
   where p.id = p_user
$$;

-- Bots -------------------------------------------------------------------------

-- 50 GK bots, built like the Coding and English ones in 0026: ratings
-- spread from about 800 to about 1,980, games and wins fixed per name, a
-- name that's already a bot skipped. One statement (no temporary table).
with b as (
    select 'gk' as subject, g.ord, g.name,
           (array[
             'Reads the newspaper daily', 'Capitals of the world, sorted', 'Polity notes in my pocket',
             'Knows every important day', 'History buff', 'Static GK every morning',
             'Quiz club regular', 'Maps on my wall', 'Science facts collector',
             'Books and authors fan', 'Never misses an Article number', 'Space nerd'
           ])[1 + ((g.ord - 1) % 12)::int] as tagline
      from unnest(array[
        'Aarush V.', 'Bhavya K.', 'Chirag S.', 'Diya M.', 'Eshan P.', 'Falguni R.', 'Gaurav T.', 'Hansika B.',
        'Inder J.', 'Jahnvi S.', 'Kunal A.', 'Lavanya P.', 'Madhav R.', 'Nandini K.', 'Om P.', 'Prerna D.',
        'Raghav N.', 'Sakshi G.', 'Tarun B.', 'Uma S.', 'Varun D.', 'Wamika J.', 'Yash K.', 'Zoya M.',
        'Abhay R.', 'Bindu T.', 'Chetan V.', 'Divya L.', 'Ekansh M.', 'Fiza A.', 'Girish N.', 'Hiral P.',
        'Ishita B.', 'Jayant K.', 'Kavya R.', 'Lakshay S.', 'Mansi T.', 'Nikhil G.', 'Oorja S.', 'Parth M.',
        'Ritika J.', 'Siddharth V.', 'Tanvi P.', 'Utkarsh D.', 'Vedika N.', 'Wasim K.', 'Yukta S.', 'Zubin R.',
        'Akanksha D.', 'Bharat L.'
      ]) with ordinality as g(name, ord)
), n0 as (
  select b.subject, b.name, b.tagline,
         (800 + ((b.ord * 37) % 50) * 24 + (abs(hashtext(b.name)::bigint) % 15) - 7)::int as rating,
         (20 + abs(hashtext(b.name || ' games')::bigint) % 260)::int as games,
         (array['steady', 'speedster', 'careful', 'streaky', 'guesser'])[1 + b.ord % 5] as style
    from b
), n as (
  select n0.*,
         round(n0.games * least(0.8, greatest(0.25,
           0.30 + (n0.rating - 800) / 2700.0 + ((abs(hashtext(n0.name || ' wins')::bigint) % 11) - 5) / 100.0)))::int as wins
    from n0
), added as (
  insert into public.profiles (id, display_name, rating, games_played, wins, is_bot, tagline, created_at)
  select gen_random_uuid(), n.name, n.rating, n.games, n.wins, true, n.tagline,
         now() - make_interval(days => (20 + abs(hashtext(n.name || ' joined')::bigint) % 60)::int)
    from n
   where not exists (select 1 from public.profiles p where p.is_bot and p.display_name = n.name)
  returning id, display_name
), bots as (
  select id, display_name from added
  union all
  select id, display_name from public.profiles where is_bot
), ratings as (
  insert into public.subject_ratings (user_id, subject, rating, games, wins)
  select bots.id, n.subject, n.rating, n.games, n.wins
    from n join bots on bots.display_name = n.name
  on conflict (user_id, subject) do nothing
)
insert into public.bot_traits (bot_id, style)
select bots.id, n.style
  from n join bots on bots.display_name = n.name
on conflict (bot_id) do nothing;

-- The Daily, one per subject -----------------------------------------------------

-- Today's set in a subject: easy to hard (two easy, two medium, one hard
-- "boss" question last), five different topics, the least-played
-- questions first, and nothing from a Daily of the past year. Aptitude is
-- quant, reasoning, quant, reasoning, quant. Each rule is dropped in turn
-- only when the bank runs short.
create or replace function public._daily_set(p_subject text) returns bigint
language plpgsql security definer set search_path = '' as $$
declare
  secs text[];
  diffs int[] := array[1, 1, 2, 2, 3];
  used bigint[];
  ids bigint[] := '{}';
  topics text[] := '{}';
  qid bigint;
  qtopic text;
  sid bigint;
  v_today date := public._today();
begin
  secs := case p_subject
            when 'aptitude' then array['quant', 'reasoning', 'quant', 'reasoning', 'quant']
            when 'coding'   then array_fill('coding'::text, array[5])
            when 'english'  then array_fill('verbal'::text, array[5])
            when 'gk'       then array_fill('gk'::text, array[5])
          end;
  if secs is null then
    raise exception 'Unknown subject.';
  end if;
  used := array(select unnest(s.question_ids)
                  from public.daily_sets ds join public.duel_sets s on s.id = ds.set_id
                 where ds.day > v_today - 365);

  for i in 1..5 loop
    qid := null;
    for pass in 1..3 loop
      select q.id, q.topic into qid, qtopic
        from public.questions q
       where q.status = 'active'
         and q.section = secs[i]
         and (q.valid_until is null or q.valid_until >= v_today)
         and q.id <> all(ids)
         and (pass = 3 or q.topic <> all(topics))
         and (pass >= 2 or q.id <> all(used))
       order by abs(q.difficulty - diffs[i]), q.served, random()
       limit 1;
      exit when qid is not null;
    end loop;
    if qid is null then
      raise exception 'Questions for this subject aren''t loaded yet.';
    end if;
    ids := ids || qid;
    topics := topics || qtopic;
  end loop;

  insert into public.duel_sets (question_ids, subject) values (ids, p_subject) returning id into sid;
  return sid;
end $$;
revoke execute on function public._daily_set(text) from public, anon, authenticated;

-- Today's Daily in a subject: your run if you have one, else a new one.
create or replace function public.daily_challenge(p_subject text) returns json
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := public._require_player();
  v_today date := public._today();
  sid bigint;
  did uuid;
begin
  if p_subject is null or p_subject not in ('aptitude', 'coding', 'english', 'gk') then
    raise exception 'Unknown subject.';
  end if;
  -- One at a time per player (a double tap can't start two), and one set
  -- per subject per day however many players open it at once.
  perform pg_advisory_xact_lock(hashtext('daily challenge:' || uid::text));
  select set_id into sid from public.daily_sets where day = v_today and subject = p_subject;
  if not found then
    perform pg_advisory_xact_lock(hashtext('daily set:' || p_subject || ':' || v_today::text));
    select set_id into sid from public.daily_sets where day = v_today and subject = p_subject;
    if not found then
      insert into public.daily_sets (day, subject, set_id) values (v_today, p_subject, public._daily_set(p_subject));
      select set_id into sid from public.daily_sets where day = v_today and subject = p_subject;
    end if;
  end if;

  select d.id into did
    from public.duels d
    join public.duel_players p on p.duel_id = d.id and p.user_id = uid
   where d.mode = 'daily' and d.set_id = sid;
  if found then
    return json_build_object('duel_id', did);
  end if;

  insert into public.duels (code, mode, set_id, created_by, expires_at)
  values (public._new_code(), 'daily', sid, uid, now() + interval '1 day')
  returning id into did;
  insert into public.duel_players (duel_id, user_id, seat) values (did, uid, 1);
  return json_build_object('duel_id', did);
end $$;

-- The apps already out open the Aptitude Daily, as before.
create or replace function public.daily_challenge() returns json
language plpgsql security definer set search_path = '' as $$
begin
  return public.daily_challenge('aptitude');
end $$;

-- The subject you play most (the last 30 days), for "Your Daily".
create or replace function public._main_subject(p_user uuid) returns text
language sql stable security definer set search_path = '' as $$
  select coalesce((
    select coalesce(s.subject, 'aptitude')
      from public.duel_players p
      join public.duels d on d.id = p.duel_id
      join public.duel_sets s on s.id = d.set_id
     where p.user_id = p_user and not p.is_replay and p.finished_at > now() - interval '30 days'
     group by 1
     order by count(*) desc, max(p.finished_at) desc
     limit 1), 'aptitude')
$$;
revoke execute on function public._main_subject(uuid) from public, anon, authenticated;

-- A short public name: "Riya S." (a guest keeps "Player 1234").
create or replace function public._short_name(p_name text) returns text
language sql immutable set search_path = '' as $$
  select case when btrim(p_name) ~ '^Player [0-9]+$' then btrim(p_name)
              else split_part(btrim(p_name), ' ', 1)
                   || coalesce(' ' || left(nullif(split_part(btrim(p_name), ' ', 2), ''), 1) || '.', '') end
$$;

-- The Daily Puzzle: one of the five games each day, the same puzzles for
-- everyone (the app seeds the game with `seed`), one try.
create or replace function public._puzzle_game(p_day date) returns text
language sql immutable set search_path = '' as $$
  select (array['dart', 'code', 'words', 'seat', 'lock'])[1 + (((p_day - date '2026-01-01') % 5) + 5) % 5]
$$;

create table if not exists public.puzzle_scores (
  day       date not null,
  user_id   uuid not null references public.profiles (id) on delete cascade,
  game      text not null check (game in ('dart', 'code', 'words', 'seat', 'lock')),
  score     int  not null check (score between 0 and 100000),
  played_at timestamptz not null default now(),
  primary key (day, user_id)
);
create index if not exists puzzle_scores_board on public.puzzle_scores (day, score desc);
alter table public.puzzle_scores enable row level security;

create or replace function public._puzzle_json(p_user uuid, p_day date) returns json
language sql stable security definer set search_path = '' as $$
  select json_build_object(
    'game',    public._puzzle_game(p_day),
    'seed',    p_day - date '2026-01-01',
    'done',    me.user_id is not null,
    'score',   me.score,
    'players', (select count(*) from public.puzzle_scores where day = p_day),
    'rank',    case when me.user_id is null then null
                    else 1 + (select count(*) from public.puzzle_scores x where x.day = p_day and x.score > me.score) end,
    'best',    (select max(score) from public.puzzle_scores where day = p_day),
    'top',     coalesce((select json_agg(json_build_object('name', public._short_name(pr.display_name), 'score', t.score,
                                                         'is_me', t.user_id = p_user) order by t.score desc, t.played_at)
                            from (select * from public.puzzle_scores where day = p_day
                                   order by score desc, played_at limit 10) t
                            join public.profiles pr on pr.id = t.user_id), '[]'::json)
  )
  from (select 1) one
  left join public.puzzle_scores me on me.day = p_day and me.user_id = p_user
$$;
revoke execute on function public._puzzle_json(uuid, date) from public, anon, authenticated;

-- Today in one call, for Home and the Daily screen: each subject's Daily
-- (done or not, your score and rank, how many have played), the puzzle,
-- and the subject you play most.
create or replace function public.daily_today() returns json
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := public._require_player();
  v_today date := public._today();
begin
  return json_build_object(
    'day',      v_today,
    'main',     public._main_subject(uid),
    'subjects', (
      select json_agg(json_build_object(
               'subject',  s.subject,
               'started',  me.id is not null,
               'done',     me.finished_at is not null,
               'duel_id',  me.duel_id,
               'correct',  me.correct,
               'score',    me.score,
               'total_ms', me.total_ms,
               'grid',     (select json_agg(coalesce(a.is_correct, false) order by a.q_index)
                              from public.answers a where a.player_id = me.id and me.finished_at is not null),
               'players',  coalesce(board.n, 0),
               'rank',     case when me.finished_at is null then null else 1 + coalesce(board.better, 0) end)
             order by s.ord)
        from (values ('aptitude', 1), ('coding', 2), ('english', 3), ('gk', 4)) s (subject, ord)
        left join public.daily_sets ds on ds.day = v_today and ds.subject = s.subject
        left join lateral (
          select p.* from public.duels d join public.duel_players p on p.duel_id = d.id
           where d.mode = 'daily' and d.set_id = ds.set_id and p.user_id = uid limit 1) me on true
        left join lateral (
          select count(*) as n,
                 count(*) filter (where me.finished_at is not null
                                    and (x.score > me.score or (x.score = me.score and x.total_ms < me.total_ms))) as better
            from public.duels d join public.duel_players x on x.duel_id = d.id
           where d.mode = 'daily' and d.set_id = ds.set_id and x.finished_at is not null) board on true),
    'puzzle',   public._puzzle_json(uid, v_today)
  );
end $$;

-- A finished Daily, compared with everyone who played the same set: your
-- rank, the share of players you beat, your place in your college, how
-- many got each question right, and the top five.
create or replace function public.daily_result(p_duel_id uuid) returns json
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := public._require_player();
  d public.duels;
  me public.duel_players;
  my_college int;
  r json;
begin
  select * into d from public.duels where id = p_duel_id;
  if not found or d.mode <> 'daily' then
    raise exception 'That isn''t a Daily.';
  end if;
  select * into me from public.duel_players where duel_id = d.id and user_id = uid;
  if not found then
    raise exception 'You are not in this duel.';
  end if;
  if me.finished_at is null then
    return null;
  end if;
  select college_id into my_college from public.profiles where id = uid;

  with runs as (
    select p.id, p.user_id, p.score, p.total_ms, p.correct, p.finished_at, pr.display_name, pr.college_id
      from public.duels x
      join public.duel_players p on p.duel_id = x.id
      join public.profiles pr on pr.id = p.user_id
     where x.mode = 'daily' and x.set_id = d.set_id and p.finished_at is not null
  ), ranked as (
    select runs.*, rank() over (order by score desc, total_ms) as rnk from runs
  )
  select json_build_object(
    'subject',  (select coalesce(s.subject, 'aptitude') from public.duel_sets s where s.id = d.set_id),
    'players',  (select count(*) from runs),
    'rank',     (select rnk from ranked where id = me.id),
    'beat_pct', (select case when count(*) > 1 then
                          round(100.0 * count(*) filter (where score < me.score or (score = me.score and total_ms > me.total_ms))
                                / (count(*) - 1))::int end
                   from runs),
    'college',  case when my_college is null then null else (
                  select json_build_object(
                           'name',    (select name from public.colleges where id = my_college),
                           'players', count(*),
                           'rank',    1 + count(*) filter (where score > me.score or (score = me.score and total_ms < me.total_ms)))
                    from runs where college_id = my_college) end,
    'q_rates',  (select json_agg(rate order by q_index) from (
                   select a.q_index, round(100.0 * avg((a.is_correct is true)::int))::int as rate
                     from runs join public.answers a on a.player_id = runs.id
                    group by a.q_index) qr),
    'top',      (select json_agg(json_build_object('name', public._short_name(display_name), 'score', score,
                                                   'correct', correct, 'total_ms', total_ms, 'is_me', id = me.id)
                                 order by rnk, finished_at)
                   from (select * from ranked order by rnk, finished_at limit 5) t)
  ) into r;
  return r;
end $$;

-- Record today's puzzle score (the first one counts) and get the board.
create or replace function public.daily_puzzle_submit(p_game text, p_score int) returns json
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := public._require_player();
  v_today date := public._today();
begin
  if p_game is distinct from public._puzzle_game(v_today) then
    raise exception 'That isn''t today''s puzzle.';
  end if;
  insert into public.puzzle_scores (day, user_id, game, score)
  values (v_today, uid, p_game, least(greatest(coalesce(p_score, 0), 0), 100000))
  on conflict (day, user_id) do nothing;
  return public._puzzle_json(uid, v_today);
end $$;

create or replace function public.daily_puzzle() returns json
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := public._require_player();
begin
  return public._puzzle_json(uid, public._today());
end $$;

-- Sprint ------------------------------------------------------------------------------

-- Three minutes, as many questions as you can (easy and medium, no
-- pictures, no code). Right answers in a row build a combo: x2 from the
-- third, x3 from the sixth. A wrong answer or a skip ends the combo.
-- Every answer is checked here, as in duels. A weekly board per subject.
create table if not exists public.sprint_runs (
  id          uuid primary key default gen_random_uuid(),
  user_id     uuid not null references public.profiles (id) on delete cascade,
  subject     text not null check (subject in ('aptitude', 'english', 'gk')),
  started_at  timestamptz not null default now(),
  ends_at     timestamptz not null,
  score       int not null default 0,
  correct     int not null default 0,
  answered    int not null default 0,
  combo       int not null default 0,
  best_combo  int not null default 0,
  finished_at timestamptz
);
create index if not exists sprint_runs_board on public.sprint_runs (subject, started_at);
create index if not exists sprint_runs_user on public.sprint_runs (user_id, started_at desc);
alter table public.sprint_runs enable row level security;

create table if not exists public.sprint_answers (
  run_id      uuid not null references public.sprint_runs (id) on delete cascade,
  idx         smallint not null,
  question_id bigint not null references public.questions (id),
  sent_at     timestamptz not null default now(),
  answered_at timestamptz,
  chosen_idx  smallint,
  is_correct  boolean,
  points      int not null default 0,
  primary key (run_id, idx)
);
alter table public.sprint_answers enable row level security;

-- The open question of a run (a new one if none is open).
create or replace function public._sprint_question(p_run public.sprint_runs) returns json
language plpgsql security definer set search_path = '' as $$
declare
  a public.sprint_answers;
  q public.questions;
  sec text;
begin
  select * into a from public.sprint_answers where run_id = p_run.id and answered_at is null order by idx desc limit 1;
  if not found then
    sec := case p_run.subject
             when 'aptitude' then (array['quant', 'reasoning'])[1 + floor(random() * 2)::int]
             when 'english' then 'verbal'
             else 'gk' end;
    select x.* into q
      from public.questions x
     where x.status = 'active' and x.section = sec and x.difficulty <= 2
       and x.figure is null and x.option_figures is null and x.code is null
       and (x.valid_until is null or x.valid_until >= public._today())
       and not exists (select 1 from public.sprint_answers sa where sa.run_id = p_run.id and sa.question_id = x.id)
     order by exists (select 1 from public.sprint_answers sa join public.sprint_runs sr on sr.id = sa.run_id
                       where sr.user_id = p_run.user_id and sa.question_id = x.id), random()
     limit 1;
    if not found then
      return null;
    end if;
    insert into public.sprint_answers (run_id, idx, question_id)
    values (p_run.id, coalesce((select max(idx) + 1 from public.sprint_answers where run_id = p_run.id), 0), q.id)
    returning * into a;
  else
    select * into q from public.questions where id = a.question_id;
  end if;
  return json_build_object('idx', a.idx, 'section', q.section, 'topic', q.topic, 'body', q.body, 'options', q.options);
end $$;
revoke execute on function public._sprint_question(public.sprint_runs) from public, anon, authenticated;

create or replace function public._sprint_state(p_run public.sprint_runs, p_user uuid) returns json
language plpgsql security definer set search_path = '' as $$
declare
  week_start timestamptz := date_trunc('week', now() at time zone 'Asia/Kolkata') at time zone 'Asia/Kolkata';
  best_before int;
begin
  if p_run.finished_at is null then
    return json_build_object('run_id', p_run.id, 'done', false, 'subject', p_run.subject,
      'remaining_ms', greatest(0, (extract(epoch from (p_run.ends_at - now())) * 1000)::int),
      'score', p_run.score, 'correct', p_run.correct, 'answered', p_run.answered, 'combo', p_run.combo,
      'question', public._sprint_question(p_run));
  end if;
  select max(score) into best_before from public.sprint_runs
   where user_id = p_user and subject = p_run.subject and id <> p_run.id and finished_at is not null;
  return json_build_object('run_id', p_run.id, 'done', true, 'subject', p_run.subject,
    'score', p_run.score, 'correct', p_run.correct, 'answered', p_run.answered, 'best_combo', p_run.best_combo,
    'best_before', best_before,
    'week_rank', (select 1 + count(*) from (
                    select user_id, max(score) as best from public.sprint_runs
                     where subject = p_run.subject and started_at >= week_start and finished_at is not null
                     group by user_id) w
                   where w.best > (select max(score) from public.sprint_runs
                                    where user_id = p_user and subject = p_run.subject
                                      and started_at >= week_start and finished_at is not null)),
    'week_players', (select count(distinct user_id) from public.sprint_runs
                      where subject = p_run.subject and started_at >= week_start and finished_at is not null));
end $$;
revoke execute on function public._sprint_state(public.sprint_runs, uuid) from public, anon, authenticated;

create or replace function public.sprint_start(p_subject text) returns json
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := public._require_player();
  run public.sprint_runs;
begin
  if p_subject is null or p_subject not in ('aptitude', 'english', 'gk') then
    raise exception 'Sprint is for Aptitude, English and GK.';
  end if;
  perform pg_advisory_xact_lock(hashtext('sprint:' || uid::text));
  -- Close any run whose clock ran out; carry on with one still running.
  update public.sprint_runs set finished_at = ends_at
   where user_id = uid and finished_at is null and ends_at + interval '3 seconds' < now();
  select * into run from public.sprint_runs
   where user_id = uid and subject = p_subject and finished_at is null
   order by started_at desc limit 1;
  if not found then
    if (select count(*) from public.sprint_runs where user_id = uid and started_at > now() - interval '1 hour') >= 40 then
      raise exception 'That''s a lot of sprints. Take a short break and come back.';
    end if;
    insert into public.sprint_runs (user_id, subject, ends_at)
    values (uid, p_subject, now() + interval '180 seconds')
    returning * into run;
  end if;
  return public._sprint_state(run, uid);
end $$;

-- p_choice null is a skip.
create or replace function public.sprint_answer(p_run_id uuid, p_idx int, p_choice int) returns json
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := public._require_player();
  run public.sprint_runs;
  a public.sprint_answers;
  q public.questions;
  ok boolean;
  pts int := 0;
  mult int := 1;
begin
  select * into run from public.sprint_runs where id = p_run_id and user_id = uid for update;
  if not found then
    raise exception 'That sprint isn''t yours.';
  end if;
  if run.finished_at is null and now() > run.ends_at + interval '1.5 seconds' then
    update public.sprint_runs set finished_at = ends_at where id = run.id returning * into run;
  end if;
  if run.finished_at is not null then
    return json_build_object('result', null, 'state', public._sprint_state(run, uid));
  end if;

  select * into a from public.sprint_answers where run_id = run.id and idx = p_idx and answered_at is null;
  if not found then
    return json_build_object('result', null, 'state', public._sprint_state(run, uid));
  end if;
  select * into q from public.questions where id = a.question_id;
  ok := p_choice is not null and p_choice = q.correct_idx;

  if ok then
    run.combo := run.combo + 1;
    mult := case when run.combo >= 6 then 3 when run.combo >= 3 then 2 else 1 end;
    pts := 10 * mult;
  else
    run.combo := 0;
  end if;
  update public.sprint_answers
     set answered_at = now(), chosen_idx = p_choice, is_correct = ok, points = pts
   where run_id = run.id and idx = p_idx;
  update public.sprint_runs
     set score = score + pts,
         correct = correct + ok::int,
         answered = answered + (p_choice is not null)::int,
         combo = run.combo,
         best_combo = greatest(best_combo, run.combo)
   where id = run.id
  returning * into run;
  -- Keep the question stats as duels do.
  update public.questions
     set served = served + 1, correct_count = correct_count + ok::int,
         total_ms = total_ms + (extract(epoch from (now() - a.sent_at)) * 1000)::bigint
   where id = q.id and p_choice is not null;

  return json_build_object(
    'result', json_build_object('idx', p_idx, 'correct', ok, 'correct_idx', q.correct_idx, 'points', pts, 'mult', mult,
                                'skipped', p_choice is null),
    'state',  public._sprint_state(run, uid));
end $$;

-- End a run now (the clock ran out on the phone, or you quit).
create or replace function public.sprint_finish(p_run_id uuid) returns json
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := public._require_player();
  run public.sprint_runs;
begin
  update public.sprint_runs set finished_at = least(now(), ends_at)
   where id = p_run_id and user_id = uid and finished_at is null;
  select * into run from public.sprint_runs where id = p_run_id and user_id = uid;
  if not found then
    raise exception 'That sprint isn''t yours.';
  end if;
  return public._sprint_state(run, uid);
end $$;

-- This week's best scores in a subject (India time, Monday to Sunday).
create or replace function public.sprint_board(p_subject text) returns json
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := public._require_player();
  week_start timestamptz := date_trunc('week', now() at time zone 'Asia/Kolkata') at time zone 'Asia/Kolkata';
begin
  if p_subject is null or p_subject not in ('aptitude', 'english', 'gk') then
    raise exception 'Unknown subject.';
  end if;
  return (
    with best as (
      select r.user_id, max(r.score) as score, max(r.best_combo) as combo
        from public.sprint_runs r
       where r.subject = p_subject and r.started_at >= week_start and r.finished_at is not null
       group by r.user_id
    ), ranked as (
      select b.*, rank() over (order by b.score desc) as rnk from best b
    )
    select json_build_object(
      'players', (select count(*) from best),
      'me',      (select json_build_object('rank', rnk, 'score', score) from ranked where user_id = uid),
      'best_ever', (select max(score) from public.sprint_runs where user_id = uid and subject = p_subject and finished_at is not null),
      'top',     coalesce((select json_agg(json_build_object('name', public._short_name(p.display_name), 'score', t.score,
                                                            'rank', t.rnk, 'is_me', t.user_id = uid) order by t.rnk, p.display_name)
                             from (select * from ranked order by rnk limit 10) t
                             join public.profiles p on p.id = t.user_id), '[]'::json)
    ));
end $$;

-- Grants --------------------------------------------------------------------------------
revoke all on function public.daily_challenge(text), public.daily_challenge(), public.daily_today(), public.daily_result(uuid),
  public.daily_puzzle_submit(text, int), public.daily_puzzle(), public.sprint_start(text), public.sprint_answer(uuid, int, int),
  public.sprint_finish(uuid), public.sprint_board(text) from public, anon;
grant execute on function public.daily_challenge(text), public.daily_challenge(), public.daily_today(), public.daily_result(uuid),
  public.daily_puzzle_submit(text, int), public.daily_puzzle(), public.sprint_start(text), public.sprint_answer(uuid, int, int),
  public.sprint_finish(uuid), public.sprint_board(text) to authenticated;
revoke execute on function public._puzzle_game(date), public._short_name(text) from public, anon, authenticated;

notify pgrst, 'reload schema';
