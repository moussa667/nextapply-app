ALTER TABLE message_templates
    ADD COLUMN template_key VARCHAR(100);

ALTER TABLE application_actions
    ADD COLUMN used_message_template_name_snapshot VARCHAR(150);

UPDATE application_actions action
SET used_message_template_name_snapshot = template.name
FROM message_templates template
WHERE action.used_message_template_id = template.id
  AND action.used_message_template_name_snapshot IS NULL;

UPDATE message_templates
SET template_key = 'FOLLOW_UP_1_EMAIL_DIRECT',
    name = 'Relance email formelle - candidature directe',
    subject_template = 'Suivi de ma candidature - {{jobTitle}}',
    body_template = $$
{{salutationLine}}

Je me permets de revenir vers vous concernant ma candidature au poste de {{jobTitle}}, {{applicationDateReference}} chez {{companyName}}.

Je souhaitais savoir si le processus de recrutement etait toujours en cours.{{profileValueSentence}}

Je reste disponible pour echanger ou transmettre toute information complementaire.

Bien cordialement,
{{candidateFullName}}
$$,
    display_order = 10
WHERE is_system_template = TRUE
  AND action_type = 'FOLLOW_UP_1'
  AND channel = 'EMAIL'
  AND name = 'Relance email 1 - directe';

UPDATE message_templates
SET template_key = 'FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT',
    name = 'Relance email formelle - contact identifie',
    subject_template = 'Suivi de ma candidature - {{jobTitle}}',
    body_template = $$
{{salutationLine}}

Je me permets de vous recontacter au sujet de ma candidature au poste de {{jobTitle}}, {{applicationDateReference}} chez {{companyName}}.

Je voulais savoir si le recrutement etait toujours en cours et si un echange restait envisageable.{{profileValueSentence}}

Je reste bien entendu disponible si vous souhaitez plus d'informations.

Bien cordialement,
{{candidateFullName}}
$$,
    display_order = 20
WHERE is_system_template = TRUE
  AND action_type = 'FOLLOW_UP_1'
  AND channel = 'EMAIL'
  AND name = 'Relance email 1 - angle metier';

UPDATE message_templates
SET template_key = 'FOLLOW_UP_2_EMAIL',
    name = 'Dernier suivi email',
    subject_template = 'Dernier suivi - {{jobTitle}}',
    body_template = $$
{{salutationLine}}

Je me permets un dernier message concernant ma candidature au poste de {{jobTitle}} chez {{companyName}}.

Sans retour de votre part, je comprendrai bien sur que le recrutement a pu avancer ou etre cloture. Si le poste reste ouvert, je serai heureux d'echanger.{{profileValueSentence}}

Merci par avance pour votre retour.

Bien cordialement,
{{candidateFullName}}
$$,
    display_order = 10
WHERE is_system_template = TRUE
  AND action_type = 'FOLLOW_UP_2'
  AND channel = 'EMAIL'
  AND name = 'Relance email 2 - courte';

UPDATE message_templates
SET template_key = 'FIRST_DIRECT_MESSAGE_AFTER_APPLICATION',
    name = 'Premier message direct apres candidature',
    subject_template = 'Suite a ma candidature - {{jobTitle}}',
    body_template = $$
{{salutationLine}}

Je vous contacte directement a la suite de ma candidature au poste de {{jobTitle}} chez {{companyName}}.

Je souhaitais me presenter brievement et vous indiquer que je reste disponible si un echange peut etre utile pour la suite du recrutement.{{profileValueSentence}}

Bien cordialement,
{{candidateFullName}}
$$,
    display_order = 10
WHERE is_system_template = TRUE
  AND action_type = 'NUDGE'
  AND channel = 'EMAIL'
  AND name = 'Nudge email - contact principal';

UPDATE message_templates
SET template_key = 'NUDGE_LINKEDIN',
    name = 'Nudge LinkedIn - court',
    body_template = $$
Bonjour, je me permets de vous ecrire suite a ma candidature au poste de {{jobTitle}} chez {{companyName}}. Si le sujet est toujours d'actualite, je serais ravi d'echanger brievement. Merci, {{candidateFirstName}}
$$,
    display_order = 20
WHERE is_system_template = TRUE
  AND action_type = 'NUDGE'
  AND channel = 'LINKEDIN'
  AND name = 'Nudge LinkedIn - court';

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
    'Relance email formelle - apres candidature portail',
    'FOLLOW_UP_1',
    'EMAIL',
    'Suivi de ma candidature - {{jobTitle}}',
    $$
{{salutationLine}}

Je reviens vers vous concernant ma candidature au poste de {{jobTitle}} chez {{companyName}}, deposee via {{applicationChannel}}.

Je souhaitais savoir si ma candidature avait pu etre examinee et si le poste etait toujours ouvert.{{profileValueSentence}}

Je reste disponible pour echanger si besoin.

Bien cordialement,
{{candidateFullName}}
$$,
    'FOLLOW_UP_1_AFTER_PORTAL_APPLICATION',
    30,
    TRUE,
    TRUE
WHERE NOT EXISTS (
    SELECT 1
    FROM message_templates
    WHERE is_system_template = TRUE
      AND template_key = 'FOLLOW_UP_1_AFTER_PORTAL_APPLICATION'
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
    'Nudge LinkedIn - contact connu',
    'NUDGE',
    'LINKEDIN',
    NULL,
    $$
Bonjour {{contactFirstName}}, je me permets de vous ecrire suite a ma candidature au poste de {{jobTitle}} chez {{companyName}}. Si le sujet est toujours d'actualite, je serais ravi d'echanger brievement. Merci, {{candidateFirstName}}
$$,
    'NUDGE_LINKEDIN_WITH_KNOWN_CONTACT',
    10,
    TRUE,
    TRUE
WHERE NOT EXISTS (
    SELECT 1
    FROM message_templates
    WHERE is_system_template = TRUE
      AND template_key = 'NUDGE_LINKEDIN_WITH_KNOWN_CONTACT'
);
