# Release notes, versionCode 64 to 66 (versionName 0.9.45)

Feature-wise, for everything shipped since versionCode 64. Features that were later reworked are listed only in their final form.
Telugu, Kannada and Tamil (and the Odia app text) are drafts and need a native read before upload.

## Features

**Same money lines on Talk, Hisaab and Ledger**
- Same order, labels and colours on all three, every line shown even at ₹0: wages received, loan/udhar taken, advance, sale, expenses, loan given (only when there is one), loan/udhar to pay today, cash in hand last.
- One icon per kind of line, never shared. A day's work and its wage are one line; a paid workday is listed once. Cash in hand is shown on every tab.

**The app starts the conversation (voice first)**
- Home walks through the day's items one at a time, once a day, with a pause between items.
- Ledger and Hisaab ask "What do you want to know?" and say only the answer. The same big yellow mic is under all three pages.
- An empty Ledger says what to do and listens. The "Ask" and "Record first entry" buttons are gone; the mic does both.
- The mic turns red whenever the app is recording. The app stays silent while the mic is open, and each page's voice stops when you leave it.

**Check my day (Talk button)**
- Reads each line and asks yes or no, then wages to collect, sale money to collect and loan/udhar parts due today.
- Loan: "Did you pay it?" Yes lowers cash in hand. No asks when, and moves the part to that date.
- Wages and sales: "Did you get it?" Yes records the money today. No asks a new date.

**Wages: was it paid?**
- After every earning the app asks if it was received in hand or in bank: all, part or later, then who will pay the rest and when.
- Unpaid wages show as "Still owed" and as a red "collect wages" banner.

**Sales: money to collect**
- A sale paid now is saved at once. A sale not yet paid is saved as money to collect (not income, not cash) with who will pay and when. It shows as a red banner and in reminders.
- Collected sale money is counted on the day it is received.

**Reminders**
- Red banners for loans to pay, wages to collect and sale money to collect, each with a bell. Tap the bell to hear who to collect from and who to pay, and how much.
- The 7:55 AM, 3 PM and 5:05 PM notifications list the same dues.

**Correct a saved entry by voice**
- "Change the 30 rupee tea to 300", "it was 500 not 50". Works offline and looks at the last 7 days. It asks which one when two fit, reads "change A to B?" back and changes only after yes. It never deletes. If nothing is found it asks before adding a new entry.

**Review screen**
- A day's work and its wage show as one line, on screen and in the read-back.

**Setup and profile**
- Setup waits for the voice module download, says so, repeats the percentage every 30 seconds and asks the name only when it is ready.
- Profile photo: 3-2-1-0 countdown and click, shown for confirmation ("Is this picture okay?"), then used as the profile picture. Up to three tries.
- The Aadhaar scan is offered once, on the address question. "Done" is spoken before setup moves on, so voices no longer overlap.

## Google Play release notes (500 characters or fewer per language)

### en-US (484 characters)
```
What's new
• Talk, Hisaab and Ledger: same lines and colours, even at ₹0.
• Check my day: the app reads each line, asks yes or no, then wages and sale money to collect and loans to pay.
• Unpaid sales are kept as money to collect. Tap the bell to hear dues.
• Every page speaks first and answers by voice.
• Correct a saved entry by voice: "change the 30 rupee tea to 300".
• Profile photo: 3-2-1 countdown, then confirm.
• Fixes: mic turns red while recording, no overlapping voices.
```

### hi-IN (495 characters)
```
नया क्या है
• तीनों पन्नों में एक जैसी लाइनें और रंग, ₹0 पर भी।
• मेरा दिन जाँचो: ऐप हर लाइन पढ़कर हाँ या ना पूछता है, फिर मजदूरी और बिक्री के पैसे लेने हैं और कर्ज चुकाना है।
• न मिले पैसों की बिक्री "पैसे लेने हैं" में सेव होती है। घंटी दबाकर सुनिए: किससे लेना, किसे देना।
• हर पन्ना पहले खुद बोलता है और आवाज़ से जवाब देता है।
• सेव की गई एंट्री आवाज़ से सुधारें: "30 रुपये की चाय 300 कर दो"।
• प्रोफ़ाइल फ़ोटो: 3-2-1 गिनती और पुष्टि।
• सुधार: रिकॉर्डिंग में माइक लाल, आवाज़ें अब टकराती नहीं।
```

