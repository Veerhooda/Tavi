# Tavi on Android

These screenshots come from an ARM64 Android emulator. Open **Try sample tasks** to explore the school inbox, training plan and trip calendar without an account.

## Find the right message

Tap **+** to edit the school email request. Open Joan’s supply list, compare the items with the source and review the total. Cancelling leaves the sample wallet unchanged.

<img src="screens/prompt.png" width="30%" alt="Editable school request"> <img src="screens/checkout.png" width="30%" alt="Home Store order for $47.80"> <img src="screens/source.png" width="30%" alt="Original supply list">

## Take over a form

Review the adjusted training plan, then open the Autumn Trail entry. Tap **Take control** and change the distance before saving. **Stop** discards the unfinished form.

<img src="screens/plan.png" width="30%" alt="Two-mile recovery plan"> <img src="screens/manual.png" width="30%" alt="10 km selected"> <img src="screens/edited.png" width="30%" alt="Distance changed to 5 km">

## Move a trip

Compare the original date with the new one before updating the sample itinerary and calendar.

<img src="screens/kept.png" width="30%" alt="Original trip retained"> <img src="screens/updated.png" width="30%" alt="Trip moved to September 19">

## Check a calculation

Type an expression such as `37 × 83` in the home composer. Review the result and tap **Keep in chat**.

<img src="screens/calculator.png" width="30%" alt="37 times 83 equals 3071"> <img src="screens/chat.png" width="30%" alt="Result saved in chat">

## From a visit report to a customer message

The visit tool compares the ticket serial against the supplied label. The customer draft keeps the completed and pending work. The office version also includes the job number and serial. **Edit visit details** returns to the form. No external messaging app is required for review.

<img src="screens/customer.png" width="265" alt="Visit update preview with a WhatsApp draft">

## Review and control

[Home](screens/start.png) · [Sample tasks](screens/home.png) · [Inbox](screens/inbox.png) · [Items](screens/items.png) · [Receipt](screens/receipt.png) · [Insights](screens/insights.png) · [Source](screens/source.png)

[Stop](screens/stopped.png) · [Restart](screens/restarted.png) · [Take control](screens/manual.png) · [Saved entry](screens/changed.png) · [Keep original dates](screens/kept.png)

[Calculation kept in chat](screens/chat.png)

The school, training and travel examples run on local fixtures. Calendar changes here affect only sample records. The app’s separate Calendar handoff opens a draft in an installed calendar app.

## Reproduce the captures

Install the app and test APK on an ARM64 emulator. Run the [screen tests](../app/src/androidTest/java/dev/relay/LabDeviceTest.kt). They use an isolated test store. Captures come from Android’s screenshot API.

```sh
./gradlew :app:installDebug :app:installDebugAndroidTest
adb shell am instrument -w -e class dev.relay.LabDeviceTest dev.relay.test/androidx.test.runner.AndroidJUnitRunner
adb exec-out run-as dev.relay cat files/lab-checkout.png > checkout.png
```

## Verification

On the API 30 ARM64 emulator, all 11 checks in the screen suite and image scan test passed. Four flows also passed at 130% text size with animator duration set to zero. The form scrolls at this size and keeps Stop and Save entry visible.

[Keyboard](screens/large/keyboard.png) · [Checkout](screens/large/checkout.png) · [Race entry](screens/large/edited.png) · [Calendar](screens/large/updated.png)

The local JVM run passed 23 tests. Two additional tests ran separately on macOS using the actual Nanbeige and Whisper models. These checks cover generation and transcription on the host. They do not measure phone latency. Gmail and WhatsApp handoffs use mocked intents in the JVM tests. No live accounts were used.
