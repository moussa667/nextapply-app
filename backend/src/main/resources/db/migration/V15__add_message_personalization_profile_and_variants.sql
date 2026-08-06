ALTER TABLE users
    ADD COLUMN main_skills TEXT,
    ADD COLUMN professional_summary TEXT;

ALTER TABLE applications
    ADD COLUMN job_description TEXT,
    ADD COLUMN required_skills TEXT,
    ADD COLUMN relevant_skills TEXT,
    ADD COLUMN fit_statement TEXT;

ALTER TABLE application_actions
    ADD COLUMN message_variant_snapshot VARCHAR(50),
    ADD COLUMN message_personalization_skills_snapshot TEXT,
    ADD COLUMN used_fit_statement_snapshot TEXT;

UPDATE message_templates
SET name = 'Relance concise - candidature directe',
    subject_template = 'Suivi de ma candidature - {{jobTitle}}',
    body_template = $$
{{salutationLine}}

Je me permets de revenir vers vous concernant ma candidature au poste de {{jobTitle}}, {{applicationDateReference}} chez {{companyName}}.

Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

Bien cordialement,
{{candidateFullName}}
$$
WHERE is_system_template = TRUE
  AND template_key = 'FOLLOW_UP_1_EMAIL_DIRECT';

UPDATE message_templates
SET name = 'Relance concise - contact identifié',
    subject_template = 'Suivi de ma candidature - {{jobTitle}}',
    body_template = $$
{{salutationLine}}

Je me permets de revenir vers vous concernant ma candidature au poste de {{jobTitle}}, {{applicationDateReference}} chez {{companyName}}.

Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

Bien cordialement,
{{candidateFullName}}
$$
WHERE is_system_template = TRUE
  AND template_key = 'FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT';

UPDATE message_templates
SET name = 'Relance concise - candidature via portail',
    subject_template = 'Suivi de ma candidature - {{jobTitle}}',
    body_template = $$
{{salutationLine}}

Je me permets de revenir vers vous concernant ma candidature au poste de {{jobTitle}}, transmise via {{applicationChannel}} chez {{companyName}}.

Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

Bien cordialement,
{{candidateFullName}}
$$
WHERE is_system_template = TRUE
  AND template_key = 'FOLLOW_UP_1_AFTER_PORTAL_APPLICATION';

UPDATE message_templates
SET name = 'Dernier suivi concis',
    subject_template = 'Dernier suivi - {{jobTitle}}',
    body_template = $$
{{salutationLine}}

Je me permets de revenir une dernière fois concernant ma candidature au poste de {{jobTitle}} chez {{companyName}}.

Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

Bien cordialement,
{{candidateFullName}}
$$
WHERE is_system_template = TRUE
  AND template_key = 'FOLLOW_UP_2_EMAIL';

UPDATE message_templates
SET name = 'Premier message direct après candidature',
    subject_template = 'Suite à ma candidature - {{jobTitle}}',
    body_template = $$
{{salutationLine}}

Je vous contacte directement à la suite de ma candidature au poste de {{jobTitle}} chez {{companyName}}.

{{profileValueSentence}}

Je reste disponible si un échange peut être utile pour la suite du recrutement.

Bien cordialement,
{{candidateFullName}}
$$
WHERE is_system_template = TRUE
  AND template_key = 'FIRST_DIRECT_MESSAGE_AFTER_APPLICATION';

UPDATE message_templates
SET name = 'Nudge LinkedIn - court',
    body_template = $$
Bonjour, je me permets de vous écrire suite à ma candidature au poste de {{jobTitle}} chez {{companyName}}. Si le sujet est toujours d’actualité, je serais ravi d’échanger brièvement. Merci, {{candidateFirstName}}
$$
WHERE is_system_template = TRUE
  AND template_key = 'NUDGE_LINKEDIN';

UPDATE message_templates
SET name = 'Nudge LinkedIn - contact connu',
    body_template = $$
