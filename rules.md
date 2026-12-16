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
  - **Mid-utterance TTS reliability (`Speech.kt`):** If offline voice synthesis fails on ANY sentence fragment (`i >= 0`, not only `i == 0`), immediately fall back to phone TTS for the remaining text, and merge short fragments (`< 28` chars like *"From Ramesh."*) with the previous sentence so speech never cuts off mid-prompt.
  - **Speaker button toggle:** Tapping the speaker icon stops active speech immediately if already talking; otherwise speaks the screen/item guide.
  - **One-entry guidance & spoken examples:** Home screen hints and spoken guides MUST tell workers to record **one entry at a time** and speak concrete single-entry examples aloud (*"Today I earned 600 rupees"*, *"Today I spent 30 rupees"*) — never display question hints like *"how much did I spend this week"* in the Home recording hint box.
  - **Follow-up context voice questions:** If a spoken expense lacks a destination/category (`OTHER` with blank detail), ask *"Where did you spend ₹X?"* once by voice; if a spoken earning lacks a source/person, ask *"Where did you earn ₹X from?"* once — always non-blocking if the worker stays silent or taps a button.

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
- **Calendar Date Picker & Voice Readout on Home and Ledger:**
  - Both **Home** and **Ledger** MUST allow selecting any calendar date (today or earlier) via a full Material 3 `DatePickerDialog` (plus `◀` / `▶` on Home).
  - Selecting a date immediately displays that date's exact totals (Earned, Received, Advance, Spent, Balance) AND **automatically speaks that date's summary aloud**.
  - Support spoken dates across all 6 languages including Indic digits (`०-९`, `୦-୯`, `౦-౯`, `೦-೯`, `௦-௯`), ordinals (e.g. Kannada `"4ನೇ ಡಿಸೆಂಬರ್"`, `"ಡಿಸೆಂಬರ್ 4ರಂದು"`, `"ಡಿಸೆಂಬರ್ ನಾಲ್ಕನೇ ತಾರೀಖು"`), and split digit+suffix tokens.
- **Accounting Formula (Strict Non-Negotiable Rule; `CLAUDE.md` is authoritative and has the worked examples: advances are wages paid early, `totalIncomePaise = maxOf(earned, paid + advance)`, "Still owed to you" per contractor, "Money in pocket" = cash held):**
  - Advances are wages paid early (never extra income, never an expense). "Balance" is now "Money in pocket"; the headline number on Talk, Hisaab and Ledger is **Cash in hand** (below).
  - **Cash in hand (every tab and period):** `cashInHandPaise = inHandPaise + salePaise - loanDuePaise`, where `salePaise` is
    `EntryType.SALE` (farm produce, grain, material) and `loanDuePaise` is the loan/udhar parts due by the end of the period and not yet
    repaid (`Loans.dues`). Always compute with `Ledger.totals(inPeriod, all, range)`; the one-argument `Ledger.totals` leaves loan dues at 0.
  - **Same colour per kind on Talk, Hisaab and Ledger** via `FinanceKind.tone` (never hand-pick a colour per screen), and every new kind of
    money line gets a label in `Strings.kindLabel`.
  - **Earned: was it paid?** asked after every spoken earning (`pay=FULL|PART|LATER`, `got=`, `payon=` in `Detail`). Full/part save the work + wage `PAYMENT` (`FollowUp.expand`); unpaid wages are owed, not cash in hand, and `WageDues.dues` lists those to collect (banner on Talk/Hisaab/Ledger, reminder notifications).
  - **Loan return plan** lives in `Detail` (`due=`, `plan=`, `inst=`); work shift in `Detail` (`slot=`, `from=`, `to=`, `work=`). No Room migration is needed.
  - **Golden tests:** `GoldenFinanceTest` reads `core/src/test/resources/golden/finance.json` and `followup.json`. Expected numbers are worked out
    by hand, never pasted from program output. Add a scenario there for every change to the cash-in-hand or loan-due rules.
  - **Personal / Friend Loans (`LOAN_TAKEN`, `LOAN_GIVEN`)** stay tracked separately from work/advance income and adjust cash in hand:
    - `inHandPaise = balancePaise + loanTakenPaise - loanGivenPaise`
  - Extract the friend/person's name (`Contractors.extractLoanPerson`) and keep friends separate from **"Due by contractor"** in Summary and exports.
  - Loan repayments/EMIs remain `EntryType.EXPENSE` (`ExpenseCategory.LOAN`).
- **Structured Database Columns (`entries` table, Room v5+):**
  - Every entry MUST store **`party`** (from whom earned / lender / borrower), **`reason`** (where spent / where earned from), and **`recordedTime`** (captured clock time or spoken work shift) in dedicated database columns alongside `createdAtMs` and `detail`, without altering `HashChain.canonical()`.
- **Visual Color & Celebration Rules:**
  - Use **Green (`Pal.leaf`)** for earnings, wages received, advances, and positive balance (`+ ₹...`).
  - Use **Red (`Pal.sindoor`)** for spending, loans given, and negative balance (`– ₹...`).
  - **Confetti celebration:** Show ONLY ONCE when saving an earning (`WORK` or `PAYMENT`) — NEVER on `EXPENSE`, `ADVANCE`, or `LOAN`, and consume/reset the trigger immediately after playing so navigating back to Home never replays it.
- **Daily Reminders (7:55 AM, 3 PM & 5:05 PM, shown only while unlocked; loan parts due > 0 listed):**
  - Schedule the daily 7:55 AM, 3 PM and 5:05 PM reminders (held until unlock if the phone is locked) with `AlarmManager.setAlarmClock` (fallback `setAndAllowWhileIdle`) + `WorkManager`, using a high-importance notification channel (`reminders_v2`) and distinct notification IDs, re-armed on every app startup (`HisaabApp.onCreate`) and requesting `POST_NOTIFICATIONS` on Android 13+ when toggled ON.

