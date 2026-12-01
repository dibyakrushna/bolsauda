# BolSauda — Agent Development Instructions

This file contains the permanent development instructions for AI coding agents working on **BolSauda**.

## Project Context

BolSauda is a voice-first supplier quotation and purchase intelligence application for small hardware and construction-material businesses in India.

## Technology Stack

- **Frontend:** React + TypeScript
- **Backend:** Java 21 + Spring Boot 3
- **AI Service:** Python 3.11+ + FastAPI
- **Database:** PostgreSQL
- **API Communication:** REST

## Architecture Rules

- Spring Boot is the source of truth for all business data.
- FastAPI handles AI and voice-related processing only.
- FastAPI must never directly access or modify the database.
- Frontend communicates with Spring Boot through REST APIs.
- Spring Boot communicates with FastAPI for AI operations.

## Business Rules

- Never invent supplier information, quotations, prices, or delivery dates.
- Never treat unknown charges as zero.
- All financial calculations must happen deterministically in Java.
- AI-extracted quotations require user confirmation before saving.
- Never compare incompatible quantities or units without clearly indicating the limitation.

## Coding Rules

- Write modular, readable, and maintainable code.
- Follow established conventions for Java, Python, and TypeScript.
- Use environment variables for secrets and configuration.
- Never hardcode API keys, passwords, or tokens.
- Validate all API inputs.
- Handle errors gracefully.
- Avoid unnecessary dependencies.
- Do not implement features beyond the current task.
- Do not overwrite existing code without inspecting it.
- Explain major architectural changes before implementing them.
- Test each feature before reporting completion.

## Agent Workflow

- Inspect existing files before making changes.
- Work only on the task currently requested.
- Preserve existing working functionality.
- Run relevant builds and tests after changes.
- Report files created or modified, commands executed, test results, and known issues.
- If blocked, explain the issue instead of silently using a workaround.
