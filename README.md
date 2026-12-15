<p align="center">
  <img src="app/src/main/res/drawable/tavi4.png" width="108" alt="Tavi waving">
</p>
<h1 align="center">Meet Tavi</h1>
<p align="center"><strong>Turn a photo, a spoken request or a few rough words into a draft you can use.</strong></p>
<p align="center"><a href="#install-on-android">Install on Android</a> · <a href="docs/UI.md">See the app</a> · <a href="plan.md">Product plan</a></p>

> **Set up the models before using Tavi’s AI features.** The APK does not bundle the model files. After installing the APK, use [Model Setup in the app](#install-on-android). No USB debugging or computer is needed.

The meeting time is in a photo. The team is waiting in WhatsApp. You’re still switching between the two to check the room number.

Tap Tavi’s floating companion, choose the photo and ask for a short reminder. Check the draft, change a word and open it in WhatsApp. You decide when to send.

<p align="center">
  <img src="docs/screens/start.png" width="30%" alt="Tavi home with actions for rewriting and scanning">
  <img src="docs/screens/customer.png" width="30%" alt="A WhatsApp draft that leaves the job number and serial out of a customer update">
  <img src="docs/screens/insights.png" width="30%" alt="Insights with links to the source of each sample record">
</p>

## Your phone does the work

**Start anywhere.** Share an image, select text or tap the orb to dictate. Tavi reads only what you give it.

**Check the details.** Tavi checks numbers, dates and IDs against attached text. It can flag a changed price before you copy a reply. Always review the meaning.

**Work offline.** Qwen 3.5 4B handles text and tool selection. Whisper Small transcribes speech. OCR and object detection run separately on the device. Inference runs offline once the models are installed. Gmail, WhatsApp and Calendar handle their own connections when you open a draft.

**Teach Tavi your style.** Edit a rewrite, then choose **Remember this correction**. Tavi can use that example in your next rewrite. Clear it in **Reset preferences**.

## Try it without an account

Open **Try sample tasks**. Find Joan’s school supply list and review the $47.80 total. Take over a race form and switch from 10 km to 5 km. Move a delayed trip from September 17 to 19.

<p align="center">
  <img src="docs/screens/checkout.png" width="30%" alt="Three school supplies with Cancel and Save order controls">
  <img src="docs/screens/edited.png" width="30%" alt="Autumn Trail entry with 5 km selected">
  <img src="docs/screens/updated.png" width="30%" alt="September calendar showing the original and revised dates">
</p>

These examples use fictional records stored on the device. They never charge a card, register a runner or rebook a flight. The screenshots are from the Android emulator.

## Install on Android

1. Install the Tavi APK on your Android device and open Tavi.
2. Open **Model Setup** in the app. Download or import **Qwen 3.5 4B** for AI chat and drafts, and **Whisper Small** for voice dictation.
3. Once the models are installed, chat, drafts and dictation run on-device, even offline.

Downloading both models requires an internet connection and about 3.2 GB of data. On-device OCR works without either model. **No USB debugging, Android Studio, or computer is required for this setup.**

## Build from source (developers)

See the [developer build guide](docs/BUILD.md). This is separate from installing the APK and setting up models in the app.

[Agent harness](app/src/main/java/dev/relay/Agent.kt) · [Model checksums](scripts/checksums) · [Setup](docs/BUILD.md) · [Testing](docs/TESTING.md) · [Notices](notices)
