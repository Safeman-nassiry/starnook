-- StarNook Migration 0003: Supabase Storage Bucket & Least-Privilege Policies

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
    'starnook-photos',
    'starnook-photos',
    true,
    3145728, -- 3 MB max per compressed photo
    array['image/webp', 'image/jpeg', 'image/png']
)
on conflict (id) do update
set
    public = excluded.public,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

create policy "Public read access for starnook photos"
    on storage.objects for select
    using (bucket_id = 'starnook-photos');

create policy "Authenticated users upload only to their own user folder"
    on storage.objects for insert
    to authenticated
    with check (
        bucket_id = 'starnook-photos'
        and auth.uid()::text = (storage.foldername(name))[1]
    );

create policy "Users delete only their own uploaded photos"
    on storage.objects for delete
    to authenticated
    using (
        bucket_id = 'starnook-photos'
        and auth.uid()::text = (storage.foldername(name))[1]
    );
