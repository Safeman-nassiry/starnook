-- StarNook Migration 0002: Row-Level Security, Triggers, Rate Limiting & Atomic RPCs

-- Enable RLS on every table
alter table public.profiles enable row level security;
alter table public.places enable row level security;
alter table public.place_photos enable row level security;
alter table public.visits enable row level security;
alter table public.saved_places enable row level security;
alter table public.collections enable row level security;
alter table public.collection_memberships enable row level security;
alter table public.place_comments enable row level security;
alter table public.comment_likes enable row level security;
alter table public.post_interactions enable row level security;
alter table public.followers enable row level security;
alter table public.notifications enable row level security;
alter table public.violation_reports enable row level security;
alter table public.rate_limit_buckets enable row level security;
alter table public.webhook_deliveries enable row level security;

-- Lock down internal operational tables from direct client access
revoke all on public.rate_limit_buckets from anon, authenticated;
revoke all on public.webhook_deliveries from anon, authenticated;

-- PROFILES
create policy "Public profiles readable when not private or self"
    on public.profiles for select
    using (not is_private or auth.uid() = id);

create policy "Users insert own profile"
    on public.profiles for insert
    with check (auth.uid() = id);

create policy "Users update own profile"
    on public.profiles for update
    using (auth.uid() = id)
    with check (auth.uid() = id);

create policy "Users delete own profile"
    on public.profiles for delete
    using (auth.uid() = id);

-- PLACES
create policy "Places are publicly readable"
    on public.places for select
    using (true);

create policy "Authenticated users create USER_ADDED places"
    on public.places for insert
    to authenticated
    with check (auth.uid() = created_by and source = 'USER_ADDED');

create policy "Users update own USER_ADDED places"
    on public.places for update
    to authenticated
    using (auth.uid() = created_by and source = 'USER_ADDED')
    with check (auth.uid() = created_by and source = 'USER_ADDED');

create policy "Users delete own USER_ADDED places"
    on public.places for delete
    to authenticated
    using (auth.uid() = created_by and source = 'USER_ADDED');

-- PLACE PHOTOS
create policy "Place photos are publicly readable"
    on public.place_photos for select
    using (true);

create policy "Users upload own place photos"
    on public.place_photos for insert
    to authenticated
    with check (auth.uid() = uploader_id);

create policy "Users delete own place photos"
    on public.place_photos for delete
    to authenticated
    using (auth.uid() = uploader_id);

-- VISITS (Strictly private to owner — protects private_note)
create policy "Users manage own visits"
    on public.visits for all
    to authenticated
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

-- SAVED PLACES
create policy "Users manage own saved places"
    on public.saved_places for all
    to authenticated
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

-- COLLECTIONS & MEMBERSHIPS
create policy "Users read own or public collections"
    on public.collections for select
    using (is_public or auth.uid() = user_id);

create policy "Users write own collections"
    on public.collections for insert
    to authenticated
    with check (auth.uid() = user_id);

create policy "Users update own collections"
    on public.collections for update
    to authenticated
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

create policy "Users delete own collections"
    on public.collections for delete
    to authenticated
    using (auth.uid() = user_id);

create policy "Users manage memberships in own collections"
    on public.collection_memberships for all
    to authenticated
    using (
        exists (
            select 1 from public.collections c
            where c.id = collection_id and c.user_id = auth.uid()
        )
    )
    with check (
        exists (
            select 1 from public.collections c
            where c.id = collection_id and c.user_id = auth.uid()
        )
    );

-- COMMENTS & COMMENT LIKES
create policy "Comments are publicly readable"
    on public.place_comments for select
    using (true);

create policy "Users insert own comments"
    on public.place_comments for insert
    to authenticated
    with check (auth.uid() = user_id);

create policy "Users delete own comments"
    on public.place_comments for delete
    to authenticated
    using (auth.uid() = user_id);

create policy "Comment likes readable"
    on public.comment_likes for select
    using (true);

create policy "Users manage own comment likes"
    on public.comment_likes for all
    to authenticated
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

-- POST INTERACTIONS
create policy "Post interactions readable"
    on public.post_interactions for select
    using (true);

