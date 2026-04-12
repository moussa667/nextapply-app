# NextApply

NextApply is a mobile-first web application that helps job seekers track their applications and manage follow-ups in a structured, practical, and actionable way.

The product is not just an application tracker. Its core value is to help users identify the next relevant action to take after submitting an application.

---

## Table of Contents

- [Overview](#overview)
- [Problem](#problem)
- [Solution](#solution)
- [Core Value Proposition](#core-value-proposition)
- [Target Users](#target-users)
- [MVP Scope](#mvp-scope)
- [Out of Scope for MVP](#out-of-scope-for-mvp)
- [Core User Journey](#core-user-journey)
- [Business Rules V1](#business-rules-v1)
- [Tech Stack](#tech-stack)
- [Architecture](#architecture)
- [Repository Structure](#repository-structure)
- [Documentation](#documentation)
- [Local Development](#local-development)
- [Environment Variables](#environment-variables)
- [Database and Migrations](#database-and-migrations)
- [Authentication Strategy](#authentication-strategy)
- [Current Project Status](#current-project-status)
- [Roadmap](#roadmap)
- [Design Principles](#design-principles)
- [Naming Conventions](#naming-conventions)
- [Author Notes](#author-notes)

---

## Overview

NextApply is designed for people who apply to many jobs or internships and then struggle to keep track of what happens next.

Instead of only storing applications, the product helps the user answer a more important question:

**What should I do next for this application?**

The MVP focuses on:
- tracking job applications
- planning follow-up actions
- showing actions due today
- keeping a clear history
- reducing the mental load of job searching

---

## Problem

Job seekers often apply through multiple channels:
- email
- LinkedIn Easy Apply
- Indeed
- company career websites
- referrals
- other channels

After submitting applications, many users lose track of:
- when they applied
- where they applied
- whether they should follow up
- when they should follow up
- who they can contact
- what they already sent
- what they should do next

This creates:
- missed follow-ups
- poor tracking
- duplicated effort
- stress and mental overload
- lower visibility over the application process

---

## Solution

NextApply provides a structured workflow for managing the post-application phase.

The application helps users:
- centralize all job applications
- keep associated contacts in one place
- calculate recommended follow-up actions
- view actions due today
- mark actions as completed
- keep action history
- use simple message templates
- maintain a clearer and more disciplined job search process

---

## Core Value Proposition

NextApply helps users:
- centralize applications
- track application history
- identify the next important action
- follow up at the right time
- keep a clean and readable pipeline
- reduce the mental load of job searching

This product is intentionally action-oriented.

It is not only about storing data.  
It is about helping the user move forward.

---

## Target Users

The MVP primarily targets:
- students looking for internships
- recent graduates
- junior job seekers
- entry-level candidates applying to multiple opportunities

Why this target first:
- the pain is frequent and real
- the process is often chaotic
- the need for structure is high
- the MVP can provide immediate value

---

## MVP Scope

The MVP includes the following features.

### Authentication
- register
- login
- logout
- current user session

### User Profile
- basic user information
- city
- target role
- experience level
- reminder preferences

### Applications
- create an application
- edit an application
- view application list
- view application details
- archive an application
- update application status

### Contacts
- add manual contact
- edit manual contact
- delete manual contact

### Actions
- nudge
- follow-up 1
- follow-up 2
- note
- mark action as done
- skip action
- cancel action

### Recommendation Engine V1
- effective submission date calculation
- follow-up 1 recommendation
- follow-up 2 recommendation
- nudge recommendation
- cancellation of future actions when status becomes blocking

### Dashboard
- active applications count
- actions due today
- overdue actions
- recent applications
- interviews
- rejections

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

## Out of Scope for MVP

The following features are intentionally excluded from the MVP:
- React Native mobile app
- AI offer analysis
- AI relevance scoring
- AI interview preparation
- Gmail synchronization
- LinkedIn scraping
- recruiter auto-discovery
- calendar integration
- native push notifications
- advanced analytics
- multi-user collaboration
- recruiter/company-side features

These features may be explored later, but they are not part of the initial delivery scope.

---

## Core User Journey

The main MVP flow is:

1. the user creates an application  
2. the system calculates the effective submission date  
3. the system creates recommended actions when applicable  
4. the user sees upcoming or due actions  
5. the user opens an action  
6. the user uses a template or writes a message  
7. the user marks the action as completed  
8. the system updates history and prepares the next step  

This is the most important loop in the product.

---

## Business Rules V1

The MVP uses a deterministic business rule engine.

### Submission Date Rule
- submission before **16:30** means effective submission day is the same day
- submission at or after **16:30** means effective submission day is the next business day

### Business Days
- business days are **Monday to Friday**
- weekends are excluded from recommendation date calculation
- public holidays are not handled in V1

### Follow-up 1 Rule
- small company types → follow-up 1 at **J+4 business days**
- large company types → follow-up 1 at **J+5 business days**

### Follow-up 2 Rule
- follow-up 2 is created only after follow-up 1 is completed
- follow-up 2 is limited to the MVP policy

### Limits
- maximum **1 nudge**
- maximum **2 formal follow-ups**

### Blocking Statuses
No future follow-up is allowed when application status becomes:
- `REJECTED`
- `HIRED`
- `INTERVIEW`
- `TECHNICAL_TEST`

### Manual Stop
- user can disable follow-up for a specific application
- future follow-up actions are then canceled

---

## Tech Stack

### Frontend
- Angular
- mobile-first web application
- PWA-ready structure
- developed in VS Code

### Backend
- Spring Boot
- modular monolith architecture
- REST API
- developed in IntelliJ IDEA

### Database
- PostgreSQL

### Security
- Spring Security
- JWT access token
- persistent refresh token strategy

### Database migrations
- Flyway

### Local infrastructure
- Docker Compose

---

## Architecture

### Global Architecture

- **Frontend:** Angular
- **Backend:** Spring Boot
- **Database:** PostgreSQL
- **API style:** REST
- **Auth strategy:** JWT access token + refresh token
- **Reminder system:** backend-managed
- **Business logic:** backend-centered

### Architectural Direction

This project uses a **modular monolith** because:
- there is one main product
- one main business domain
- one developer
- one MVP target
- microservices would add complexity without real value at this stage

### Backend Principle
Business logic lives in the backend.

Examples:
- effective submission date calculation
- follow-up date calculation
- recommendation generation
- cancellation of future actions
- workflow rules

### Frontend Principle
The frontend is responsible for:
- forms
- display
- navigation
- user interactions
- local UI state
- API integration

It should not duplicate core business rules.

---

## Repository Structure

```text
NextApply/
  README.md
  .gitignore
  docker-compose.yml
  .env.example

  docs/
    prd/
    architecture/
    wireframes/
    api/

  backend/
    pom.xml
    src/

  frontend/
    package.json
    angular.json
    src/
```

### Workspace usage
- `backend/` is intended to be used mainly in **IntelliJ**
- `frontend/` is intended to be used mainly in **VS Code**
- `docs/` contains product and architecture references

---

## Documentation

Main project notes are stored in:

- `docs/prd/mvp-foundation.md`
- `docs/architecture/data-model-v1.md`
- `docs/architecture/technical-architecture-v1.md`
- `docs/architecture/conventions.md`
- `docs/wireframes/`

These documents are intentionally short and focused.  
They are meant to preserve direction, not create unnecessary documentation overhead.

---

## Local Development

### Prerequisites
Install:
- Java 21 or compatible project JDK
- Maven
- Node.js and npm
- Angular CLI
- Docker
- PostgreSQL via Docker Compose

### Local workflow
- run PostgreSQL with Docker Compose
- run backend with Spring Boot
- run frontend with Angular

### Typical setup
- backend runs on `localhost:8080`
- frontend runs on `localhost:4200`
- PostgreSQL runs in Docker

---

## Environment Variables

A `.env.example` file is provided for environment reference.

Typical variables may include:
- `POSTGRES_DB`
- `POSTGRES_USER`
- `POSTGRES_PASSWORD`
- `SPRING_PROFILES_ACTIVE`
- `JWT_SECRET`

Actual values should not be committed to version control.

---

## Database and Migrations

The project uses:
- PostgreSQL for persistence
- Flyway for schema migrations

### Migration strategy
Schema changes are tracked explicitly through migration files.

Examples:
- users
- refresh tokens
- applications
- contacts
- actions
- reminders
- templates
- indexes

### Design principles
- keep entities simple and aligned with business concepts
- separate application status from follow-up actions
- store effective business dates explicitly
- avoid premature technical complexity

---

## Authentication Strategy

The planned authentication model is:

- short-lived JWT access token
- persistent refresh token
- refresh token storage in database
- session revocation support

### Why this approach
It provides a good trade-off between:
- security
- user experience
- maintainability
- portfolio-quality architecture

---

## Current Project Status

Current phase: **Sprint 0 — Foundations**

Main focus:
- repository structure
- backend bootstrap
- frontend bootstrap
- PostgreSQL setup
- Flyway setup
- architecture baseline
- documentation baseline

The product is being built incrementally sprint by sprint.

---

## Roadmap

### Sprint 0
- repository setup
- backend bootstrap
- frontend bootstrap
- PostgreSQL
- Flyway
- architecture baseline

### Sprint 1
- authentication
- user profile minimal

### Sprint 2
- applications CRUD
- status history

### Sprint 3
- contacts
- recommendation engine V1

### Sprint 4
- actions of the day
- action workflow

### Sprint 5
- templates
- dashboard
- search/filter basics

### Sprint 6
- reminders
- responsive UX polish

### Sprint 7
- tests
- demo data
- technical cleanup

### Sprint 8
- deployment
- portfolio presentation
- final polish

---

## Design Principles

This project follows these principles:

- keep the MVP small and useful
- prioritize actionability over feature volume
- keep business logic in the backend
- avoid premature AI integration
- avoid microservices in the MVP
- use explicit DTOs
- use a modular structure
- keep documentation short and useful
- optimize only where it matters

---

## Naming Conventions

### Database
- `snake_case`

Examples:
- `application_actions`
- `effective_submission_date`

### Java / Spring Boot
- classes: `PascalCase`
- methods and fields: `camelCase`

Examples:
- `ApplicationAction`
- `effectiveSubmissionDate`

### Angular / TypeScript
- classes: `PascalCase`
- variables and methods: `camelCase`
- folders/components: `kebab-case`

Examples:
- `ApplicationDetailPageComponent`
- `application-detail-page`

---

## Author Notes

NextApply is designed as a portfolio-quality full-stack project with real product thinking behind it.

The goal is not to build a fake demo project, but to create:
- a realistic product foundation
- a clean modular architecture
- a useful MVP with real user value
- a project that can be discussed seriously in interviews

The current working name is **NextApply**.  
This may still evolve later without changing the technical foundation.
