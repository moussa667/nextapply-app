ALTER TABLE applications
    ADD COLUMN application_time TIME WITHOUT TIME ZONE;

UPDATE applications
SET application_time = CASE
    WHEN effective_application_date > application_date THEN TIME '17:00:00'
    ELSE TIME '12:00:00'
END
WHERE application_time IS NULL;

ALTER TABLE applications
    ALTER COLUMN application_time SET NOT NULL;

UPDATE applications
SET company_type = CASE
    WHEN company_type IS NULL OR btrim(company_type) = '' THEN NULL
    WHEN upper(replace(replace(btrim(company_type), '-', '_'), ' ', '_')) = 'STARTUP' THEN 'STARTUP'
    WHEN upper(replace(replace(btrim(company_type), '-', '_'), ' ', '_')) = 'PME' THEN 'PME'
    WHEN upper(replace(replace(btrim(company_type), '-', '_'), ' ', '_')) = 'ESN' THEN 'ESN'
    WHEN upper(replace(replace(btrim(company_type), '-', '_'), ' ', '_')) = 'BANK' THEN 'BANK'
    WHEN upper(replace(replace(btrim(company_type), '-', '_'), ' ', '_')) IN ('LARGE_COMPANY', 'SCALE_UP', 'SCALEUP', 'GRAND_GROUPE', 'GRANDGROUPE') THEN 'LARGE_COMPANY'
    WHEN upper(replace(replace(btrim(company_type), '-', '_'), ' ', '_')) IN ('OTHER', 'AUTRE', 'CABINET', 'REMOTE_FIRST') THEN 'OTHER'
    ELSE 'OTHER'
END;