create policy "Users manage own post interactions"
    on public.post_interactions for all
    to authenticated
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

-- FOLLOWERS
create policy "Followers readable"
    on public.followers for select
    using (true);

create policy "Users follow or unfollow as themselves"
    on public.followers for all
    to authenticated
    using (auth.uid() = follower_id)
    with check (auth.uid() = follower_id);

-- NOTIFICATIONS
create policy "Users read and update own notifications"
    on public.notifications for select
    to authenticated
    using (auth.uid() = recipient_id);

create policy "Users mark own notifications read"
    on public.notifications for update
    to authenticated
    using (auth.uid() = recipient_id)
    with check (auth.uid() = recipient_id);

-- VIOLATION REPORTS (users see only their own reports)
create policy "Users create and view own reports"
    on public.violation_reports for select
    to authenticated
    using (auth.uid() = reporter_id);

create policy "Users submit own reports"
    on public.violation_reports for insert
    to authenticated
    with check (auth.uid() = reporter_id);

-- =========================================================================
-- SERVER-SIDE RATE LIMITER + ATOMIC RPCs (prevents race conditions & spam)
-- =========================================================================

create or replace function public.check_rate_limit(
    p_bucket_key text,
    p_max_requests integer,
    p_window_seconds integer
)
returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare
    v_now timestamptz := now();
    v_count integer;
begin
    insert into public.rate_limit_buckets(bucket_key, window_started_at, request_count)
    values (p_bucket_key, v_now, 1)
    on conflict (bucket_key) do update
    set
        request_count = case
            when public.rate_limit_buckets.window_started_at + make_interval(secs => p_window_seconds) <= v_now
                then 1
            else public.rate_limit_buckets.request_count + 1
        end,
        window_started_at = case
            when public.rate_limit_buckets.window_started_at + make_interval(secs => p_window_seconds) <= v_now
                then v_now
            else public.rate_limit_buckets.window_started_at
        end
    returning request_count into v_count;

    return v_count <= p_max_requests;
end;
$$;

-- Atomic Rating Aggregation Trigger on post_interactions
create or replace function public.recompute_place_rating_trigger()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
    v_place_id text := coalesce(new.place_id, old.place_id);
    v_avg numeric(3, 2);
    v_cnt integer;
begin
    select
        round(avg(case when is_superstar then 5.0 else star_rating::numeric end), 2),
        count(*)
    into v_avg, v_cnt
    from public.post_interactions
    where place_id = v_place_id
      and (star_rating is not null or is_superstar = true);

    update public.places
    set
        community_rating = case when v_cnt > 0 then v_avg else community_rating end,
        community_review_count = v_cnt,
        updated_at = now()
    where id = v_place_id;

    return null;
end;
$$;

drop trigger if exists trg_recompute_place_rating on public.post_interactions;
create trigger trg_recompute_place_rating
    after insert or update or delete on public.post_interactions
    for each row
    execute function public.recompute_place_rating_trigger();

-- Atomic Comment Submission RPC (rate-limited + idempotent)
create or replace function public.submit_comment(
    p_id text,
    p_place_id text,
    p_parent_comment_id text,
    p_body text,
    p_idempotency_key text
)
returns public.place_comments
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_existing public.place_comments;
    v_inserted public.place_comments;
begin
    if v_uid is null then
        raise exception 'Authentication required';
    end if;

    if p_idempotency_key is not null then
        select * into v_existing
        from public.place_comments
        where idempotency_key = p_idempotency_key;
        if found then
            return v_existing;
        end if;
    end if;

    if not public.check_rate_limit('comment:' || v_uid::text, 5, 60) then
        raise exception 'Rate limit exceeded: please wait before posting another comment';
    end if;

    insert into public.place_comments (
        id, place_id, user_id, parent_comment_id, body, idempotency_key, created_at_ms
    )
    values (
        p_id, p_place_id, v_uid, p_parent_comment_id, trim(p_body), p_idempotency_key,
        (extract(epoch from now()) * 1000)::bigint
    )
    returning * into v_inserted;

    return v_inserted;
end;
$$;

-- Atomic Comment Like Toggle RPC
create or replace function public.toggle_comment_like(p_comment_id text)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_deleted integer;
    v_new_count integer;
