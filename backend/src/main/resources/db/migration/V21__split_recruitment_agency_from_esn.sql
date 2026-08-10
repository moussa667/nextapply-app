-- Sprint 7.7: ApplicationCompanyType.BANK is renamed to BANK_INSURANCE, and a new
-- RECRUITMENT_AGENCY value is introduced (previously offered in the UI as the single
-- combined "ESN / cabinet" option, stored as 'ESN').
--
-- BANK -> BANK_INSURANCE is an unambiguous 1:1 rename, safe to backfill.
update applications
set company_type = 'BANK_INSURANCE'
where company_type = 'BANK';

-- ESN / recruitment agency cannot be safely split retroactively: the previous UI stored
-- both under 'ESN' with no way to distinguish which was actually meant, and any earlier
-- free-text "cabinet" values were already folded into 'OTHER' by V11. Existing 'ESN' rows
-- are left untouched; RECRUITMENT_AGENCY only applies to applications created going forward.
