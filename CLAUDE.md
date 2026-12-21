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
- **Date selection on Home and Ledger:** Workers must be able to pick any date on both Home and Ledger, immediately see that date's exact earned, received, advance and spent totals (cash in hand is shown on Talk, Ledger and the Hisaab tab), and, on Ledger and Hisaab, **nothing is read out unasked**: picking a date or tapping "Ask" makes the app ask *"What do you want to know?"* and say only that answer (`AppViewModel.askWhatToKnow`), because workers cannot read the figures.
- **Follow-up context & structured database fields:** When a spoken expense has no destination/category, ask *"Where did you spend ₹X?"*; when a spoken earning has no source/person, ask *"Where did you earn ₹X from?"* (never blocking on silence). Store **`party`** (from whom earned / lender / borrower), **`reason`** (where spent / where earned from), and **`recordedTime`** (time or shift) in separate database columns alongside `createdAtMs`.
- **Bill photos & OCR:** Never dump raw OCR text or noisy itemised supermarket lines onto the Review screen for photo bills. Auto-correct rotated bills, reject OCR gibberish as merchant names, and read out only the clean total, category, valid merchant, and date slowly.
- **Cash in hand (Talk, Hisaab and Ledger, every period: day, week, month, year)** is
  `cashInHandPaise = inHandPaise + salePaise - loanDuePaise`, i.e. (wages received + advances + loans/udhar taken
  + sales of produce, grain or material) - (all expenses + loan/udhar parts due), with unnamed work still counted as paid in hand
  and money lent out still counted as cash out. Computed by `Ledger.totals(inPeriod, all, range)`. It replaces "Money in pocket"
  as the headline number; "Still owed to you" stays on Hisaab.
- **Loans and udhar taken carry a return plan** in `Detail` (`due=` last date, `plan=` DAILY/WEEKLY/MONTHLY, `inst=` parts). Each part
  falls due on a date (`Loans.installments`); repayments saved as `EXPENSE` + `ExpenseCategory.LOAN` settle the oldest parts of that
  person first, unnamed repayments the oldest of anyone's (`Loans.dues`). Parts due today or overdue show as a red "pay today"
  banner on Talk, Hisaab and Ledger and are spoken in the day summary, and the reminder notifications (7:55 AM, 3 PM, 5:05 PM) list them when the amount is above zero.
