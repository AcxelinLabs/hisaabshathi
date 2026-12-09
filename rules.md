# HisaabSaathi — Project Rules (`rules.md`)

Authoritative engineering, UX, audio, multilingual, privacy, and release rules for anyone (human or AI agent) working on HisaabSaathi.

---

## 1. Who We Build For
- India's daily-wage and piece-rate workers (construction, brick kilns, loading, farms, domestic & gig work) using budget Android 10+ phones on prepaid data and patchy networks.
- Many users have low or partial literacy and record entries tired at the end of a shift.
- Every UI, voice, and copy decision is judged against them — never against a tech-savvy power user.

---

## 2. Audio, TTS & Microphone Lifecycle (Strict Non-Negotiable Rule)
- **Immediate audio & recording teardown:** Any active TTS playback, prerecorded audio prompt, or microphone recording **MUST stop immediately** whenever the user:
  1. Closes or dismisses any dialog, info panel, or modal (including tapping **OK**, **Cancel**, **Close**, or back-dismiss);
  2. Taps any action button on screen (tabs, edit, delete, share, filter, save, send, language switch, etc.);
  3. Switches screens or swipes left/right between screens;
  4. Leaves HisaabSaathi or switches to another app (`MainActivity.onPause()` / `vm.pauseAudio()` / `vm.wentAway()`).
- **Consistent Live Mic UI across every screen:**
  - Idle voice-prompt / "Say yes or no" mic button is an **amber/marigold round circle mic button** (`LiveMicButton`).
  - Active listening state is **always a pulsing red round circle mic button** across Onboarding, Home, and Review — never a rectangular pill on one screen and a circle on another.
- **Voice-first, typing-second:**
  - The app speaks first and listens right after; every extracted entry is read back aloud for spoken Yes/No confirmation (with touch buttons & typing always available as fallback).

---

## 3. Natural, Everyday Language (All 6 Languages)
- Every user-facing string MUST exist in all 6 languages: **Hindi (`hi`), Odia (`or`), Telugu (`te`), Kannada (`kn`), Tamil (`ta`), English (`en`)**.
- `:core:test` enforces zero missing keys (`Strings.missing` must be empty for every `Lang`).
- **Natural phrasing:**
  - Use warm, spoken, everyday phrasing (e.g. Hindi: *"माइक दबाइए और अपनी कमाई या खर्च बताइए"*, never stiff/robotic translations or `"काम"` when `"कमाई"` is meant).
  - **Do NOT force "today" / "आज का" into general recording prompts**, because workers frequently log yesterday's, day-before's, or specific past dates (e.g. *"5 December"*, *"3 days ago"*).

---

## 4. Dates, Spending, Generalised Sentences & Loans
- **Spoken calendar dates (`SpokenDate.kt`):** Always parse explicit dates (*"5 December"*, *"5 दिसंबर"*), weekdays (*"last Monday"*), ordinals, and relative days (*"3 days ago"*, *"परसों"*, *"निన్న"*), and strip claimed date tokens before number extraction so dates never turn into rupee amounts.
- **Calendar Date Picker:** Review and Ledger editing screens MUST use a full Material 3 `DatePickerDialog` (today or earlier) — never a 3-item Today/Yesterday/Day-before dropdown.
- **Generalised spending tracking:**
  - Support rich everyday Indian spending vocabulary across all 10 categories (`FOOD`, `TRAVEL`, `CLOTHES`, `BILLS`, `RENT`, `PHONE`, `HEALTH`, `HOME`, `FAMILY`, `TOOLS`) in all 6 languages + Romanized/Hinglish.
  - Handle natural sentence formation for **any unseen/arbitrary item** (e.g. *"paid 200 for mosquito net"*, *"wall clock cost 350"*, *"मैंने मच्छरदानी के लिए 250 दिए"*, *"గొడుగుకు 200 ఇచ్చాను"*, *"ಛತ್ರಿಗೆ 200 ಕೊಟ್ಟೆ"*, *"குடைக்கு 200 கொடுத்தேன்"*) as `EXPENSE` with a clean `item=` label — never misclassifying *"paid ... for <item>"* as `PAYMENT` (wages received).
