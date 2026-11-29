-- StarNook Migration 0004: Secure Insert-on-Touch RPC for Global R2 Catalog Places
-- Allows authenticated users to lazily hydrate a verified global catalog place
-- (`ov:*`, `osm:*`, `michelin:*`) into `public.places` the first time someone saves,
-- visits, rates, or comments on it — keeping Supabase Free Tier lean while enabling
-- full social interaction across all 5,055,580+ venues on the PMTiles map.

create or replace function public.hydrate_catalog_place(
    p_id text,
    p_name text,
    p_primary_category text,
    p_categories text[],
    p_cuisines text[],
    p_tags text[],
    p_country_code text,
    p_city text,
    p_neighborhood text,
    p_address text,
    p_latitude double precision,
    p_longitude double precision,
    p_price_tier text,
    p_description text,
    p_opening_hours text,
    p_website text,
    p_phone text,
    p_accent_color_hex bigint,
    p_source text,
    p_source_external_id text,
    p_photo_paths text[],
    p_community_rating numeric,
    p_community_review_count integer,
    p_rating_source text
)
returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare
    v_uid uuid := auth.uid();
    v_clean_name text := left(trim(coalesce(p_name, '')), 120);
    v_clean_city text := left(trim(coalesce(p_city, '')), 48);
    v_clean_cc text := upper(left(trim(coalesce(p_country_code, 'MA')), 2));
    v_clean_source text := case when p_source in ('CURATED_OSM', 'OPENSTREETMAP') then p_source else 'OPENSTREETMAP' end;
    v_clean_tier text := case when p_price_tier in ('BUDGET', 'MODERATE', 'UPSCALE', 'FINE_DINING') then p_price_tier else 'MODERATE' end;
begin
    if v_uid is null then
        raise exception 'Authentication required' using errcode = '42501';
    end if;

    -- Only permit deterministic global catalog IDs so arbitrary spoofed rows are rejected
    if p_id is null or p_id !~ '^(ov|osm|michelin):[A-Za-z0-9_.:-]{2,96}$' then
        raise exception 'Invalid catalog place id' using errcode = '22023';
    end if;

    if char_length(v_clean_name) < 1 or p_latitude not between -90.0 and 90.0 or p_longitude not between -180.0 and 180.0 then
        raise exception 'Invalid place metadata' using errcode = '22023';
    end if;

    -- Fast exit if already hydrated (zero write amplification & no rate-limit burn)
    if exists (select 1 from public.places where id = p_id) then
        return true;
    end if;

    -- Rate limit new catalog hydrations per user (60 places per minute)
    if not public.check_rate_limit(v_uid::text || ':hydrate_catalog_place', 60, 60) then
        raise exception 'Rate limit exceeded for catalog hydration' using errcode = 'P0001';
    end if;

    insert into public.places (
        id,
        name,
        primary_category,
        categories,
        cuisines,
        tags,
        country_code,
        city,
        neighborhood,
        address,
        latitude,
        longitude,
        price_tier,
        description,
        opening_hours,
        website,
        phone,
        signature_items,
        accent_color_hex,
        source,
        source_external_id,
        photo_paths,
        community_rating,
        community_review_count,
        rating_source,
        created_by
    ) values (
        p_id,
        v_clean_name,
        coalesce(nullif(trim(p_primary_category), ''), 'RESTAURANT'),
        coalesce(p_categories, array[coalesce(nullif(trim(p_primary_category), ''), 'RESTAURANT')]),
        coalesce(p_cuisines, '{}'),
        coalesce(p_tags, '{}'),
        case when char_length(v_clean_cc) = 2 then v_clean_cc else 'MA' end,
        coalesce(nullif(v_clean_city, ''), v_clean_cc),
        left(coalesce(p_neighborhood, ''), 64),
        p_address,
        p_latitude,
        p_longitude,
        v_clean_tier,
        left(coalesce(p_description, ''), 600),
        p_opening_hours,
        p_website,
        p_phone,
        '{}',
        coalesce(p_accent_color_hex, 4279009591),
        v_clean_source,
        coalesce(p_source_external_id, p_id),
        coalesce(p_photo_paths, '{}'),
        case when p_community_rating between 1.00 and 5.00 then p_community_rating else null end,
        greatest(coalesce(p_community_review_count, 0), 0),
        p_rating_source,
        null
    )
    on conflict (id) do nothing;

    return true;
end;
$$;

revoke all on function public.hydrate_catalog_place(
    text, text, text, text[], text[], text[], text, text, text, text,
    double precision, double precision, text, text, text, text, text,
    bigint, text, text, text[], numeric, integer, text
) from public;

grant execute on function public.hydrate_catalog_place(
    text, text, text, text[], text[], text[], text, text, text, text,
    double precision, double precision, text, text, text, text, text,
    bigint, text, text, text[], numeric, integer, text
) to authenticated;