begin
    if v_uid is null then
        raise exception 'Authentication required';
    end if;

    delete from public.comment_likes
    where comment_id = p_comment_id and user_id = v_uid;
    get diagnostics v_deleted = row_count;

    if v_deleted = 0 then
        insert into public.comment_likes(comment_id, user_id)
        values (p_comment_id, v_uid)
        on conflict do nothing;
    end if;

    update public.place_comments
    set like_count = (
        select count(*) from public.comment_likes where comment_id = p_comment_id
    )
    where id = p_comment_id
    returning like_count into v_new_count;

    return coalesce(v_new_count, 0);
end;
$$;

-- Atomic Post Interaction Upsert RPC
create or replace function public.upsert_post_interaction(
    p_place_id text,
    p_is_favorited boolean,
    p_reaction_emoji text,
    p_star_rating integer,
    p_is_superstar boolean,
    p_is_reposted boolean
)
returns public.post_interactions
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_row public.post_interactions;
begin
    if v_uid is null then
        raise exception 'Authentication required';
    end if;

    if not public.check_rate_limit('interact:' || v_uid::text, 30, 10) then
        raise exception 'Rate limit exceeded';
    end if;

    insert into public.post_interactions (
        user_id, place_id, is_favorited, reaction_emoji, star_rating, is_superstar, is_reposted, updated_at_ms
    )
    values (
        v_uid, p_place_id, coalesce(p_is_favorited, false), p_reaction_emoji,
        case when coalesce(p_is_superstar, false) then 5 else p_star_rating end,
        coalesce(p_is_superstar, false), coalesce(p_is_reposted, false),
        (extract(epoch from now()) * 1000)::bigint
    )
    on conflict (user_id, place_id) do update
    set
        is_favorited = excluded.is_favorited,
        reaction_emoji = excluded.reaction_emoji,
        star_rating = excluded.star_rating,
        is_superstar = excluded.is_superstar,
        is_reposted = excluded.is_reposted,
        updated_at_ms = excluded.updated_at_ms
    returning * into v_row;

    return v_row;
end;
$$;

-- Rate-limited Violation Report Submission
create or replace function public.submit_violation_report(
    p_id text,
    p_target_name text,
    p_reason text,
    p_details text
)
returns public.violation_reports
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_report public.violation_reports;
begin
    if v_uid is null then
        raise exception 'Authentication required';
    end if;

    if not public.check_rate_limit('report:' || v_uid::text, 3, 600) then
        raise exception 'Too many reports submitted; please wait before submitting another';
    end if;

    insert into public.violation_reports (
        id, reporter_id, target_name, reason, details, created_at_ms
    )
    values (
        p_id, v_uid, trim(p_target_name), trim(p_reason), coalesce(trim(p_details), ''),
        (extract(epoch from now()) * 1000)::bigint
    )
    on conflict (id) do nothing
    returning * into v_report;

    return v_report;
end;
$$;

-- Paginated, N+1-free Place Search RPC
create or replace function public.search_places_paged(
    p_query text default '',
    p_category text default null,
    p_city text default null,
    p_price_tier text default null,
    p_limit integer default 24,
    p_offset integer default 0
)
returns setof public.places
language sql
stable
as $$
    select p.*
    from public.places p
    where
        (coalesce(trim(p_query), '') = '' or
            p.name ilike '%' || trim(p_query) || '%' or
            p.city ilike '%' || trim(p_query) || '%' or
            p.neighborhood ilike '%' || trim(p_query) || '%')
        and (p_category is null or p_category = any(p.categories) or p.primary_category = p_category)
        and (p_city is null or lower(p.city) = lower(p_city))
        and (p_price_tier is null or p.price_tier = p_price_tier)
    order by p.community_rating desc nulls last, p.created_at_ms desc, p.name asc
    limit greatest(1, least(p_limit, 50))
    offset greatest(0, p_offset);
$$;

-- Self-service full account data erasure (Google Play Account Deletion policy)
create or replace function public.delete_my_account_data()
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
begin
    if v_uid is null then
        raise exception 'Authentication required';
    end if;
    delete from public.profiles where id = v_uid;
end;
$$;
