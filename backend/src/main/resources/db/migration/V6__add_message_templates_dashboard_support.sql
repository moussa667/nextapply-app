CREATE TABLE message_templates (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID,
    name VARCHAR(150) NOT NULL,
    action_type VARCHAR(50) NOT NULL,
    channel VARCHAR(50) NOT NULL,
    subject_template VARCHAR(255),
    body_template TEXT NOT NULL,
    display_order INTEGER NOT NULL DEFAULT 0,
    is_system_template BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_message_templates_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_message_templates_lookup
    ON message_templates (action_type, channel, is_active, is_system_template, display_order);

CREATE INDEX idx_message_templates_user
    ON message_templates (user_id, is_active);

ALTER TABLE application_actions
    ADD COLUMN used_message_template_id UUID,
    ADD COLUMN message_subject_snapshot VARCHAR(255),
    ADD COLUMN message_body_snapshot TEXT;

ALTER TABLE application_actions
    ADD CONSTRAINT fk_application_actions_used_message_template
        FOREIGN KEY (used_message_template_id) REFERENCES message_templates (id) ON DELETE SET NULL;

CREATE INDEX idx_application_actions_used_message_template
    ON application_actions (used_message_template_id);

CREATE INDEX idx_applications_user_archived_updated_at
    ON applications (user_id, archived, updated_at DESC);

CREATE INDEX idx_applications_user_archived_company_name
    ON applications (user_id, archived, company_name);

INSERT INTO message_templates (
    name,
    action_type,
    channel,
    subject_template,
    body_template,
    display_order,
    is_system_template,
    is_active
)
VALUES
    (
        'Relance email 1 - directe',
        'FOLLOW_UP_1',
        'EMAIL',
        'Relance candidature {{jobTitle}} - {{companyName}}',
        '{{contactGreeting}},\n\nJe me permets de revenir vers vous au sujet de ma candidature pour le poste de {{jobTitle}} chez {{companyName}}.\n\nToujours tres interesse(e) par cette opportunite, je serais ravi(e) d''echanger si le process est toujours en cours.\n\nBien a vous,\n{{userFullName}}',
        1,
        TRUE,
        TRUE
    ),
    (
        'Relance email 1 - angle metier',
        'FOLLOW_UP_1',
        'EMAIL',
        'Suivi candidature {{jobTitle}} - {{companyName}}',
        '{{contactGreeting}},\n\nJe reviens vers vous concernant ma candidature pour le poste de {{jobTitle}} chez {{companyName}}.\n\nLe role reste tres aligné avec mon parcours et je pense pouvoir contribuer rapidement sur les sujets lies a l''equipe. Je serais heureux(se) d''en discuter si le recrutement est toujours ouvert.\n\nBien cordialement,\n{{userFullName}}',
        2,
        TRUE,
        TRUE
    ),
    (
        'Relance email 2 - courte',
        'FOLLOW_UP_2',
        'EMAIL',
        'Dernier suivi candidature {{jobTitle}} - {{companyName}}',
        '{{contactGreeting}},\n\nJe me permets une derniere relance au sujet de ma candidature pour {{jobTitle}} chez {{companyName}}.\n\nSi le poste est toujours ouvert, je reste disponible pour echanger. Dans le cas contraire, merci tout de meme pour votre retour.\n\nBien a vous,\n{{userFullName}}',
        1,
        TRUE,
        TRUE
    ),
    (
        'Nudge email - contact principal',
        'NUDGE',
        'EMAIL',
        'Petit suivi - {{jobTitle}} / {{companyName}}',
        '{{contactGreeting}},\n\nJe me permets un message rapide concernant le poste de {{jobTitle}} chez {{companyName}}.\n\nSi vous avez quelques minutes cette semaine, je serais ravi(e) d''echanger avec vous sur cette opportunite et sur la meilleure personne a suivre dans le process.\n\nMerci,\n{{userFullName}}',
        1,
        TRUE,
        TRUE
    ),
    (
        'Nudge LinkedIn - court',
        'NUDGE',
        'LINKEDIN',
        NULL,
        'Bonjour {{contactFirstName}}, je vous contacte suite a ma candidature au poste de {{jobTitle}} chez {{companyName}}. Si le sujet est toujours d''actualite, je serais ravi(e) d''echanger quelques minutes. Merci, {{userFirstName}} {{userLastName}}',
        1,
        TRUE,
        TRUE
    );
