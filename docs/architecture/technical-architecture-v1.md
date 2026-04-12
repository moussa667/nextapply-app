# Technical Architecture V1 — NextApply

## Goal
Define the technical architecture for the MVP.

The goal is to build:
- a clean MVP
- a real product foundation
- a modular and scalable codebase
- a portfolio-quality full-stack application

---

## Architecture overview

### Frontend
- Angular
- mobile-first web app
- PWA-ready structure
- developed in VS Code

### Backend
- Spring Boot
- modular monolith
- REST API
- developed in IntelliJ

### Database
- PostgreSQL

### Authentication
- JWT access token
- persistent refresh token
- Spring Security

### Notifications
- in-app reminders
- simple email reminders

### File storage
- local storage in development
- extensible to object storage later

---

## Main technical decisions

1. Use a modular monolith
2. Keep business logic in the backend
3. Use REST API
4. Use PostgreSQL as primary database
5. Use Flyway for database migrations
6. Use JWT access token + refresh token strategy
7. Use Angular feature-based frontend structure
8. Avoid microservices in the MVP
9. Avoid React Native in the MVP
10. Avoid AI as a core engine in the MVP

---

## Why modular monolith

This project has:
- one main product
- one main domain
- one developer
- one MVP target

So microservices would add:
- deployment complexity
- development overhead
- maintenance cost
- unnecessary architecture noise

A modular monolith is the best trade-off for:
- speed
- clarity
- scalability
- portfolio quality

---

## Backend structure

Package root:
- `com.nextapply`

Recommended high-level modules:
- common
- config
- security
- auth
- users
- applications
- contacts
- actions
- reminders
- templates
- recommendations
- dashboard

Recommended internal structure per module:
- controller
- dto
- service
- repository
- entity

Example:
- `applications/controller`
- `applications/dto`
- `applications/service`
- `applications/repository`
- `applications/entity`

---

## Frontend structure

Recommended Angular structure:
- core
- shared
- layout
- features

### core
Global technical services:
- auth service
- session service
- guards
- interceptors
- API config
- current user service
- global error handling

### shared
Reusable UI and utility pieces:
- status badge
- loading spinner
- empty state
- confirm dialog
- pipes
- utility helpers

### layout
Application shell:
- header
- main shell
- mobile navigation

### features
Business-focused modules:
- auth
- dashboard
- applications
- contacts
- actions
- profile
- templates

---

## API strategy

Use REST with versioning.

Base path:
- `/api/v1`

Main API areas:
- `/auth`
- `/profile`
- `/applications`
- `/actions`
- `/templates`
- `/dashboard`

The frontend consumes the backend only through these API endpoints.

---

## Business logic placement

Business logic must live in the backend.

Examples:
- effective submission date calculation
- follow-up date calculation
- company-type policy
- nudge recommendation
- cancellation of future actions
- follow-up generation after action completion

The frontend should not duplicate these rules.

Frontend responsibilities:
- forms
- display
- navigation
- local UI state
- API integration

---

## Authentication flow

### Login
- user sends email and password
- backend validates credentials
- backend returns short-lived access token
- backend issues refresh token
- refresh token is persisted

### Access
- frontend sends access token in Authorization header

### Refresh
- frontend requests new access token when needed
- backend validates refresh token
- backend returns new access token

### Logout
- backend revokes refresh token
- session is invalidated

---

## Database and migrations

Database:
- PostgreSQL

Migrations:
- Flyway

Migration strategy:
- one migration file per major table or technical block
- keep migration history explicit and readable

Examples:
- users
- refresh tokens
- applications
- contacts
- actions
- reminders
- templates
- indexes

---

## Reminder architecture

The reminder system is handled in the backend.

Responsibilities:
- identify due reminders
- send reminder emails
- store reminder status
- expose reminder data to frontend if needed

Scheduling remains simple in the MVP.

---

## Deployment approach

### Development
- backend local
- frontend local
- PostgreSQL in Docker

### Production later
- Angular build served statically
- Spring Boot API
- PostgreSQL database
- reverse proxy in front if needed

---

## Naming conventions

### Database
- snake_case

Examples:
- `application_actions`
- `effective_submission_date`

### Java / Spring Boot
- classes: PascalCase
- methods and fields: camelCase

Examples:
- `ApplicationAction`
- `effectiveSubmissionDate`

### Angular / TypeScript
- classes: PascalCase
- variables and methods: camelCase
- folders/components: kebab-case

Examples:
- `ApplicationDetailPageComponent`
- `application-detail-page`

---

## Key technical principles

- keep modules clear
- avoid oversized shared utilities
- avoid mixing domain rules with UI logic
- prefer explicit DTOs
- keep entities aligned with domain concepts
- test critical business rules
- optimize later, not prematurely
- create essential indexes from the beginning

---

## Out of scope for MVP architecture

Not included in V1:
- microservices
- event-driven architecture
- mobile native app
- AI orchestration layer
- recruiter scraping automation
- calendar integration
- advanced analytics engine

---

## Final technical direction

NextApply V1 is built as:
- Angular frontend
- Spring Boot modular monolith backend
- PostgreSQL database
- REST API
- JWT + refresh token auth
- backend-centered business logic
- feature-based frontend organization

This architecture is chosen because it is:
- realistic
- scalable enough for the MVP
- clean
- professional
- suitable for portfolio presentation