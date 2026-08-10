alter table applications
    add column response_received_at timestamp with time zone,
    add column next_expected_contact_date date;

alter table application_contacts
    add column connection_status varchar(30) not null default 'UNKNOWN',
    add column connection_requested_at timestamp with time zone,
    add column connected_at timestamp with time zone;
