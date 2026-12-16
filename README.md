<p align="center">
  <img src="docs/brand/banner.png" alt="HisaabSaathi (हिसाब साथी): a wage ledger you speak to, for India's daily-wage workers. Hindi, Odia, Telugu, Kannada, Tamil, English." width="880">
</p>

<p align="center">
  <a href="https://huggingface.co/AcxelinLabs/hisaabsaathi-model/resolve/main/HisaabSaathi.apk"><img src="docs/brand/download-v0.9.42.png" alt="Download HisaabSaathi: v0.9.42, Android 10+" height="90"></a>
</p>

> **Updating from v0.9.40 or older?** Starting with v0.9.41, the app uses Google Play's package ID (`com.acxelinlabs.hisaabsaathi`).
> If you have an older sideloaded build, first go to Settings → Backup, tap **Save a copy** and keep the file. Then
> uninstall the old app, install v0.9.41, and tap **Restore from a copy**. Without the copy,
> uninstalling deletes the records.

<p align="center">
  <img src="docs/brand/facts.png" alt="Voice first, no typing · Works offline · Private, stays on the phone · Proof of unpaid wages · Minimum-wage check · 6 Indian languages" width="644">
</p>

A worker taps one button and says what happened, for example *"Today I worked 8 hours,
120 pieces at 5 rupees each, took 300 rupees advance"*, *"Morning tea 20, lunch 80, bought shirt 400"*, or *"Today half day"*. HisaabSaathi writes it down, reads it
back, and saves it once they confirm. They can also share a PhonePe / GPay / Paytm screenshot straight into the app, or ask *"How much did I earn this week?"*, *"How
much does the contractor still owe me?"*, or *"What is my spending on clothes?"* and hear the answer. They don't need to read or type.

It works entirely on the phone, with no internet after a one-time download. Nothing leaves the
phone unless the worker chooses: by sharing a report, or by leaving "Help improve" on (see [Privacy Policy](docs/privacy-policy.md)).

<p align="center">
  <img src="docs/screens/app-overview.png" alt="HisaabSaathi: home, confirm, spoken answer, ledger, summary, photos and papers" width="640">
</p>

It needs Android 10 or newer. Setup asks for your language, name, an optional face check, and an
optional address or PIN code. Every setup screen has a mic button, asks its question aloud,
confirms what it heard by voice, and advances on "yes" (with typing and buttons as fallback). The
speech pack for your chosen language downloads right away on any internet connection; the extra
reply voice and smart model download automatically on Wi-Fi (or on mobile data if you choose).

## Developers: first run

New to the code? Start with the handoff pack in [`docs/handoff/`](docs/handoff/README.md): requirements, architecture,
setup, testing, release and rollback, operations, account owners and open issues. Then read `CLAUDE.md`.

