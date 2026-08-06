ALTER TABLE cv_skills
    ADD COLUMN raw_name VARCHAR(150),
    ADD COLUMN skill_category VARCHAR(30),
    ADD COLUMN source_section VARCHAR(30),
    ADD COLUMN source_section_label VARCHAR(120),
    ADD COLUMN extraction_provider VARCHAR(80);
