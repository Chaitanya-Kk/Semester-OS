# Product brief and acceptance criteria

## Product intent

The app supports a student entering a new semester, with an editable SGPA goal and private previous academic record. Do not hard-code personal data, course names or credit counts; import actual syllabus and enter official credits in the app.

The app's job is not to replace studying or automatically give grades. It must convert academic material into an organized, reviewable knowledge system; remind the student to use active recall; keep a record of actual learning; make the grade trajectory visible; and facilitate off-device AI workflows when appropriate.

## Experience and screens

- **Today:** at-a-glance due-review count, current week study minutes and reviews, deadlines and completed tasks, quick log study, weekend drill. No fake data or gamified distractions.
- **Subjects:** editable title, credits, projected grade points; units/topics, coverage, class notes and question banks; manual or reviewed JSON topic proposals; individual document source and export. Never infer a syllabus topic without student confirmation.
- **Recall:** one question at a time, answer hidden by default, Again/Hard/Good/Easy, deterministic future due dates. Weekly drill includes prioritization of due and recently studied subjects, and weak areas. Non-due extra practice does not inflate intervals; failed practice can shorten the interval.
- **Tutor/External AI:** defaults to offline export mode; scoped contextual prompt and Markdown share/export; reviewed JSON import; optional cloud and local model settings only when configured. No AI requirement for success.
- **Progress:** credit-weighted projected SGPA, projected CGPA, remaining required average, study log and backup/export; user-editable target and baseline credits/points.

## Release A acceptance checks (first APK)

1. **A01 Build:** ordinary :app:assembleDebug builds without LiteRT-LM, model files, Hugging Face credentials, cloud keys or remote server. Confirm APK exists and opens.
2. **A02 Offline:** launch in airplane mode; all five screens load; no login/onboarding/download requirement. Core workflow functions offline.
3. **A03 Subject/data:** add/edit/delete one disposable subject, credit and topic. Add task and study session; complete task and toggle topic. Verify subject and activity totals. Force close and relaunch; verify saved data remains.
4. **A04 Conversion:** import a text PDF, scanned PDF, supported slide/office file and Markdown/TXT. Validate page/slide labels and extracted text; warnings must cover missing visual content and OCR errors. Import failures must not destroy existing notes. Export individual Markdown and open it externally.
5. **A05 Recall:** add manual card. Reveal only after attempt; rate it; verify exact due date and review history. If card not due, weekly drill can still practice it and does not inflate its scheduled interval. Verify queue completion. Use failed extra-practice case to confirm earlier review date.
6. **A06 External AI:** prepare and export a subject-grounded prompt offline; verify it contains targeted source excerpts and user question. Paste example JSON for topics/cards, preview, approve, and verify duplicates are skipped and malformed input is rejected. Confirm no model request is made by export.
7. **A07 Forecast:** enter test credits/grade points; compare against exact credit-weighted equation and partial-grade logic. Blank grades remain unplanned, not 0. Verify 9.50 target editable.
8. **A08 Backup:** export JSON, clear disposable test state only after explicit confirmation, restore and compare data; reject malformed/wrong-schema backup. API secrets and model weights not included. Avoid losing any real data.
9. **A09 Phone UX:** test system bars/insets, navigation, keyboard, landscape or supported orientation, long text and modal scroll, large fonts, and empty states. Functional labels only. Check usable Android 16 experience on device/emulator.
10. **A10 Delivery:** debug APK location, reproducible build script/wrapper, source diff, tests performed, observed failures and remaining risks. Core APK tested on connected Android device if installation is available. Do not promise model inference during Release A.

## Release B: academic workflow refinements before AI model selection

- Deadline/calendar view: exam dates, assignment dates, recurring tasks and user-controlled study blocks. Preserve timezone Asia/Kolkata and dates entered by student; no invented timetable.
- Android notification permission and local notifications: daily due-review reminder, configurable weekend drill, exam/task reminders. Preference editable; do not request notification permission before explaining why. Test notifications when app is closed and after reboot if supported. Keep background jobs deterministic, no LLM hot in background.
- Study log history, weekly/monthly summaries and revision by unit. Surface weak areas based on actual review ratings, overdue work, and coverage gaps. Distinguish "covered" from "mastered".
- Written-exam target: optional grade plan per subject, marks/components if real assessment scheme provided. Do not invent institutional grading cutoffs. Add optional timed, manually scored practice sessions (one question at a time, answer after attempt), using imported question bank text or reviewed cards.
- Preserve study-data schema or migrate with a versioned, reversible backup. Only use SQLite/Room migration if actual size/performance warrants it; verify data round trip first.

## Release C: AI optional enhancement

After Release A is built and verified, and app workflow is stable, follow MODEL_MANAGER_SPEC.md. The user will research/select models separately. Start with one compatible model and measure before choosing a permanent default. No model weights in source, APK or study-data backup.