| | |
|---|---|
| Package ID | `com.acxelinlabs.hisaabsaathi` (minSdk 29, targetSdk 36) |
| Tools | JDK 21, Android SDK Platform 36, Gradle 8.14.3 (wrapper), AGP 8.13.2, Kotlin 2.4.21 |
| Models | [hisaabsaathi-model](https://huggingface.co/AcxelinLabs/hisaabsaathi-model), [hisaab-pilot-model](https://huggingface.co/AcxelinLabs/hisaab-pilot-model) |
| Promo media | [HisaabSaathi-YT (Google Drive)](https://drive.google.com/drive/folders/1oKYsjCxFjgzt6295JSZ8JKccQ2_UoMJz) |

```powershell
git clone https://github.com/AcxelinLabs/hisaabshathi.git
cd hisaabshathi\android
$env:ANDROID_HOME = 'C:\Android\sdk'        # or sdk.dir in android\local.properties
.\gradlew.bat test                           # core + app unit, integration and Compose UI tests
.\gradlew.bat :app:assembleDebug             # debug APKs in app\build\outputs\apk\debug\
.\gradlew.bat :app:installDebug              # install on a connected phone
```

Release builds need a signing file kept **outside** the repo (see
[`docs/handoff/03-local-setup.md`](docs/handoff/03-local-setup.md) and
[`05-release-deploy-rollback.md`](docs/handoff/05-release-deploy-rollback.md)). Keys, passwords and tokens are never
committed. They live in the company vault.

## What it does

- **Record by voice:**
  - work: hours, pieces and rate;
  - advances, wages received, and spending by category (food, travel, rent, phone, health,
    sent home);
  - optional contractor, *thekedar / mestri* or site name (e.g. *"Raju contractor gave 500 advance"*),
    saved on the line so you can later ask *"How much does Raju owe me?"* across scripts;
  - if something is missing (the rate per piece, the amount), the app asks for it and listens;
  - a confirmation card read aloud; the app then listens for "yes" or "no", so the worker never
    has to touch the screen. Nothing is saved before a yes;
  - a short sound when the app starts listening, and another when it has heard.
- **Ask by voice:** what was earned, taken as advance, spent, or is still owed (overall or per
  contractor), for today, yesterday, this or last week, this or last month, or this year. Also
  the government minimum wage for their state. Local words and mixed English work: *dihadi,
  peshgi, hajira, dadan, mestri, "is week ka total"*.
- **Go anywhere by voice:** *"open the ledger"*, *"today's summary"*, *"add income"*,
  *"settings"*, *"take a photo of the bill"*, or *"undo"* (remove or restore the last entry), in
  all six languages. Every screen has a mic.
- **Ask about the app:** *"How do I change the language?"* is explained, then the app offers to
  open it. If the app can't do something (UPI payments, jobs, loans), or didn't understand, it
  says so politely and asks: *"Would you like to add hisaab, add income, see your ledger, or
  hear today's summary?"* One word is enough to answer.
- **Several people on one phone:** each person has their own ledger, details and language. When
  the app opens it asks who is using it: it can recognise their face, or they say their name or
  tap their picture. See [face recognition](#face-recognition) below.
- **Ledger by day:** daily totals; tap to change a line; undo a delete.
- **Summaries and a savings goal**, on screen and read aloud.
- **Minimum wage, by voice:** ask *"What is the minimum wage?"* and hear your state's official
  daily rate. Ten states so far, each figure with its government notice
  ([open dataset](data/minimum-wages/README.md)).
- **Photos of papers:** bills, advance slips, loan papers and salary slips become a line to
  confirm, with the amount read on the phone. Bank statements and other papers are kept as they
  are. All of them are in one place in the ledger.
- **Proof:**
  - a WhatsApp-ready **parchi slip (PNG image)** and a **PDF report** (with bundled Anek fonts
    for all six scripts) to share or print;
  - an **evidence pack**: every record and photo, with a check showing nothing was changed
    afterwards, for a contractor, labour office, union or NGO when wages are disputed.
- **Reminders** at 7:55 AM, 3 PM and 5:05 PM (only when the phone is unlocked) (scheduled via AlarmManager + WorkManager so they stay reliable
  across Doze and OEM battery savers): tapping one opens the app already listening. Also **backup
  and restore** and a weekly Wi-Fi check for signed app updates.

<p align="center">
  <img src="docs/screens/six-languages.png" alt="Home screen in Odia, Telugu, Kannada, Tamil and English" width="880">
</p>

## Private by design

- Records are **encrypted on the phone** (SQLCipher, key held by the Android Keystore) and
  never go to a server or a cloud backup.
- Speech recognition, understanding and the reply voices all run **on the phone**.
- There are no accounts, no ads and no tracking. Only the worker sees their records.
- **Face recognition is asked once and is off unless they say yes.** It keeps 128 numbers
  describing the face, encrypted on the phone; no photo is kept and nothing is sent. They can
  delete it any time from their profile.
- **Help improve HisaabSaathi is on by default.** The first time Home opens, the app says so aloud
  and on a card: what is sent, what never is, and how to turn it off ("Turn off" sits beside "OK",
  and the switch is in Settings). While it is on, two things are sent to the team over Wi-Fi:
  - each time they speak or type to the app, their voice clip (recording stops after 3 seconds
    of silence, and silences are cut out before sending), what the app heard, and what it
    understood and answered;
  - once a week, counts: how many entries were saved and how often the app got one wrong.
    These are numbers only.
- **What protects what they share:**
  - nothing carries their name or phone number: anything that contains their name, a phone,
    Aadhaar or bank number, a UPI id or an email is never kept, voice clip included, and setup
    answers are never recorded;
  - each upload is encrypted on the phone, so only the team's training pipeline can open it;
  - it stays in the team's Azure account in India, from upload to training;
  - they can turn it off in Settings, which deletes what is still waiting, or have everything
    already sent deleted;
  - if the question changes what is sent, they are asked again.

  The upload service and pipeline are in [`server/`](server/README.md).

## How it understands

1. **Speech to text, on the phone:** AI4Bharat IndicConformer for the five Indian languages
   and NVIDIA Parakeet for English, run with sherpa-onnx.
2. **Rules first:** a grammar for numbers and ledger words in all six languages, including
   numbers said in English inside Indian sentences and common mishearings. All arithmetic is
   plain code.
3. **A small on-device language model**, Qwen3-0.6B fine-tuned for this app, runs only when
   the rules are unsure. It labels the numbers that were said, or names the period of a
   question. It never invents an amount: an answer that doesn't match the spoken numbers is
   discarded.
4. **Replies are spoken** in a woman's voice, politely, with Indic Tiny TTS voices. English has
   an optional Indian English voice (about 91 MB, one tap in Settings); without it, the phone's
   own voice is used, a female one where the phone has it.

## Face recognition

When a person is added, the app asks once whether to remember their face. Yes and No are the
same size, and nothing is chosen in advance. If they say yes, the app downloads a 10 MB face
model and looks through the front camera. It works offline.

- **How:** Google ML Kit finds the face and its eyes, nose and mouth on the phone. OpenCV Zoo's
  SFace model turns the face into 128 numbers, which are compared with those saved for each
  person.
- **Its limits:** this picks the right ledger. It is not a lock. A sibling who looks alike, poor
  light, or a photo or video of the person can open their ledger, and anyone can say another
  person's name. When the app is unsure, it asks *"Is it you, …?"*.

## For partners and builders

- **Unions, NGOs and labour offices:** a simple monthly log of wage disputes where HisaabSaathi
  records were used, with no names: [`docs/partners/dispute-log.md`](docs/partners/dispute-log.md).
- **Monthly updates:** what changed, how the app is used, and what we learned:
  [`docs/updates/`](docs/updates/README.md).
- **Designing for people who read little:** what building this taught us:
  [`docs/design/low-literacy-guide.md`](docs/design/low-literacy-guide.md).
- **Minimum wages:** [`data/minimum-wages/`](data/minimum-wages/README.md).

## Credits and licences

| Part | By | Licence |
|---|---|---|
| IndicConformer speech models | AI4Bharat | MIT |
| Parakeet TDT-CTC 110M | NVIDIA | CC-BY-4.0 |
| Qwen3-0.6B (base of the fine-tuned model) | Alibaba Cloud Qwen team | Apache-2.0 |
| Indic Tiny TTS voices | Sulabh Katiyar, on AI4Bharat Rasa | CC-BY-4.0 |
| Indic Tiny TTS Indian English voice | Sulabh Katiyar, on IISc's LIMMITS 2024 / SYSPIN corpus | CC-BY-4.0 |
| Vocos vocoder | Charactr | MIT |
| Silero VAD | Silero | MIT |
| sherpa-onnx | k2-fsa | Apache-2.0 |
| ONNX Runtime (Android) | Microsoft | MIT |
| LiteRT-LM | Google | Apache-2.0 |
| ML Kit text recognition, face detection and barcode scanning | Google | ML Kit terms |
| SFace face recognition (8-bit) | OpenCV Zoo, Yaoyao Zhong | Apache-2.0 |
| Anek fonts | Ek Type | OFL |
| PIN code directory | India Post (data.gov.in) | Government Open Data Licence – India |

The app's code is released under the [Apache License 2.0](LICENSE). The models and data above
keep their own licences. The minimum-wage dataset is CC-BY-4.0.

The fine-tuned model and the English speech model are published at
[huggingface.co/AcxelinLabs/hisaabsaathi-model](https://huggingface.co/AcxelinLabs/hisaabsaathi-model).
<p align="center"><b>HisaabSaathi</b> is built by <b>Acxelin Labs</b>.</p>
