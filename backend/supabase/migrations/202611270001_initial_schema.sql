-- StarNook Migration 0001: Initial Relational Schema, Constraints & Indexes
-- Engine: Supabase PostgreSQL 15+

create extension if not exists pgcrypto;
create extension if not exists pg_trgm;

-- 1. User Profiles (linked 1:1 with Supabase Auth users)
create table if not exists public.profiles (
    id uuid primary key references auth.users(id) on delete cascade,
    handle text not null unique check (handle ~ '^@[a-z0-9._]{3,30}$'),
    display_name text not null check (char_length(trim(display_name)) between 2 and 60),
    bio text not null default '' check (char_length(bio) <= 240),
    home_city text not null default 'Rabat' check (char_length(home_city) <= 48),
    avatar_path text,
    preferred_categories text[] not null default '{}',
    is_private boolean not null default false,
    show_taste_score boolean not null default true,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- 2. Places Catalog (curated OSM + community user-added spots)
create table if not exists public.places (
    id text primary key,
    name text not null check (char_length(trim(name)) between 1 and 120),
    primary_category text not null,
    categories text[] not null default '{}',
    cuisines text[] not null default '{}',
    tags text[] not null default '{}',
    country_code text not null default 'MA' check (char_length(country_code) = 2),
    city text not null check (char_length(city) <= 48),
    neighborhood text not null default '',
    address text,
    latitude double precision not null check (latitude between -90.0 and 90.0),
    longitude double precision not null check (longitude between -180.0 and 180.0),
    price_tier text not null default 'MODERATE',
    description text not null default '' check (char_length(description) <= 600),
    opening_hours text,
    website text,
    phone text,
    signature_items text[] not null default '{}',
    accent_color_hex bigint not null default 4279009591,
    source text not null check (source in ('CURATED_OSM', 'OPENSTREETMAP', 'USER_ADDED')),
    source_external_id text,
    photo_paths text[] not null default '{}',
    community_rating numeric(3, 2) check (community_rating is null or community_rating between 1.00 and 5.00),
    community_review_count integer not null default 0 check (community_review_count >= 0),
    rating_source text,
    created_by uuid references public.profiles(id) on delete set null,
    created_at_ms bigint not null default (extract(epoch from now()) * 1000)::bigint,
    updated_at timestamptz not null default now()
);

create index if not exists idx_places_city_category on public.places (city, primary_category);
create index if not exists idx_places_source on public.places (source);
create index if not exists idx_places_rating on public.places (community_rating desc nulls last);
create index if not exists idx_places_created_ms on public.places (created_at_ms desc);
create index if not exists idx_places_name_trgm on public.places using gin (name gin_trgm_ops);
create index if not exists idx_places_geo on public.places (latitude, longitude);

-- 3. Uploaded Place Photos Metadata
create table if not exists public.place_photos (
    id uuid primary key default gen_random_uuid(),
    place_id text not null references public.places(id) on delete cascade,
    uploader_id uuid not null references public.profiles(id) on delete cascade,
    storage_path text not null,
    width integer check (width is null or width > 0),
    height integer check (height is null or height > 0),
    size_bytes bigint check (size_bytes is null or (size_bytes > 0 and size_bytes <= 3145728)),
    created_at timestamptz not null default now()
);

create index if not exists idx_place_photos_place on public.place_photos (place_id, created_at desc);

-- 4. Personal Ranked Visits (private_note stays strictly private to user_id via RLS)
create table if not exists public.visits (
    id text primary key,
    user_id uuid not null references public.profiles(id) on delete cascade,
    place_id text not null references public.places(id) on delete cascade,
    visited_at_ms bigint not null,
    tier text check (tier is null or tier in ('LOVED', 'GOOD', 'NOT_FOR_ME')),
    rank_position_in_tier integer check (rank_position_in_tier is null or rank_position_in_tier >= 0),
    personal_score numeric(3, 1) check (personal_score is null or personal_score between 0.0 and 10.0),
    favorite_dishes text[] not null default '{}',
    tags text[] not null default '{}',
    private_note text not null default '' check (char_length(private_note) <= 1000),
    photo_paths text[] not null default '{}',
    companions text not null default '' check (char_length(companions) <= 120),
    updated_at_ms bigint not null
);

create index if not exists idx_visits_user_visited on public.visits (user_id, visited_at_ms desc);
create index if not exists idx_visits_user_tier_rank on public.visits (user_id, tier, rank_position_in_tier);

-- 5. Saved Places (Want to Try)
create table if not exists public.saved_places (
    user_id uuid not null references public.profiles(id) on delete cascade,
    place_id text not null references public.places(id) on delete cascade,
    saved_at_ms bigint not null,
    primary key (user_id, place_id)
);

-- 6. User Collections / Boards
create table if not exists public.collections (
    id text primary key,
    user_id uuid not null references public.profiles(id) on delete cascade,
    title text not null check (char_length(trim(title)) between 1 and 80),
    description text not null default '' check (char_length(description) <= 240),
    accent_color_hex bigint not null,
    is_public boolean not null default false,
    created_at_ms bigint not null,
    updated_at_ms bigint not null
);

create index if not exists idx_collections_user on public.collections (user_id, updated_at_ms desc);

create table if not exists public.collection_memberships (
    collection_id text not null references public.collections(id) on delete cascade,
    place_id text not null references public.places(id) on delete cascade,
    added_at_ms bigint not null,
    primary key (collection_id, place_id)
);

-- 7. Place Comments & Threaded Replies (idempotency_key prevents double-submit races)
create table if not exists public.place_comments (
    id text primary key,
    place_id text not null references public.places(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    parent_comment_id text references public.place_comments(id) on delete cascade,
    body text not null check (char_length(trim(body)) between 1 and 500),
    like_count integer not null default 0 check (like_count >= 0),
    idempotency_key text unique,
    created_at_ms bigint not null
);

create index if not exists idx_comments_place_created on public.place_comments (place_id, created_at_ms desc);
create index if not exists idx_comments_parent on public.place_comments (parent_comment_id);

-- 8. Comment Likes (composite PK prevents duplicate likes)
create table if not exists public.comment_likes (
    comment_id text not null references public.place_comments(id) on delete cascade,
    user_id uuid not null references public.profiles(id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (comment_id, user_id)
);

-- 9. Post Interactions (1 row per user per place: favorite, emoji reaction, 1-5★, Superstar, repost)
create table if not exists public.post_interactions (
    user_id uuid not null references public.profiles(id) on delete cascade,
    place_id text not null references public.places(id) on delete cascade,
    is_favorited boolean not null default false,
    reaction_emoji text check (reaction_emoji is null or char_length(reaction_emoji) <= 8),
    star_rating integer check (star_rating is null or star_rating between 1 and 5),
    is_superstar boolean not null default false,
    is_reposted boolean not null default false,
    updated_at_ms bigint not null,
    primary key (user_id, place_id)
);

create index if not exists idx_post_interactions_place on public.post_interactions (place_id);

-- 10. Social Graph (Followers)
create table if not exists public.followers (
    follower_id uuid not null references public.profiles(id) on delete cascade,
    following_id uuid not null references public.profiles(id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (follower_id, following_id),
    check (follower_id <> following_id)
);

create index if not exists idx_followers_following on public.followers (following_id);

-- 11. Notifications
create table if not exists public.notifications (
    id uuid primary key default gen_random_uuid(),
    recipient_id uuid not null references public.profiles(id) on delete cascade,
    actor_id uuid references public.profiles(id) on delete set null,
    kind text not null check (kind in ('COMMENT_REPLY', 'COMMENT_LIKE', 'SUPERSTAR', 'NEW_FOLLOWER', 'SYSTEM')),
    place_id text references public.places(id) on delete cascade,
    payload jsonb not null default '{}'::jsonb,
    read_at timestamptz,
    created_at timestamptz not null default now()
);

create index if not exists idx_notifications_recipient on public.notifications (recipient_id, created_at desc);

-- 12. Moderation & Violation Reports
create table if not exists public.violation_reports (
    id text primary key,
    reporter_id uuid not null references public.profiles(id) on delete cascade,
    target_name text not null check (char_length(trim(target_name)) between 1 and 120),
    place_id text references public.places(id) on delete set null,
    reason text not null check (char_length(trim(reason)) between 1 and 100),
    details text not null default '' check (char_length(details) <= 600),
    status text not null default 'open' check (status in ('open', 'reviewing', 'resolved', 'dismissed')),
    created_at_ms bigint not null
);

-- 13. Server-Side Rate Limiting & Webhook Idempotency (internal only)
create table if not exists public.rate_limit_buckets (
    bucket_key text primary key,
    window_started_at timestamptz not null,
    request_count integer not null default 1
);

create table if not exists public.webhook_deliveries (
    delivery_id text primary key,
    event_type text not null,
    payload_sha256 text not null,
    processed_at timestamptz not null default now()
);
