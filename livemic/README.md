# LiveMic Android prototype

Early source prototype for a transparent, audio-only local-Wi-Fi intercom. Intended sender: Realme XT (Android 10). Intended receiver: Realme GT Neo 3 (Android 14).

## Build
Open this directory in Android Studio with JDK 17 and Android SDK 35, sync Gradle, then build the app debug APK.

## Prototype limitations — do not use on untrusted networks
This initial build uses TCP and a six-digit PIN but does **not encrypt the audio stream**. Do not port-forward port 38471 or expose it to the internet. This is not a production-ready secure pairing system. QR pairing, authenticated encryption, reconnection, and device testing are pending.

The sender starts only after the user taps Start. Android microphone privacy indicators and foreground notification remain visible. Only use with the knowledge and consent of everyone who may be captured.