### ta-IN (479 characters)
```
புதியவை
• மூன்று பக்கங்களிலும் ஒரே வரிகள், நிறங்கள், ₹0 ஆனாலும்.
• என் நாளைச் சரிபார்: ஒவ்வொரு வரியையும் படித்து ஆம்/இல்லை கேட்கும்; பின் வசூலிக்க வேண்டிய கூலி, விற்பனைப் பணம், செலுத்த வேண்டிய கடன்.
• பணம் வராத விற்பனை "வசூலிக்க வேண்டியது" என சேமிக்கப்படும். மணியைத் தொட்டுக் கேளுங்கள்.
• ஒவ்வொரு பக்கமும் முதலில் பேசி, குரலில் பதில் தரும்.
• சேமித்த பதிவைக் குரலால் திருத்துங்கள்.
• சுயவிவரப் படம்: 3-2-1 எண்ணி உறுதி செய்யலாம்.
• மைக் பதிவின்போது சிவப்பாகும்; குரல்கள் கலக்காது.
```

### te-IN (486 characters)
```
కొత్తగా
• మాట్లాడు, హిసాబ్, లెడ్జర్ పేజీల్లో ఒకే విధమైన వరుసలు, రంగులు, ₹0 అయినా.
• నా రోజు చెక్: ప్రతి వరుస చదివి అవును/కాదు అడుగుతుంది; తర్వాత వసూలు చేయాల్సిన కూలి, అమ్మకం డబ్బు, చెల్లించాల్సిన అప్పు.
• డబ్బు రాని అమ్మకం "వసూలు చేయాలి"గా సేవ్ అవుతుంది. గంట నొక్కితే ఎవరి నుండి వసూలు చేయాలో వినిపిస్తుంది.
• ప్రతి పేజీ ముందు మాట్లాడి, గొంతుతో జవాబిస్తుంది.
• సేవ్ చేసిన ఎంట్రీని గొంతుతో సరిచేయండి.
• ప్రొఫైల్ ఫోటో: 3-2-1 లెక్కింపు, నిర్ధారణ.
• రికార్డింగ్‌లో మైక్ ఎరుపు; గొంతులు కలవవు.
```

### kn-IN (460 characters)
```
ಹೊಸದು
• ಮಾತು, ಹಿಸಾಬ್, ಲೆಡ್ಜರ್ ಪುಟಗಳಲ್ಲಿ ಒಂದೇ ರೀತಿಯ ಸಾಲುಗಳು, ಬಣ್ಣಗಳು, ₹0 ಆದರೂ.
• ನನ್ನ ದಿನ ಪರಿಶೀಲನೆ: ಪ್ರತಿ ಸಾಲು ಓದಿ ಹೌದು/ಇಲ್ಲ ಕೇಳುತ್ತದೆ; ನಂತರ ಪಡೆಯಬೇಕಾದ ಕೂಲಿ, ಮಾರಾಟದ ಹಣ, ಪಾವತಿಸಬೇಕಾದ ಸಾಲ.
• ಹಣ ಬಾರದ ಮಾರಾಟ "ಪಡೆಯಬೇಕು" ಎಂದು ಉಳಿಯುತ್ತದೆ. ಗಂಟೆ ಒತ್ತಿದರೆ ಯಾರಿಂದ ಪಡೆಯಬೇಕು ಎಂದು ಕೇಳಿಸುತ್ತದೆ.
• ಪ್ರತಿ ಪುಟ ಮೊದಲು ಮಾತನಾಡಿ ಧ್ವನಿಯಲ್ಲಿ ಉತ್ತರಿಸುತ್ತದೆ.
• ಉಳಿಸಿದ ನಮೂದನ್ನು ಧ್ವನಿಯಿಂದ ಸರಿಪಡಿಸಿ.
• ಪ್ರೊಫೈಲ್ ಫೋಟೋ: 3-2-1 ಎಣಿಕೆ, ದೃಢೀಕರಣ.
• ರೆಕಾರ್ಡಿಂಗ್‌ನಲ್ಲಿ ಮೈಕ್ ಕೆಂಪು; ಧ್ವನಿಗಳು ಬೆರೆಯುವುದಿಲ್ಲ.
```

Play has no Odia release-notes language.

## Sideload `release.json` notes (one string)
Use with `versionCode` 66 and `versionName` 0.9.45, then re-sign (see `docs/handoff/05-release-deploy-rollback.md`):

```
Same money lines on Talk, Hisaab and Ledger. Check my day reads each line and asks about wages and sale money to collect and loans to pay. Unpaid sales are kept as money to collect, with a bell that speaks the dues. Every page speaks first. Correct a saved entry by voice. Profile photo countdown and confirm. Mic turns red while recording.
```
