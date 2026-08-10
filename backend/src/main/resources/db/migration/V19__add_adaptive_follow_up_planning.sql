alter table applications
    add column process_speed varchar(20),
    add column application_closing_date date,
    add column employer_expected_response_date date,
    add column employer_response_delay_days integer,
    add column do_not_contact_before date,
    add column employer_says_no_follow_up boolean not null default false,
    add column rolling_recruitment boolean not null default false,
    add column urgent_recruitment boolean not null default false,
    add column explicit_contact_invitation boolean not null default false,
    add column explicit_instruction_notes text;

alter table application_actions
    add column recommended_from date,
    add column target_date date,
    add column recommended_until date,
    add column reasoning_code varchar(100),
    add column reasoning_details text,
    add column scheduling_policy_version varchar(50),
    add column blocked_reason varchar(255),
    add column reminder_mode varchar(30) not null default 'NORMAL',
    add column primary_reminder_sent_at timestamp with time zone,
    add column final_reminder_sent_at timestamp with time zone,
    add column manually_rescheduled boolean not null default false,
    add column original_target_date date,
    add column rescheduled_at timestamp with time zone;

update application_actions
set target_date = recommended_for
where target_date is null
  and recommended_for is not null;

update application_actions
set recommended_from = coalesce(recommended_from, target_date, recommended_for),
    recommended_until = coalesce(recommended_until, target_date, recommended_for)
where recommended_for is not null
   or target_date is not null;
