package com.nextapply.applications.repository;

import com.nextapply.applications.entity.MessageTemplate;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.users.entity.User;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageTemplateRepository extends JpaRepository<MessageTemplate, UUID> {

    @Query("""
            select template
            from MessageTemplate template
            where template.active = true
              and template.actionType = :actionType
              and template.channel = :channel
              and (template.systemTemplate = true or template.user = :user)
            order by
                case when template.systemTemplate = false then 0 else 1 end,
                template.displayOrder asc,
                template.name asc
            """)
    List<MessageTemplate> findVisibleByUserAndActionTypeAndChannel(
            @Param("user") User user,
            @Param("actionType") ApplicationActionType actionType,
            @Param("channel") ApplicationActionChannel channel
    );

    @Query("""
            select template
            from MessageTemplate template
            where template.active = true
              and template.actionType = :actionType
              and (template.systemTemplate = true or template.user = :user)
            order by
                case when template.systemTemplate = false then 0 else 1 end,
                template.displayOrder asc,
                template.name asc
            """)
    List<MessageTemplate> findVisibleByUserAndActionType(
            @Param("user") User user,
            @Param("actionType") ApplicationActionType actionType
    );

    @Query("""
            select template
            from MessageTemplate template
            where template.id = :templateId
              and template.active = true
              and (template.systemTemplate = true or template.user = :user)
            """)
    Optional<MessageTemplate> findVisibleById(
            @Param("templateId") UUID templateId,
            @Param("user") User user
    );

    void deleteAllByUser(User user);
}
