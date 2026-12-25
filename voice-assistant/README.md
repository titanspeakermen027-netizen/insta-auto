# NOVA ASSISTANT

Android voice-control prototype for supported video apps.

## Current voice commands

- "دير قلب" / "دير لايك": finds a Like/Heart accessibility element and clicks it. If no matching element is exposed by the app, it sends a double tap to the middle of the video area.
- "قلب الفيديو" / "الفيديو التالي": swipes upward to move to the next video.
- "رجع": performs Android Back.

Supported target packages in this first version:
- Instagram
- TikTok
- YouTube

## Build

The standalone workflow is:

`.github/workflows/phone-assistant.yml`

Run it from **GitHub → Actions → Build NOVA Assistant APK → Run workflow**. The APK is uploaded as the `NOVA-ASSISTANT-APK` workflow artifact.

## First launch

1. Install the APK.
2. Grant microphone permission.
3. Open the app's Accessibility settings button and enable **NOVA Assistant Actions**.
4. Open Instagram, TikTok, or YouTube.
5. Return to NOVA Assistant, start listening, and speak a listed command.

The microphone listens while the NOVA Assistant screen is open and listening is enabled. This version uses Android speech recognition and does not require a Gemini API key. It only implements the listed commands; it is not yet a general-purpose AI agent.