---

## 5. UI Simplicity, Theme & Responsiveness
- **Light Mode by default** with optional **Warm Forest Dark Mode** toggle in Settings; every card, dialog, photo viewer, and chip MUST use theme palette tokens (`Pal`) — never hardcoded light colors.
- **Streamlined Summary tab:** Show period totals, spending breakdown, contractor dues (when present), loans (when present), Read aloud, **Share slip (image)**, and **Export PDF / share**. Do NOT re-add **Set a goal** or **Evidence pack** sections unless explicitly requested.
- **Zero dead or unresponsive buttons:**
  - User-triggered network actions (**Send now**) MUST run directly in a foreground coroutine with a loading spinner, disabled state, and explicit success/error feedback — never fire-and-forget into OEM-deferred `WorkManager` with `ExistingWorkPolicy.REPLACE`.
  - **Clear waiting recordings (`deleteShared`):** MUST clear ONLY local pending recordings stored on the phone (`app.samples.clear()`). It MUST NEVER trigger remote deletion of already-uploaded training files in Hugging Face / cloud storage.
  - **Background audio uploads:** Run automatically every **3 hours** on Wi-Fi (`Sharing.schedule` with `ExistingPeriodicWorkPolicy.UPDATE`), in addition to the manual **Send now** button.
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
- **Bills & OCR:** `PhotoKindDialog` MUST support both **Take a photo** (Camera) and **From gallery** (image picker with `suppressRelockOnce()`). `Scanner` MUST auto-correct rotated/upside-down photos using ML Kit line angles and preserve spatial row alignment. `ReceiptReader` MUST prioritize Grand Total over Sub Total/GST/tax/metadata digits and strictly reject gibberish/noise lines as merchant names. **ReviewScreen MUST NEVER dump raw OCR text on screen for `photo:*` entries** — show only a clean photo label plus the extracted total, category, valid merchant, and date, and read them out slowly.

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

---

## 9. Release Signing, Store Delivery & Promo Rules (added with 0.9.43)
- **Two signing identities exist. Never mix them up:**
  - Sideload **APK** (Hugging Face `HisaabSaathi.apk`): signed with the original release key, certificate SHA-256 starts `CF:32:76:E6`, kept in `~/.android-keys/hisaabsaathi-release.jks` + `.properties`. Phones that installed a published APK only accept updates signed with this same key.
  - Play **AAB** (`HisaabSaathi.aab` on HF, Play Console upload): signed with the key in `C:\keys\hisaabsaathi-release.jks` (properties `C:\keys\play-upload.properties`), certificate SHA-256 starts `4E:F1:C2:5B`. Play accepted this as the upload key for 0.9.43.
  - Pick the key with `-Phisaab.signing=<properties file>` (default is the `~/.android-keys` one). Always check the result with `apksigner verify --print-certs` (APK) or `keytool -printcert -jarfile app.aab` (AAB) before uploading.
  - **Never print, paste, copy or commit** a `.jks`, a `.properties` file's contents, a password, or `C:\keys\hisaab-model-key.pem`.
- **Per-ABI APKs vs one bundle:** `:app:assembleRelease` produces split APKs (`app-arm64-v8a-release.apk` is the one to publish); `:app:bundleRelease` disables the splits and produces the universal bundle for Play. Build them as two separate Gradle invocations.
- **Hugging Face upload rule:** print the APK's SHA-256 and compare it with the checksum the maintainer gives for that build before uploading; stop if it differs. Upload as `HisaabSaathi.apk` / `HisaabSaathi.aab`, then confirm `X-Linked-Size` and `X-Linked-ETag` with `curl -sIL .../resolve/main/<file>` and report the commit URL, size and SHA-256. Workers' recordings must NEVER be uploaded to Hugging Face (they stay in Azure, India).
- **Play Console rules:**
  - Never accept terms, publish, or send for review without the maintainer's explicit go-ahead.
  - The store listing contact website must be `https://acxelinlabs.com` (type the full `https://` URL; the field otherwise re-saves as `http://`). Contact email for the store is `info@acxelinlabs.com`.
  - Release notes are accepted for `en-US`, `hi-IN`, `ta-IN`, `te-IN`, `kn-IN`; Play has no Odia release-notes language.
  - Play's Data safety answers must keep matching the app: voice recordings collected (optional for users, "Help improve" default on), app interactions and user-generated content, a device ID; encrypted in transit; no account; data-deletion link in `docs/privacy-policy.md`.
  - Foreground-service declaration: the voice-pack download runs as a `dataSync` foreground service (Network processing → other, uploading or downloading). The demo video is an unlisted YouTube link; the recording lives in `playstore-assets/fgs-declaration/`.
- **Promo videos:** one film per language (`hi or te kn ta en`), the app's own screens captured by `PromoScreensTest`, the real Acxelin Labs logo, the word is spelled **"khatha"** (never "khata") in English text and narration, narrator speed 0.85. No worker data, no real names or numbers appear on screen; the other apps' private notifications are cut or blurred in any phone recording.
- **Windows build hygiene:** OneDrive locks Gradle build folders (`AccessDeniedException`). Keep the repo outside OneDrive (now `C:\Projects\HisaabSaathi\`) or run Gradle with `--init-script` that sets `layout.buildDirectory` to a folder outside OneDrive. `FaceAndPeopleFlowTest` and `SharingTest` time out on a busy machine; rerun them alone before treating a failure as real.
