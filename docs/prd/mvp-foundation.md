# MVP Foundation — NextApply

## Product overview
NextApply is a mobile-first web application that helps job seekers track their applications and manage follow-ups in a structured and practical way.

The product is not just an application tracker.  
Its main value is to help the user identify the next relevant action to take after submitting an application.

---

## Problem
Job seekers usually apply through many channels:
- email
- LinkedIn Easy Apply
- Indeed
- company career site
- referral
- other channels

After that, they often lose track of:
- when they applied
- where they applied
- whether they should follow up
- when they should follow up
- who they can contact
- what they already sent
- what they should do next

This leads to:
- missed follow-ups
- disorganized tracking
- duplicated effort
- stress and mental overload
- lower visibility over the job search process

---

## Core value proposition
NextApply helps users:
- centralize job applications
- track application history
- identify the next important action
- follow up at the right time
- keep a clear and structured pipeline
- reduce the mental load of job searching

The product answer should always be:

**What should I do next for this application?**

---

## Primary persona
Primary MVP user:

**Junior job seeker / student / recent graduate** looking for:
- internship
- first job
- junior position
- entry-level opportunity

This persona is chosen because:
- the pain is real and frequent
- the need for structure is high
- the job search is often chaotic
- the MVP can bring immediate value

---

## MVP goal
The MVP must allow a user to:
- create and manage job applications
- link contacts to an application
- see planned follow-up actions
- see actions due today
- mark actions as completed
- keep action and status history
- use simple follow-up message templates
- receive simple reminders

---

## In scope for MVP
The MVP includes:

### Authentication
- register
- login
- logout
- current user session

### Profile
- basic profile information
- simple reminder preferences

### Applications
- create application
- edit application
- list applications
- application details
- archive application
- update application status

### Contacts
- add manual contact
- edit manual contact
- remove contact

### Actions
- nudge
- follow-up 1
- follow-up 2
- note
- mark action as done
- skip action
- cancel action

### Recommendation engine V1
- effective submission date calculation
- follow-up 1 recommendation
- follow-up 2 recommendation
- nudge recommendation
- cancellation of future actions when status blocks follow-up

### Dashboard
- active applications
- actions due today
- overdue actions
- interviews
- rejections
- recent applications

### Templates
- standard follow-up template
- short follow-up template
- LinkedIn message template
- nudge template

### Reminders
- in-app reminders
- simple email reminders

### History
- application status history
- action history

---

## Out of scope for MVP
The MVP does not include:
- React Native mobile app
- AI offer analysis
- AI relevance score
- AI interview preparation
- Gmail sync
- LinkedIn scraping
- recruiter auto-discovery
- calendar integration
- advanced analytics
- native push notifications
- multi-user collaboration
- recruiter/company-side features

---

## Core user journey
Main MVP flow:

1. the user creates an application  
2. the system calculates the effective submission date  
3. the system creates recommended actions when applicable  
4. the user sees upcoming or due actions  
5. the user opens an action  
6. the user uses a template or writes a message  
7. the user marks the action as completed  
8. the system updates history and plans the next step

This is the most important loop in the product.

---

## Key business rules V1
- submission before 16:30 means effective submission day is the same day
- submission at or after 16:30 means effective submission day is the next business day
- business days are Monday to Friday
- small company types use follow-up 1 at J+4 business days
- large company types use follow-up 1 at J+5 business days
- follow-up 2 is created only after follow-up 1 is completed
- maximum 1 nudge per application
- maximum 2 formal follow-ups per application
- no future follow-up if application status becomes REJECTED, HIRED, INTERVIEW, or TECHNICAL_TEST
- no future follow-up if the user disables follow-up for the application

---

## Product principles
- keep the product focused on actionability
- keep the MVP small and useful
- keep business logic in the backend
- avoid premature complexity
- avoid AI as the core engine in V1
- prioritize clarity over feature volume

---

## MVP success criteria
The MVP is successful if a user can:
- manage multiple applications without confusion
- know what action is due today
- understand why an action is recommended
- keep follow-up history clear
- reduce missed follow-ups
- feel more in control of the job search process

---

## Tech stack
- Frontend: Angular
- Backend: Spring Boot
- Database: PostgreSQL
- Architecture: modular monolith
- API: REST
- Auth: JWT access token + refresh token
- Frontend IDE: VS Code
- Backend IDE: IntelliJ

---

## Repository structure
- one root repository
- backend in `backend/`
- frontend in `frontend/`
- docs in `docs/`

---

## Working name
Current working name: **NextApply**

This name can still change later without affecting the technical foundation.