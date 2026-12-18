# Future: voice feedback to the developer ("Help")

Status: **planned, not started. Target: 2 to 3 months out (about Feb to Mar 2027).** Designed and agreed in Dec 2026.

## What the worker experiences
- No Help button. The worker uses the same mic on every page, in their own language.
- The app tells feedback from an entry, an expense or a question (rules first, golden tests in all six languages; an amount with an entry word is always an entry; "feedback" or "help" said first always means feedback; unsure: ask once "tell the developer, or record an entry?").
- It reads the feedback back: "You want to tell the developer: ... Is this right?" Yes sends it. No: say it again once, then stop. Silence sends nothing.
- It then says: "Your feedback is sent to the developer to fix any issue. Until then, please talk slowly, near the phone, one thing at a time, with the amount, date and so on." (all six languages; Te, Kn, Ta need native review).

## Decisions already made
- Text heard, in the worker's own language (no translation on the phone), plus app version, app language, device model, time. The voice clip goes too, with consent said aloud once on first use.
- Personal details (phone, Aadhaar, bank, UPI numbers, emails) are removed from the text; the worker's name is never sent.
- Offline: kept on the phone and sent when the network returns; the worker still hears the confirmation.
- One-way only (no reply to the worker). At most 5 messages a day per phone.
- Sent to the upload service in `server/` (Azure, India), never directly from the phone. No `SEND_SMS` permission (Play policy).
- Delivery channel: **WhatsApp** (Business Cloud API) from the server. India phones go to +91 97399 63333, USA phones to +1 925 319 8039 (region from SIM country, then locale).

## Needed from the team before starting
1. A Meta Business account with WhatsApp Cloud API and its own number.
2. Confirmation that both destination numbers use WhatsApp (otherwise SMS for that one).
3. An approved message template, for example "HisaabSaathi feedback ({{language}}, v{{version}}): {{text}}".
4. The access token stored as a server setting only (never in the app, repo or chat).

## Build order when it starts
1. Detector in `core` with golden tests (six languages).
2. Spoken flow, daily limit, redaction, offline queue.
3. Server endpoint with the WhatsApp sender off until the token exists.
