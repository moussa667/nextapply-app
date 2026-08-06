package com.nextapply.applications.service.template;

import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.MessageTemplateVariantStyle;
import java.util.Arrays;

public enum MessageTemplateSystemKey {
    FOLLOW_UP_1_EMAIL_DIRECT(
            ApplicationActionType.FOLLOW_UP_1,
            ApplicationActionChannel.EMAIL,
            "Relance concise",
            "Version courte, proche du suivi standard.",
            MessageTemplateVariantStyle.CONCISE,
            false
    ),
    FOLLOW_UP_1_EMAIL_DIRECT_PERSONALIZED(
            ApplicationActionType.FOLLOW_UP_1,
            ApplicationActionChannel.EMAIL,
            "Relance personnalisée",
            "Ajoute une phrase de valeur à partir des données explicites du profil.",
            MessageTemplateVariantStyle.PERSONALIZED,
            true
    ),
    FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT(
            ApplicationActionType.FOLLOW_UP_1,
            ApplicationActionChannel.EMAIL,
            "Relance concise",
            "Version courte adressée à un contact identifié.",
            MessageTemplateVariantStyle.CONCISE,
            false
    ),
    FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT_PERSONALIZED(
            ApplicationActionType.FOLLOW_UP_1,
            ApplicationActionChannel.EMAIL,
            "Relance personnalisée",
            "Ajoute une phrase de valeur à un contact identifié.",
            MessageTemplateVariantStyle.PERSONALIZED,
            true
    ),
    FOLLOW_UP_1_AFTER_PORTAL_APPLICATION(
            ApplicationActionType.FOLLOW_UP_1,
            ApplicationActionChannel.EMAIL,
            "Relance concise",
            "Version courte après une candidature déposée via un portail.",
            MessageTemplateVariantStyle.CONCISE,
            false
    ),
    FOLLOW_UP_1_AFTER_PORTAL_APPLICATION_PERSONALIZED(
            ApplicationActionType.FOLLOW_UP_1,
            ApplicationActionChannel.EMAIL,
            "Relance personnalisée",
            "Ajoute une phrase de valeur après une candidature déposée via un portail.",
            MessageTemplateVariantStyle.PERSONALIZED,
            true
    ),
    FOLLOW_UP_2_EMAIL(
            ApplicationActionType.FOLLOW_UP_2,
            ApplicationActionChannel.EMAIL,
            "Relance concise",
            "Dernier suivi court avant clôture.",
            MessageTemplateVariantStyle.CONCISE,
            false
    ),
    FOLLOW_UP_2_EMAIL_PERSONALIZED(
            ApplicationActionType.FOLLOW_UP_2,
            ApplicationActionChannel.EMAIL,
            "Relance personnalisée",
            "Dernier suivi avec une phrase de valeur concise.",
            MessageTemplateVariantStyle.PERSONALIZED,
            true
    ),
    NUDGE_LINKEDIN(
            ApplicationActionType.NUDGE,
            ApplicationActionChannel.LINKEDIN,
            "Nudge LinkedIn",
            "Message LinkedIn court et naturel.",
            null,
            false
    ),
    NUDGE_LINKEDIN_WITH_KNOWN_CONTACT(
            ApplicationActionType.NUDGE,
            ApplicationActionChannel.LINKEDIN,
            "Nudge LinkedIn",
            "Message LinkedIn adressé à un contact connu.",
            null,
            false
    ),
    FIRST_DIRECT_MESSAGE_AFTER_APPLICATION(
            ApplicationActionType.NUDGE,
            ApplicationActionChannel.EMAIL,
            "Premier contact direct",
            "Premier message direct après une candidature.",
            null,
            false
    );

    private final ApplicationActionType actionType;
    private final ApplicationActionChannel channel;
    private final String categoryLabel;
    private final String description;
    private final MessageTemplateVariantStyle variantStyle;
    private final boolean requiresReliablePersonalization;

    MessageTemplateSystemKey(
            ApplicationActionType actionType,
            ApplicationActionChannel channel,
            String categoryLabel,
            String description,
            MessageTemplateVariantStyle variantStyle,
            boolean requiresReliablePersonalization
    ) {
        this.actionType = actionType;
        this.channel = channel;
        this.categoryLabel = categoryLabel;
        this.description = description;
        this.variantStyle = variantStyle;
        this.requiresReliablePersonalization = requiresReliablePersonalization;
    }

    public ApplicationActionType actionType() {
        return actionType;
    }

    public ApplicationActionChannel channel() {
        return channel;
    }

    public String categoryLabel() {
        return categoryLabel;
    }

    public String description() {
        return description;
    }

    public MessageTemplateVariantStyle variantStyle() {
        return variantStyle;
    }

    public boolean requiresReliablePersonalization() {
        return requiresReliablePersonalization;
    }

    public static MessageTemplateSystemKey fromDatabaseValue(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return null;
        }

        return Arrays.stream(values())
                .filter(value -> value.name().equalsIgnoreCase(rawValue.trim()))
                .findFirst()
                .orElse(null);
    }
}
