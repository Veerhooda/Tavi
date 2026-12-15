<p align="center">
  <img src="app/src/main/res/drawable/tavi4.png" width="108" alt="Tavi waving">
</p>
<h1 align="center">Meet Tavi</h1>
<p align="center"><strong>Turn a photo, a spoken request or a few rough words into a draft you can use.</strong></p>
<p align="center"><a href="docs/BUILD.md">Install on Android</a> · <a href="docs/UI.md">See the app</a> · <a href="plan.md">Product plan</a></p>

> **Set up the models before using Tavi’s AI features.** The APK does not bundle the model files. See [Model setup](#model-setup) before trying AI drafts or voice dictation.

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

## Model setup

- **Qwen 3.5 4B** is required for AI chat, rewrites, and drafts. **Whisper Small** is required for voice dictation.
- **Installing the APK directly?** In builds that include the **Model Setup** screen, open it in Tavi and download or import the models you need. Downloading both takes about 3.2 GB and requires an internet connection. Once installed, both run on-device without an internet connection.
- **Building from this repository?** Use `bash scripts/install.sh` as shown below. It installs the models for you. Installing a bare debug APK or using Android Studio’s **Run** button alone does not copy the model files.
- On-device OCR does not require either model.

## Run Tavi

Use an ARM64 Android 10+ device with USB debugging, Android SDK 36, NDK 28.2.13676358, CMake 3.22.1 and the Android Studio JDK.

```sh
git clone --depth 1 https://github.com/Veerhooda/Tavi.git
cd Tavi
bash scripts/install.sh
```

The installer downloads and verifies the dependencies, builds the debug app and copies about 3.1 GiB of models to the device.

[Agent harness](app/src/main/java/dev/relay/Agent.kt) · [Model checksums](scripts/checksums) · [Setup](docs/BUILD.md) · [Testing](docs/TESTING.md) · [Notices](notices)
