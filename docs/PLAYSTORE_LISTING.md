# Lia AI — Google Play Release & Store Listing Guide

## Build Flavor Architecture
Lia AI builds cleanly into two flavors along `dimension = "distribution"`:
- **`play` (`com.Lia.assistant`)**: Play Store compliant bundle (`gradle bundlePlayRelease`). Zero `AccessibilityService`, zero `QUERY_ALL_PACKAGES`, zero `SYSTEM_ALERT_WINDOW`, zero `SEND_SMS`, zero `REQUEST_INSTALL_PACKAGES`, and zero access-key licensing code are compiled into this flavor.
- **`direct` (`com.Lia.assistant.direct`)**: Full direct distribution APK (`gradle assembleDirectRelease`) with opt-in Accessibility screen control disclosure, overlay edge glow, WhatsApp/social workflow automation, and access-key licensing.

## Play Artifact Path
- Debug APK: `app/build/outputs/apk/play/debug/app-play-debug.apk`
- Signed Play AAB (once keystore is configured): `app/build/outputs/bundle/playRelease/app-play-release.aab`

## Store Listing Copy
- **App Name**: Lia AI
- **Short Description** (<= 80 chars):
  `Hindi, Hinglish & English Gemini Live voice companion + 3D Website Forge.`
- **Full Description**:
  Lia AI is a personal bilingual (Hindi, Hinglish, and English) AI companion powered by Gemini Live real-time audio and Gemini text models using your own Gemini API key.

  Key Features:
  - **Real-Time Live Voice**: Speak naturally with natural interruption (barge-in) and automatic language detection across Hindi, Hinglish, and English.
  - **10 Personalities**: Switch mid-conversation between Normal, Friendly, Professional, Funny, Companion, Teacher, Developer, and more.
  - **Phone & App Shortcuts**: Ask Lia to open apps, dial contacts, or pre-fill an SMS/WhatsApp composer for you to review and send.
  - **3D Website Forge**: Describe any website and watch Lia stream responsive HTML in a live interactive 3D studio.
  - **Custom 3D Orbs & Themes**: 7 distinct 3D orb styles, Deep Indigo Night Dark & Daylight themes, and Reduced Motion accessibility support.
  - **Key-Owned Privacy**: Your Gemini API key is stored locally in device private preferences and sent only to Google's Gemini APIs.

## Data Safety & Privacy Policy Summary
- **API Key**: Entered by the user, stored locally in app-private `SharedPreferences` (`nova_prefs`), never logged or transmitted to any developer server.
- **Audio & Text**: Sent directly to Google Generative Language APIs (`generativelanguage.googleapis.com`) only while user actively speaks or chats.
- **In-Session Memory**: Kept strictly in volatile RAM for continuity within the active session and cleared immediately on Stop.
- **Account Creation**: None required in the Play edition.

## Sensitive Permission Justifications
- **`RECORD_AUDIO` & `FOREGROUND_SERVICE_MICROPHONE`**: Captures live microphone audio during user-initiated Gemini Live voice sessions (continues only while notification with Stop control is visible).
- **`READ_CONTACTS` (Optional)**: Resolves spoken contact names to phone numbers only when the user requests a call or pre-filled message.
- **`CALL_PHONE` (Optional)**: Places phone calls when requested; gracefully falls back to `ACTION_DIAL` if denied.
- **`POST_NOTIFICATIONS` (Optional, API 33+)**: Displays persistent active voice session notification with Stop action and Website Forge completion alert.
- **`SEND_SMS`**: Intentionally NOT declared; `message_contact` always opens Android's SMS (`ACTION_SENDTO`) or WhatsApp composer for user review.

## Submission Checklist
1. Supply release upload keystore via `KEYSTORE_PATH` / `STORE_PASSWORD` / `KEY_PASSWORD` env vars (or untracked `keystore.properties`).
2. Run `gradle testPlayDebugUnitTest bundlePlayRelease`.
3. Inspect merged manifest at `app/build/intermediates/merged_manifest/playRelease/processPlayReleaseManifest/AndroidManifest.xml` to verify zero restricted permissions (`BIND_ACCESSIBILITY_SERVICE`, `SYSTEM_ALERT_WINDOW`, `QUERY_ALL_PACKAGES`, `SEND_SMS`).
4. Verify in-app Privacy & Permissions screens match Store Data Safety form.
5. Test on Android 13+ physical device: cold start 3D splash, mic grant, Live voice barge-in, chat, Website Forge export/share.
