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
- **Date selection on Home and Ledger:** Workers must be able to pick any date on both Home and Ledger, immediately see that date's exact earned, received, advance and spent totals (cash in hand is shown on Talk, Ledger and the Hisaab tab), and **hear that date's summary spoken aloud automatically**.
- **Follow-up context & structured database fields:** When a spoken expense has no destination/category, ask *"Where did you spend ₹X?"*; when a spoken earning has no source/person, ask *"Where did you earn ₹X from?"* (never blocking on silence). Store **`party`** (from whom earned / lender / borrower), **`reason`** (where spent / where earned from), and **`recordedTime`** (time or shift) in separate database columns alongside `createdAtMs`.
- **Bill photos & OCR:** Never dump raw OCR text or noisy itemised supermarket lines onto the Review screen for photo bills. Auto-correct rotated bills, reject OCR gibberish as merchant names, and read out only the clean total, category, valid merchant, and date slowly.
- **Cash in hand (Talk, Hisaab and Ledger, every period: day, week, month, year)** is
  `cashInHandPaise = inHandPaise + salePaise - loanDuePaise`, i.e. (wages received + advances + loans/udhar taken
  + sales of produce, grain or material) - (all expenses + loan/udhar parts due), with unnamed work still counted as paid in hand
  and money lent out still counted as cash out. Computed by `Ledger.totals(inPeriod, all, range)`. It replaces "Money in pocket"
  as the headline number; "Still owed to you" stays on Hisaab.
- **Earned: received or still due?** After a spoken earning the app asks *"Did you receive the ₹X, or is it still due?"* (`Ask.WORK_PAID`, stored as `pay=RECEIVED|DUE` in `Detail`).
  Received saves the work plus a wage `PAYMENT` of the same amount, contractor and day (`FollowUp.expand`). Still due asks *"Who will pay you the ₹X?"* (`WORK_DUE_FROM`, sets `who=`).
  `pay=DUE` work with no name is owed (a synthetic unnamed-unpaid contractor), not cash in hand; a later unnamed wage received settles it. Silence leaves the entry as spoken.
- **Loans and udhar taken carry a return plan** in `Detail` (`due=` last date, `plan=` DAILY/WEEKLY/MONTHLY, `inst=` parts). Each part
  falls due on a date (`Loans.installments`); repayments saved as `EXPENSE` + `ExpenseCategory.LOAN` settle the oldest parts of that
  person first, unnamed repayments the oldest of anyone's (`Loans.dues`). Parts due today or overdue show as a red "pay today"
  banner on Talk, Hisaab and Ledger and are spoken in the day summary, and an 8 AM notification (`Reminders.LOAN_SLOT`, same AlarmManager + WorkManager
  scheme as the 3 PM and 9 PM reminders, once a day) lists them; it is silent when nothing is due or overdue.
- **One colour and label per kind of money line, on every tab** (`FinanceKind`/`FinanceSummary`): green for income, wages
  received, advances and sales; red for expenses, loans given and loan parts due; indigo for loans taken. Cash in hand is green, red below zero.
- **Follow-up questions** (`FollowUp`, at most 3 per entry, each asked once, never blocking, stop at the first silence): part of the day
  (morning, afternoon, evening, night, overtime) and from/to times for work; which work a wage was for; what and when for a sale of
  produce ("sold wheat for 5000"); who gave an advance or loan; when a loan comes back and daily/weekly/monthly in how many parts.
- Defaults instead of questions: setup is language, name and PIN; everything else waits.
- No tables of figures for workers to read. If they need a fact, they ask and the app says it.

## Accounting rules (strict)

- **Advances are wages paid early, not extra income** (and never an expense to deduct). They count
  as money received from the employer, alongside wages paid:
  `totalIncomePaise = maxOf(earnedPaise, paidPaise + advancePaise)`
- Let U be the entries with no contractor named (no `who=`).
- **Unnamed work with no unnamed advance** (e.g. *"Today I earned 600 rupees"*, *"earned 500 from
  selling vegetables"*) **counts as already paid in hand.**
- **Unnamed work when the period has an unnamed advance** (`U.advance > 0`) is for an employer who has
  not paid yet, so it behaves like one more contractor:
  `unnamedOwed = max(0, U.earned - U.paid - U.advance)`, added to the owed sum.
- Money received with no name beyond the unnamed work it pays for can settle named debts:
  `untaggedSurplusPaise = max(0, U.paid + U.advance - U.earned)`.
- **Still owed to you** is summed per named contractor, so one contractor paying ahead never cancels
  another's debt: `contractorDuePaise = earnedPaise - paidPaise - advancePaise` (per contractor;
  negative if they paid ahead) and
  `owedPaise = max(0, Σ over named contractors of max(0, contractorDuePaise) + unnamedOwed - untaggedSurplusPaise)`
  (`unnamedOwed` is 0 when `U.advance == 0`), computed in `Ledger.totals`. Shown in red on the Hisaab
  tab and spoken when > 0. "Mark paid" is offered only when a contractor's owed amount is > 0.
- **Money in pocket** (shown and spoken as *जेब में पैसे*) is cash actually held: all wages and
  advances received, plus unnamed work counted as paid in hand, minus spending:
  `balancePaise = paidPaise + advancePaise + (U.advance > 0 ? 0 : max(0, U.earned - U.paid - U.advance)) - expensePaise`
  (`duePaise = balancePaise`)
- Examples: Earned ₹600 (no contractor), Spent ₹90 → Still owed ₹0, Money in pocket ₹510.
  "Today 8 hours work, 120 pieces at 5 rupees, took 300 advance" (no contractor), Spent ₹90 →
  Still owed ₹300, Money in pocket ₹210.
  Mohan: Work ₹700 + Advance ₹300, nothing paid → Income ₹700, Still owed ₹400, Money in pocket ₹300.
  Mohan: Work ₹700 + Advance ₹300 + Paid ₹400 → Still owed ₹0, Money in pocket ₹700.
  Advance ₹200 only → Money in pocket ₹200.
  Earned ₹500 (no contractor) + Advance ₹200, Spent ₹100 → Income ₹500, Still owed ₹300, Money in pocket ₹100.
  Mohan: Work ₹600 + Advance ₹300, Spent ₹90 → Still owed ₹300, Money in pocket ₹210.
  A: Work ₹500, Paid ₹600; B: Work ₹400, nothing paid → Still owed ₹400 (not ₹300), Money in pocket ₹600.
  Raju: Work ₹500, plus "received ₹500" with no name → Still owed ₹0, Money in pocket ₹500.
- **Home "Income" line** stays `maxOf(earnedPaise, paidPaise)`; advances have their own line there,
  so they are never shown twice.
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
