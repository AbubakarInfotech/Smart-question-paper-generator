# Smart Question Paper Generator

An Android application that helps teachers, tutors, and students create structured question papers from study material with AI assistance.

## Overview

The project is built with **Kotlin** and **Jetpack Compose**. Its product specification describes support for configurable exam sections, question types, difficulty levels, English/Urdu output, answer keys, and PDF export.

## Planned / specified capabilities

- Enter or upload study material.
- Configure question types such as MCQs, fill-in-the-blanks, true/false, short and long answers, and matching.
- Set question counts, marks, and difficulty.
- Generate papers in English or Urdu using Google Gemini.
- Review an answer key and export a formatted PDF.
- Save generated papers locally using Room.

> Feature availability may vary by implementation. See [PRD.md](PRD.md) for the detailed product specification.

## Tech stack

- Kotlin, Android, Jetpack Compose, Material 3
- Room database
- Retrofit / OkHttp and Moshi
- Google Gemini integration
- Android PDF document support

## Getting started

1. Clone this repository.
2. Open the project in the latest compatible Android Studio.
3. Allow Gradle to sync and install the required Android SDK components.
4. Configure the required secrets using the provided `.env.example` as a reference. Never commit real API keys.
5. Build and run the app on an Android device or emulator.

## Configuration

The project uses the Gradle Secrets plugin. Keep private credentials out of Git and provide them through your local development environment.

## Project structure

- `app/` — Android application source
- `app/src/main/java/` — Kotlin application code
- `app/schemas/` — Room database schemas
- `PRD.md` — product requirements and feature specification
- `.env.example` — example configuration keys

## Notes

This README documents the project based on the checked-in product specification and Android project configuration. Verify individual features in the app before relying on them in production.

screen shots for
