ALTER TABLE applications
    ADD COLUMN application_channel VARCHAR(50);

ALTER TABLE applications
    ADD COLUMN has_direct_contact BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE applications
    ADD COLUMN recruiter_email_known BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE applications
    ADD COLUMN recruiter_linkedin_known BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE applications
SET application_channel = CASE
    WHEN channel IS NULL OR btrim(channel) = '' THEN NULL
    WHEN upper(replace(replace(btrim(channel), '-', '_'), ' ', '_')) IN ('EMAIL_DIRECT', 'DIRECT_EMAIL') THEN 'DIRECT_EMAIL'
    WHEN upper(replace(replace(btrim(channel), '-', '_'), ' ', '_')) IN ('SITE_ENTREPRISE', 'SITE_CARRIERE', 'COMPANY_WEBSITE', 'COMPANY_SITE') THEN 'COMPANY_WEBSITE'
    WHEN upper(replace(replace(btrim(channel), '-', '_'), ' ', '_')) IN ('LINKEDIN', 'LINKEDIN_EASY_APPLY', 'EASY_APPLY') THEN 'LINKEDIN_EASY_APPLY'
    WHEN upper(replace(replace(btrim(channel), '-', '_'), ' ', '_')) IN ('WELCOME_TO_THE_JUNGLE', 'WTTJ') THEN 'WELCOME_TO_THE_JUNGLE'
    WHEN upper(replace(replace(btrim(channel), '-', '_'), ' ', '_')) IN ('JOB_BOARD', 'JOBBOARD', 'INDEED', 'MONSTER', 'APEC') THEN 'JOB_BOARD'
    WHEN upper(replace(replace(btrim(channel), '-', '_'), ' ', '_')) IN ('COOPTATION', 'REFERRAL', 'REFERAL') THEN 'REFERRAL'
    WHEN upper(replace(replace(btrim(channel), '-', '_'), ' ', '_')) IN ('RECRUITER_OUTREACH', 'OUTREACH_RECRUTEUR', 'RECRUTEUR') THEN 'RECRUITER_OUTREACH'
    WHEN upper(replace(replace(btrim(channel), '-', '_'), ' ', '_')) IN ('AUTRE', 'OTHER') THEN 'OTHER'
    ELSE 'UNKNOWN'
END;
