# Data Model V1 — NextApply

## Goal
Define the core data model for the MVP.

The MVP focuses on:
- user authentication
- job applications tracking
- linked contacts
- follow-up actions
- reminders
- message templates
- history and traceability

---

## Main design principles

1. Separate application status from follow-up actions
2. Store business-relevant dates explicitly
3. Keep the model simple and scalable
4. Avoid premature entities that are not needed in the MVP
5. Keep recommendation results as planned actions, not as a separate AI entity

---

## Core entities

### 1. User
Represents the application user.

Main fields:
- id
- firstName
- lastName
- email
- passwordHash
- city
- targetRole
- experienceLevel
- timezone
- emailRemindersEnabled
- inAppRemindersEnabled
- defaultReminderTime
- createdAt
- updatedAt

---

### 2. RefreshToken
Represents a persistent refresh token for authentication sessions.

Main fields:
- id
- userId
- tokenHash
- expiresAt
- revokedAt
- createdAt

---

### 3. Application
Represents a job application created by a user.

Main fields:
- id
- userId
- companyName
- roleTitle
- status
- applicationChannel
- companyType
- locationCity
- offerUrl
- submittedAt
- effectiveSubmissionDate
- doNotFollowUp
- userPriority
- recruiterName
- recruiterEmail
- notes
- cvSent
- coverLetterSent
- extraDocumentSent
- archivedAt
- createdAt
- updatedAt

Notes:
- `submittedAt` = real submission date and time
- `effectiveSubmissionDate` = business date used for follow-up rules

---

### 4. ApplicationContact
Represents a manual contact linked to a job application.

Main fields:
- id
- applicationId
- fullName
- contactType
- preferredChannel
- email
- linkedinUrl
- companyRoleTitle
- notes
- isPrimary
- createdAt
- updatedAt

---

### 5. ApplicationStatusHistory
Stores status change history for an application.

Main fields:
- id
- applicationId
- oldStatus
- newStatus
- changeReason
- changedAt
- changedByUserId

---

### 6. ApplicationAction
Represents a follow-up related action.

Used for:
- nudge
- follow-up 1
- follow-up 2
- note

Main fields:
- id
- userId
- applicationId
- contactId
- actionType
- actionStatus
- originType
- channel
- tone
- dueDate
- recommendedSendTime
- subjectSnapshot
- messageSnapshot
- reasoningSummary
- outcomeNote
- completedAt
- createdAt
- updatedAt

Important:
This entity replaces the need for a separate `FollowUp` table.

---

### 7. ActionReminder
Represents a reminder related to an action.

Main fields:
- id
- actionId
- userId
- reminderChannel
- scheduledFor
- status
- sentAt
- errorMessage
- createdAt
- updatedAt

---

### 8. MessageTemplate
Represents a reusable message template.

Main fields:
- id
- userId
- name
- templateType
- channel
- tone
- subjectTemplate
- bodyTemplate
- isSystemTemplate
- isActive
- createdAt
- updatedAt

---

### 9. ApplicationAttachment
Represents a file linked to an application.

Main fields:
- id
- applicationId
- fileName
- fileType
- storagePath
- fileSizeBytes
- attachmentKind
- createdAt

---

## Main relationships

- one user has many applications
- one user has many refresh tokens
- one application has many contacts
- one application has many status history records
- one application has many actions
- one action can have many reminders
- one application can have many attachments
- one user can have many message templates

---

## MVP enums

### ApplicationStatus
- DRAFT
- SUBMITTED
- INTERVIEW
- TECHNICAL_TEST
- REJECTED
- HIRED
- CLOSED_NO_RESPONSE
- ARCHIVED

### ApplicationChannel
- EMAIL
- LINKEDIN_EASY_APPLY
- INDEED
- COMPANY_SITE
- REFERRAL
- OTHER

### CompanyType
- STARTUP
- PME
- ESN
- BANK
- LARGE_COMPANY
- OTHER

### UserPriority
- LOW
- MEDIUM
- HIGH

### ContactType
- RECRUITER
- EMPLOYEE
- ALUMNI
- MANAGER
- OTHER

### ContactChannel
- EMAIL
- LINKEDIN
- PHONE
- OTHER

### ActionType
- NUDGE
- FOLLOW_UP_1
- FOLLOW_UP_2
- NOTE

### ActionStatus
- PLANNED
- DONE
- SKIPPED
- CANCELED

### ActionOriginType
- SYSTEM_RECOMMENDED
- USER_CREATED

### TemplateType
- NUDGE
- FOLLOW_UP
- FOLLOW_UP_SHORT
- LINKEDIN_MESSAGE
- POST_INTERVIEW

### ReminderChannel
- EMAIL
- IN_APP

### ReminderStatus
- PENDING
- SENT
- FAILED
- CANCELED

---

## Key business rules linked to data model

- application status must remain separate from action type
- effective submission date is stored and not recalculated every time
- max 1 nudge and max 2 formal follow-ups per application
- no future follow-up if application status becomes REJECTED, HIRED, INTERVIEW, or TECHNICAL_TEST
- no future follow-up if `doNotFollowUp = true`

---

## Data model decisions for MVP

Kept:
- users
- refresh tokens
- applications
- application contacts
- application actions
- reminders
- templates
- status history
- attachments

Not included as separate entities:
- company
- job offer
- AI recommendation
- recruiter search automation

Reason:
not necessary for MVP and would add unnecessary complexity.