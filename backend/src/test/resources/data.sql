INSERT INTO message_templates (
    id,
    user_id,
    name,
    action_type,
    channel,
    subject_template,
    body_template,
    template_key,
    display_order,
    is_system_template,
    is_active,
    created_at,
    updated_at
)
VALUES
    (
        '00000000-0000-0000-0000-000000000101',
        NULL,
        'Relance email formelle - candidature directe',
        'FOLLOW_UP_1',
        'EMAIL',
        'Suivi de ma candidature - {{jobTitle}}',
        '{{salutationLine}}

Je me permets de revenir vers vous concernant ma candidature au poste de {{jobTitle}}, {{applicationDateReference}} chez {{companyName}}.

Je souhaitais savoir si le processus de recrutement etait toujours en cours.{{profileValueSentence}}

Je reste disponible pour echanger ou transmettre toute information complementaire.

Bien cordialement,
{{candidateFullName}}',
        'FOLLOW_UP_1_EMAIL_DIRECT',
        10,
        TRUE,
        TRUE,
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP
    ),
    (
        '00000000-0000-0000-0000-000000000102',
        NULL,
        'Relance email formelle - contact identifie',
        'FOLLOW_UP_1',
        'EMAIL',
        'Suivi de ma candidature - {{jobTitle}}',
        '{{salutationLine}}

Je me permets de vous recontacter au sujet de ma candidature au poste de {{jobTitle}}, {{applicationDateReference}} chez {{companyName}}.

Je voulais savoir si le recrutement etait toujours en cours et si un echange restait envisageable.{{profileValueSentence}}

Je reste bien entendu disponible si vous souhaitez plus d''informations.

Bien cordialement,
{{candidateFullName}}',
        'FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT',
        20,
        TRUE,
        TRUE,
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP
    ),
    (
        '00000000-0000-0000-0000-000000000103',
        NULL,
        'Relance email formelle - apres candidature portail',
        'FOLLOW_UP_1',
        'EMAIL',
        'Suivi de ma candidature - {{jobTitle}}',
        '{{salutationLine}}

Je reviens vers vous concernant ma candidature au poste de {{jobTitle}} chez {{companyName}}, deposee via {{applicationChannel}}.

Je souhaitais savoir si ma candidature avait pu etre examinee et si le poste etait toujours ouvert.{{profileValueSentence}}

Je reste disponible pour echanger si besoin.

Bien cordialement,
{{candidateFullName}}',
        'FOLLOW_UP_1_AFTER_PORTAL_APPLICATION',
        30,
        TRUE,
        TRUE,
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP
    ),
    (
        '00000000-0000-0000-0000-000000000104',
        NULL,
        'Dernier suivi email',
        'FOLLOW_UP_2',
        'EMAIL',
        'Dernier suivi - {{jobTitle}}',
        '{{salutationLine}}

Je me permets un dernier message concernant ma candidature au poste de {{jobTitle}} chez {{companyName}}.

Sans retour de votre part, je comprendrai bien sur que le recrutement a pu avancer ou etre cloture. Si le poste reste ouvert, je serai heureux d''echanger.{{profileValueSentence}}

Merci par avance pour votre retour.

Bien cordialement,
{{candidateFullName}}',
        'FOLLOW_UP_2_EMAIL',
        10,
        TRUE,
        TRUE,
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP
    ),
    (
        '00000000-0000-0000-0000-000000000105',
        NULL,
        'Premier message direct apres candidature',
        'NUDGE',
        'EMAIL',
        'Suite a ma candidature - {{jobTitle}}',
        '{{salutationLine}}

Je vous contacte directement a la suite de ma candidature au poste de {{jobTitle}} chez {{companyName}}.

Je souhaitais me presenter brievement et vous indiquer que je reste disponible si un echange peut etre utile pour la suite du recrutement.{{profileValueSentence}}

Bien cordialement,
{{candidateFullName}}',
        'FIRST_DIRECT_MESSAGE_AFTER_APPLICATION',
        10,
        TRUE,
        TRUE,
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP
    ),
    (
        '00000000-0000-0000-0000-000000000106',
        NULL,
        'Nudge LinkedIn - contact connu',
        'NUDGE',
        'LINKEDIN',
        NULL,
        'Bonjour {{contactFirstName}}, je me permets de vous ecrire suite a ma candidature au poste de {{jobTitle}} chez {{companyName}}. Si le sujet est toujours d''actualite, je serais ravi d''echanger brievement. Merci, {{candidateFirstName}}',
        'NUDGE_LINKEDIN_WITH_KNOWN_CONTACT',
        10,
        TRUE,
        TRUE,
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP
    ),
    (
        '00000000-0000-0000-0000-000000000107',
        NULL,
        'Nudge LinkedIn - court',
        'NUDGE',
        'LINKEDIN',
        NULL,
        'Bonjour, je me permets de vous ecrire suite a ma candidature au poste de {{jobTitle}} chez {{companyName}}. Si le sujet est toujours d''actualite, je serais ravi d''echanger brievement. Merci, {{candidateFirstName}}',
        'NUDGE_LINKEDIN',
        20,
        TRUE,
        TRUE,
        CURRENT_TIMESTAMP,
        CURRENT_TIMESTAMP
    );
