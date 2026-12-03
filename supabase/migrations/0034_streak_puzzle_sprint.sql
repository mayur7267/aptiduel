-- =====================================================================
-- Apticks · 0034_streak_puzzle_sprint
-- The Daily Puzzle and Sprint keep your streak going too, as a finished
-- duel always has (_touch_streak in 0001_init.sql), so two minutes are
-- enough to save it. A Sprint counts once you've answered 5 questions in
-- it. Same functions as 0032 otherwise. Safe to run more than once.
-- =====================================================================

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
  perform public._touch_streak(uid);
  return public._puzzle_json(uid, v_today);
end $$;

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
  if run.answered >= 5 then
    perform public._touch_streak(uid);
  end if;
  return public._sprint_state(run, uid);
end $$;

notify pgrst, 'reload schema';
