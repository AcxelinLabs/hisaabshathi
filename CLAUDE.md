# HisaabSaathi: rules for anyone working on it

## Who it is for

India's daily-wage and piece-rate workers: construction, brick kilns, loading, farms, domestic
work. Many read little or not at all. They have cheap Android phones, prepaid data and patchy
networks, and they are tired at the end of a shift. Every decision is checked against them, not
against a typical app user.

## Voice is the main way the app and the worker talk

Typing is always secondary.

- **The app speaks first and then listens.** Every question it asks (setup, confirmations) is
  said aloud, and the app listens for the answer straight after.
- **Everything the app understood is read back.** It is confirmed by saying "yes" or "no".
- **The mic is the biggest control on a screen where the worker gives input.** Typing is a
  smaller fallback below it, never the only way and never the first.
- **Design a new feature's spoken flow first.** Then add the screen and, last, the typing path.
- **Answers are short and spoken in the worker's language,** with numbers said the way people
  say them.

## Keep it simple

- One main action per screen, few words, and pictures and colours that mean the same everywhere.
- **Colour coding everywhere:** **Green** for earnings, wages received, advances, and positive balance (`+ ₹...`); **Red** for expenses, loans given, and negative balance (`– ₹...`).
- **One-entry guidance spoken aloud:** Home screen hints and spoken guides must instruct workers to record one entry at a time and speak simple single-entry examples (*"Today I earned 600 rupees"*, *"Today I spent 30 rupees"*), because many users cannot read text hints.
- **Celebration rules:** Confetti plays **only once** when saving an earning (`WORK` or `PAYMENT`) — never on expenses, and never replayed when returning to Home.
- **Date selection on Home and Ledger:** Workers must be able to pick any date on both Home and Ledger, immediately see that date's exact earned, received, advance and spent totals (the balance is shown on Ledger and the Hisaab tab, not on Home), and **hear that date's summary spoken aloud automatically**.
- **Follow-up context & structured database fields:** When a spoken expense has no destination/category, ask *"Where did you spend ₹X?"*; when a spoken earning has no source/person, ask *"Where did you earn ₹X from?"* (never blocking on silence). Store **`party`** (from whom earned / lender / borrower), **`reason`** (where spent / where earned from), and **`recordedTime`** (time or shift) in separate database columns alongside `createdAtMs`.
- **Bill photos & OCR:** Never dump raw OCR text or noisy itemised supermarket lines onto the Review screen for photo bills. Auto-correct rotated bills, reject OCR gibberish as merchant names, and read out only the clean total, category, valid merchant, and date slowly.
- Defaults instead of questions: setup is language, name and PIN; everything else waits.
- No tables of figures for workers to read. If they need a fact, they ask and the app says it.

## Accounting rules (strict)

- **Advances taken are added to income** (never treated as an expense to deduct):
  `totalIncomePaise = maxOf(earnedPaise, paidPaise) + advancePaise`
- **Expenses are deducted from income** to compute Balance:
  `balancePaise = totalIncomePaise - expensePaise` (`duePaise = balancePaise`)
  Example: Earned ₹700, Spent ₹200 → Balance = ₹500. Earned ₹500, Advance ₹200, Spent ₹100 → Balance = ₹600.
- **Personal / friend loans** are tracked separately and adjust cash in hand:
  `inHandPaise = balancePaise + loanTakenPaise - loanGivenPaise`

## Speech & reminders reliability

- **Never cut off mid-sentence:** If offline TTS synthesis fails on any sentence fragment (`i >= 0`), fall back to phone TTS for all remaining text, and merge short fragments (`< 28` chars) so prompts like *"Loan taken 50 rupees. From Ramesh. Is this right?"* always speak in full.
- **Daily 3 PM & 9 PM reminders:** Schedule with `AlarmManager.setAlarmClock` + `WorkManager`, use a high-importance channel, re-arm on app launch, and request `POST_NOTIFICATIONS` on Android 13+ when enabled.

## Language

The worker's choice, used everywhere, in Hindi, Odia, Telugu, Kannada, Tamil and English. Every new
string needs all six. `core` tests fail on a missing translation.

## Privacy

- **"Help improve" is on by default (team decision, 0.9.12).** Voice clips of each interaction
  (silences cut out) and what the app understood go to the team's Azure account over Wi-Fi.
  The worker is told once, aloud and on a card on the first Home, and can turn it off there or in
  Settings at any time; turning it off deletes what is waiting. Nothing else leaves the phone.
- **Setup answers (name, PIN) are heard on the phone only,** never by an online recogniser.
- **The worker's name, and phone, Aadhaar, bank and UPI numbers or emails, are never kept or sent,**
  voice clip included. What workers share stays in the
  team's Azure account in India (`server/`).

## Working in this repo

- Android app: `android/` (`./gradlew test` before every commit; screenshots land in
  `android/app/build/screens/`). Upload service and pipeline: `server/`.
- Commits are authored as QubitMan, with no co-author lines.
