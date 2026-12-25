# Anki Bedtime

A small Android app that takes the words you are struggling with from AnkiDroid
and hands them to the Claude app, which writes a bedtime story and reads it to you.

No server, no API key and no laptop. The app has no internet permission. It only
reads from AnkiDroid, and the words leave the phone only when you share them.

## Use

1. Open **Anki Bedtime** and tap **Open in Claude**.
2. Add a theme at the end of the message ("something funny with Harry Potter") and send.
3. Let Claude read the story aloud.

Words are picked in this order until the chosen number is reached:
forgotten today, still due, due tomorrow.

Deck, field, number of words and prompt can be changed in the app. Leave the prompt
empty to send only the words.

## Install

Needs Android 10 or newer, with AnkiDroid installed **first** (otherwise Android does
not know its permission; reinstall this app if that happened).

Open the newest run of **Build app** under the repository's Actions tab, download the
`anki-bedtime` artifact, unzip it and open `app-release.apk`. On first start, allow
access to AnkiDroid.

Each GitHub build is signed with a new temporary key, so uninstall the old version
before installing a new one. Only the app's settings are lost.

## Develop

```
./gradlew testDebugUnitTest lintDebug assembleRelease
```

Needs JDK 17+ and the Android SDK. The app uses no libraries. AnkiDroid is read through its
[content provider](https://github.com/ankidroid/Anki-Android/wiki/AnkiDroid-API), and
the card searches in `Words.java` use the normal Anki search syntax.
