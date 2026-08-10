alter table application_contacts
    add column channel varchar(20) not null default 'UNKNOWN',
    add column phone varchar(50);

-- Backward compatibility: infer the channel of existing contacts from whichever
-- exact detail they already have on file, so nothing that was reachable before
-- this change stops being reachable after it.
update application_contacts
set channel = case
    when linkedin_url is not null and btrim(linkedin_url) <> '' then 'LINKEDIN'
    when email is not null and btrim(email) <> '' then 'EMAIL'
    else 'UNKNOWN'
end;