Bonjour {{contactFirstName}}, je me permets de vous écrire suite à ma candidature au poste de {{jobTitle}} chez {{companyName}}. Si le sujet est toujours d’actualité, je serais ravi d’échanger brièvement. Merci, {{candidateFirstName}}
$$
WHERE is_system_template = TRUE
  AND template_key = 'NUDGE_LINKEDIN_WITH_KNOWN_CONTACT';

INSERT INTO message_templates (
    name,
    action_type,
    channel,
    subject_template,
    body_template,
    template_key,
    display_order,
    is_system_template,
    is_active
)
SELECT
    'Relance personnalisée - candidature directe',
    'FOLLOW_UP_1',
    'EMAIL',
    'Suivi de ma candidature - {{jobTitle}}',
    $$
{{salutationLine}}

Je me permets de revenir vers vous concernant ma candidature au poste de {{jobTitle}}, {{applicationDateReference}} chez {{companyName}}.

{{profileValueSentence}}

Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

Bien cordialement,
{{candidateFullName}}
$$,
    'FOLLOW_UP_1_EMAIL_DIRECT_PERSONALIZED',
    11,
    TRUE,
    TRUE
WHERE NOT EXISTS (
    SELECT 1
    FROM message_templates
    WHERE is_system_template = TRUE
      AND template_key = 'FOLLOW_UP_1_EMAIL_DIRECT_PERSONALIZED'
);

INSERT INTO message_templates (
    name,
    action_type,
    channel,
    subject_template,
    body_template,
    template_key,
    display_order,
    is_system_template,
    is_active
)
SELECT
    'Relance personnalisée - contact identifié',
    'FOLLOW_UP_1',
    'EMAIL',
    'Suivi de ma candidature - {{jobTitle}}',
    $$
{{salutationLine}}

Je me permets de revenir vers vous concernant ma candidature au poste de {{jobTitle}}, {{applicationDateReference}} chez {{companyName}}.

{{profileValueSentence}}

Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

Bien cordialement,
{{candidateFullName}}
$$,
    'FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT_PERSONALIZED',
    21,
    TRUE,
    TRUE
WHERE NOT EXISTS (
    SELECT 1
    FROM message_templates
    WHERE is_system_template = TRUE
      AND template_key = 'FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT_PERSONALIZED'
);

INSERT INTO message_templates (
    name,
    action_type,
    channel,
    subject_template,
    body_template,
    template_key,
    display_order,
    is_system_template,
    is_active
)
SELECT
    'Relance personnalisée - candidature via portail',
    'FOLLOW_UP_1',
    'EMAIL',
    'Suivi de ma candidature - {{jobTitle}}',
    $$
{{salutationLine}}

Je me permets de revenir vers vous concernant ma candidature au poste de {{jobTitle}}, transmise via {{applicationChannel}} chez {{companyName}}.

{{profileValueSentence}}

Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

Bien cordialement,
{{candidateFullName}}
$$,
    'FOLLOW_UP_1_AFTER_PORTAL_APPLICATION_PERSONALIZED',
    31,
    TRUE,
    TRUE
WHERE NOT EXISTS (
    SELECT 1
    FROM message_templates
    WHERE is_system_template = TRUE
      AND template_key = 'FOLLOW_UP_1_AFTER_PORTAL_APPLICATION_PERSONALIZED'
);

INSERT INTO message_templates (
    name,
    action_type,
    channel,
    subject_template,
    body_template,
    template_key,
    display_order,
    is_system_template,
    is_active
)
SELECT
    'Dernier suivi personnalisé',
    'FOLLOW_UP_2',
    'EMAIL',
    'Dernier suivi - {{jobTitle}}',
    $$
{{salutationLine}}

Je me permets de revenir une dernière fois concernant ma candidature au poste de {{jobTitle}} chez {{companyName}}.

{{profileValueSentence}}

Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

Bien cordialement,
{{candidateFullName}}
$$,
    'FOLLOW_UP_2_EMAIL_PERSONALIZED',
    11,
    TRUE,
    TRUE
WHERE NOT EXISTS (
    SELECT 1
    FROM message_templates
    WHERE is_system_template = TRUE
      AND template_key = 'FOLLOW_UP_2_EMAIL_PERSONALIZED'
);