- **Same order on Talk, Hisaab and Ledger, every line shown even at ₹0:** wages received, loan/udhar taken, advance, sale, expenses, (loan given only when there is one), loan/udhar to pay today, (still owed on Talk when > 0), cash in hand last (`FinanceKind` order).
- **The app starts every conversation itself, because workers cannot read or press buttons** (`AppViewModel.autoOnPage`, after the page's own spoken guide): on Home it walks through the day's items one at a time, once a day, with a 1.5 s pause between items, never all at once; on Ledger and Hisaab it asks *"What do you want to know?"* and answers only that. The same big yellow mic (`PageMic`) is under Ledger and Hisaab as on Home: tap, speak, and the app answers about a day or a period (day, week, month, year, or a contractor), or sends an entry to Home to be recorded. On Home, picking a date also asks first.
- **One icon per kind of money line, never shared** (`financeIcon`, `ic_fin_*`): banknote for wages received, arrow in for loan taken, fast-forward for advance, basket for sale, cart for expenses, arrow out for loan given, calendar for loan due, hourglass for wages still owed, wallet for cash in hand.
- **No duplicate buttons for the mic:** Hisaab has no "Ask" button and Ledger has no "Record first entry" button; the big yellow mic (`PageMic`) does both. An empty Ledger says aloud what to do (`ledgerEmptySpoken`) and then listens. Every page has a spoken guide, and `core` tests check it in all six languages.
- **Tappable reminder bell:** every red banner (loan to pay, wages to collect, sale money to collect) has a bell; tapping it says one after another, with a pause, who to collect from and how much, and who to pay back and how much (`AppViewModel.speakReminders`), or that nothing is due. It saves nothing. Tapping the banner itself starts the yes/no check.
- **Review shows one line for work and its wage:** the wage received that pairs with the day's work just asked about is hidden from the Review screen and the read-back (`FinanceSummary.pairedDraftIndices`); both are still saved.
- **Spoken corrections of a saved line** (`Amend`, `AppViewModel.amendByVoice`, works offline, from any page's mic): "change the 30 rupee tea to 300", "it was 500 not 50". It looks only at the **last 7 days**, finds the line by old amount, item, person, kind of money and day said, asks "which one" when two fit, asks "say the right amount or name" when the new value was not said, reads "change A to B, is this right?" back and **changes only after yes** (`Ledger.replace`, hash chain re-sealed). A day's work and its paired wage change together. It **changes only; it never deletes**. When nothing fits it asks *"shall I add it as a new entry?"* and never adds on its own. "Change last entry to X" keeps its older quick path.
- **"Check my day" (Talk button, `AppViewModel.startDailyCheck`):** the app reads each line from the top and asks yes or no; "no" opens the normal add flow; silence stops it. It ends with each loan/udhar part due today: *"Did you pay it?"* Yes saves an `EXPENSE`+`LOAN` repayment to that person, so cash in hand goes down. No asks *"When will you pay? Today, or a date"*: a later date moves that part (`defer=orig-new` in `Detail`, `Loans.deferred`), today keeps it due today. Tapping the red loan banner starts just the loan step.
- **Profile picture is confirmed:** after the face is recognised the app counts 3, 2, 1, 0 (shown big and spoken), plays a shutter click, shows the picture and asks *"Is this picture okay?"*; yes or silence keeps it as that person's profile picture, no retakes (three tries) (`AppViewModel.capturePicture`). On Talk the mic turns red whenever the app is listening, including its on-screen yes/no questions.
- **First setup waits for the voice module:** if the speech pack is still downloading when the name question comes, the app says *"The voice module is being downloaded. It takes one to two minutes. Please wait."*, repeats the percentage every 30 seconds, stays quiet, and asks the question (and listens) only once the pack is ready.
- **No CI runs unless the owner starts it:** GitHub Actions workflows are `workflow_dispatch` only, and **Claude must never dispatch them** (no `gh api ... /dispatches`, no re-runs). Run `:core:test` locally; the owner builds and tests the app in Android Studio.
- **One "Wages received" line, no separate "earned" and "received":** a day's work and a wage paid are the same money, shown and recorded once (`FinanceKind.INCOME`, `max(earned, paid)`). **Talk shows every line at ₹0 on a new day** (wages received, advance, sale, loan taken, spent, loan due, cash in hand), loan given only once there is one.
- **One colour and label per kind of money line, on every tab** (`FinanceKind`/`FinanceSummary`): green for income, wages
  received, advances and sales; red for expenses, loans given and loan parts due; indigo for loans taken. Cash in hand is green, red below zero.
- **Earned: was it paid?** After every spoken earning the app asks *"Did you get the ₹X? All of it, part of it, or later?"* (`Ask.WORK_PAID`, `pay=FULL|PART|LATER`).
  Full: saved as the work plus a wage `PAYMENT` of the same amount, contractor and day (`FollowUp.expand`). Part: asks how much (`got=`), then who will pay the rest and when
  (`payon=`); saves the work plus the part received. Later: asks who and when. No date said means the day after the work. Unpaid wages (`pay=PART|LATER`) are owed, not cash in hand,
  even with no employer named (one unnamed employer, `Ledger.totals`); Talk shows a red "Still owed" line (`FinanceKind.WAGE_DUE`) when there is any, so "Wages received" and cash in hand are explained; a later unnamed wage received settles the oldest first (`WageDues.dues`). Wages due today or overdue show as a red
  "collect wages" banner on Talk, Hisaab and Ledger and are listed in the reminder notifications.
- **A sale not yet paid is saved as money to collect, not as income** (`Ask.SALE_RECEIVED`, then who will pay and when; no date said means the day after): a SALE with `pay=LATER`, `who=` buyer and `payon=` day, kept out of sales, cash in hand and income (`Ledger.totals`) until collected. It shows as a red "Sale money to collect" banner on Talk, Hisaab and Ledger (`SaleDues`), is listed in the reminder notifications, and Check my day asks *"Did you get it?"*: yes saves a SALE with `settles=<id>` today (counted then; the unpaid line is then listed once, as the collection), no asks a new date. A sale received now (in hand or in bank) is saved at once.
- **No duplicate lines:** a day's work that was asked about is saved as work plus a wage received, but listed once on Hisaab and Ledger (`FinanceSummary.displayEntries`); totals still use every entry.
- **"Check my day" also asks about wages still to collect** (got it: saved as wages received; not yet: new date).
- **Follow-up questions** (`FollowUp`, at most 4 per entry, each asked once, never blocking, stop at the first silence): was the wage paid, how much, who owes the rest and when (asked first); part of the day
  (morning, afternoon, evening, night, overtime) and from/to times for work; which work a wage was for; what and when for a sale of
  produce ("sold wheat for 5000"); who gave an advance or loan, who paid a wage received, who a loan was lent to, who a repayment went to; when a loan comes back and daily/weekly/monthly in how many parts.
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
- **The app never speaks while the mic is open, and the mic button silences it at once.** Tapping any mic stops the voice, the recorded guides and the language menu, and until the mic closes nothing can speak or play (`Speaker.micOpen`, `AppViewModel.openMic`/`closeMic`), on every screen including setup. A late reply or a guide that is triggered meanwhile stays silent.
- **Audio belongs to its page.** Leaving a page stops its voice, and anything said late by work that began on a page already left (a face being saved, a download finishing, a question not yet started) is dropped (`AppViewModel.screenEpoch`, cancelled callers never start speaking). The Aadhaar scan is offered once, on the address question, not on the name page.
- **Daily 7:55 AM, 3 PM & 5:05 PM reminders** (record your entries, plus loan parts due > 0). They show only while the phone is unlocked: if it is locked at the time, the reminder is held and shown at the next unlock (within 3 hours, `ACTION_USER_PRESENT`). Schedule: Schedule with `AlarmManager.setAlarmClock` + `WorkManager`, use a high-importance channel, re-arm on app launch, and request `POST_NOTIFICATIONS` on Android 13+ when enabled.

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
- The Kotlin package is `com.acxelinlabs.hisaabsaathi` everywhere (matches the Play application id); never use `com.acxelin.`.
- Commits are authored as Ranjan only, with no co-author or Claude lines (no Claude attribution, no session links).
