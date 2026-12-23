# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Students, freelancers and people dealing with paperwork who need to read, edit and send Word and PDF
documents from an Android phone, often without a computer at hand. Romanian and English speakers.
(Source: `ROADMAP.md`, phases C, D and F4.)

## Product Purpose

Documénté opens, edits and saves .docx files and annotates PDFs on the phone. Success: the document comes
out intact in Word, Google Docs and LibreOffice, and nobody ever loses work.

## Positioning

Free, no ads, no accounts, no analytics and no INTERNET permission: files never leave the phone.
Only edited paragraphs are rewritten; the rest of the document stays exactly as it was.

## Operating Context

One-handed phone use; files come from phone storage, WhatsApp, Gmail and Google Drive.
Planned launch: Google Play, after a closed test.

## Capabilities and Constraints

- Kotlin, Jetpack Compose, Material 3; minSdk 26, targetSdk 35.
- All visible text lives in `i18n/` (Romanian and English); nothing hardcoded.
- Every button explains itself on long press (`ui/Tip.kt`).
- New permissions need the owner's decision.
- Recent list holds at most 20 files.
- Undecided: the name "Documénté" is not yet cleared (ROADMAP Z2).

## Brand Commitments

Name Documénté; logo "D" on a blue-to-violet gradient with a yellow accent (`ui/Theme.kt`); Inter as UI font.
App colours come from the logo, not from the phone's wallpaper. Plain, friendly wording, no jargon.

## Evidence on Hand

No testimonials, user counts or press exist: do not invent any. Social accounts are not created yet.

## Product Principles

1. Never lose the user's work.
2. Fidelity: what you don't touch stays as it was.
3. Real privacy.
4. Simple for anyone.
5. Verifiable quality.

## Accessibility & Inclusion

Dark theme, enlarged system text, small phones, tablets, landscape and TalkBack are part of "done" (`ROADMAP.md`).