- **First-class Personal & Friend Loans (`LOAN_TAKEN`, `LOAN_GIVEN`):**
  - Employer advances (`EntryType.ADVANCE`) reduce employer `duePaise`.
  - Personal/friend/bank loans taken (`EntryType.LOAN_TAKEN`) and loans given/lent to friends (`EntryType.LOAN_GIVEN`) **MUST NOT distort employer wage dues (`duePaise`)**, while accurately updating cash in hand (`inHandPaise = advance + paid + loanTaken - expense - loanGiven`).
  - Extract the friend/person's name (`Contractors.extractLoanPerson`) and keep friends separate from **"Due by contractor"** in Summary and exports.
  - Loan repayments/EMIs remain `EntryType.EXPENSE` (`ExpenseCategory.LOAN`).

---

## 5. UI Simplicity, Theme & Responsiveness
- **Light Mode by default** with optional **Warm Forest Dark Mode** toggle in Settings; every card, dialog, photo viewer, and chip MUST use theme palette tokens (`Pal`) — never hardcoded light colors.
- **Streamlined Summary tab:** Show period totals, spending breakdown, contractor dues (when present), loans (when present), Read aloud, **Share slip (image)**, and **Export PDF / share**. Do NOT re-add **Set a goal** or **Evidence pack** sections unless explicitly requested.
- **Zero dead or unresponsive buttons:**
  - User-triggered network actions (**Send now**, **Delete what I shared**) MUST run directly in a foreground coroutine with a loading spinner, disabled state, and explicit success/error feedback — never fire-and-forget into OEM-deferred `WorkManager` with `ExistingWorkPolicy.REPLACE`.
  - Server token mismatches (`401`) on stored installs MUST auto-forget, re-register, and retry immediately in the same run.
  - Heavy exports (PDF, slip PNG, JSON backup) MUST run on `Dispatchers.IO` with a double-tap guard, and external `mailto:`/`https:` intents MUST fall back to clipboard copy + Toast if no handler app is installed.

---

## 6. Face Lock & Account Security
- When ANY user has enrolled their face (`person.face == true`), including on a **single-user phone**:
  1. The app **MUST** lock on cold launch AND re-lock whenever the user leaves the app (`onStop` → `onStart`), skipping re-lock ONLY for internal in-app camera/picker/share intents (`suppressRelockOnce()`).
  2. Face verification MUST require strict similarity (`Faces.SAME = 0.50f`, `Faces.MARGIN = 0.08f`) across **2 consecutive agreeing frames**.
  3. **Zero bypasses:** Face-protected accounts MUST NEVER be opened by tapping a picture/name, saying a name, tapping "Yes" on an "Are you X?" prompt, or pressing Android's Back button.
  4. The only fallback unlock for a face-protected account is the phone's real system credential (`KeyguardManager.createConfirmDeviceCredentialIntent` — PIN, pattern, password, or fingerprint).

- **Zero cross-script leaks on language switch:** Every user-visible item label, contractor/friend name, village/place name, TTS readback, WhatsApp slip PNG, and PDF row MUST render in the active language via `Strings.describe()`, `Strings.localizeItem()`, `Strings.localizeName()`, and `PlaceNames.joinPlace()` — never leaking stale script from an earlier language, and PDF expense rows MUST NOT duplicate item details.
- **Bills & OCR:** `PhotoKindDialog` MUST support both **Take a photo** (Camera) and **From gallery** (image picker with `suppressRelockOnce()`), and OCR (`Scanner` + `ReceiptReader`) MUST preserve spatial row alignment, prioritize Grand Total over Sub Total/GST/tax/metadata digits, and auto-detect merchant, category, date, and UPI screenshots.

---

## 7. Privacy & Security
- Ledger and profile stay encrypted on-device (SQLCipher + Android Keystore); setup answers (name, PIN, GPS lookup) stay on-device.
- Sensitive identifiers (phone, Aadhaar, bank/UPI handles, worker's own name) are never kept or uploaded in "Help improve" batches.
- Every "Help improve" batch is sealed to `hisaab.shareKey` (RSA-OAEP + AES-256-GCM) over HTTPS before leaving the phone.
- **Never** read, print, or commit private signing keys (`C:\keys\hisaab-model-key.pem`, `~/.android-keys/`).

---

## 8. Git, Testing & Release Hygiene
- Run `:core:test` (including 638-prompt `CorpusTest` and 6-language translation completeness checks) and `:app:testDebugUnitTest` before every release.
- Author commits as `QubitMan <lakshmimonish@acxelinquantum.com>` with **no co-author lines**.
- Keep `docs/` paths strictly lowercase in the Git index on Windows (`git hash-object` + `git update-index` when adding new files under `docs/brand/`).
- Stop Gradle daemons (`.\gradlew.bat --stop`) after builds and keep `git status -s` completely clean.
