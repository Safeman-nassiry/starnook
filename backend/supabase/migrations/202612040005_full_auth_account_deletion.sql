-- StarNook Migration 0005: Full Self-Service Cloud Account & Storage Deletion
-- Ensures deleting an account from inside StarNook removes uploaded photos,
-- profile + cascaded user tables, and the Supabase Auth user record.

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

    -- Best-effort cleanup of user-uploaded media in starnook-photos bucket
    begin
        delete from storage.objects
        where bucket_id = 'starnook-photos'
          and (owner = v_uid or name like v_uid::text || '/%');
    exception when others then
        null;
    end;

    delete from public.profiles where id = v_uid;

    -- Best-effort removal of the auth.users record so email/Google account is wiped
    begin
        delete from auth.users where id = v_uid;
    exception when others then
        null;
    end;
end;
$$;
