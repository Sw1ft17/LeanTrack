-- LeanTrack 0.0.2 Draft — Crew Up Supabase Realtime Setup
--
-- Crew Up uses Supabase Realtime Broadcast & Presence with optional Anonymous Auth.
-- No persistent ride-sharing tables are required for the live room feature.
--
-- Setup steps in your Supabase Dashboard:
-- 1. Authentication -> Providers -> Anonymous Sign-Ins -> Enable.
-- 2. Project Settings -> API -> Copy:
--      * Project URL  -> GitHub Actions secret: SUPABASE_URL
--      * anon/public  -> GitHub Actions secret: SUPABASE_KEY (NEVER use service_role)
-- 3. (Optional, if you enable Realtime Authorization / private channels):
--    Run the RLS policies below in the SQL Editor.

-- Allow authenticated (including anonymous) users to read and send Crew Up
-- broadcast & presence messages on topics starting with 'crew:'.
create policy "Crew Up riders can receive broadcast and presence"
on "realtime"."messages"
for select
to authenticated
using (
  realtime.messages.extension in ('broadcast', 'presence')
  and realtime.topic() like 'crew:%'
);

create policy "Crew Up riders can send broadcast and presence"
on "realtime"."messages"
for insert
to authenticated
with check (
  realtime.messages.extension in ('broadcast', 'presence')
  and realtime.topic() like 'crew:%'
);
