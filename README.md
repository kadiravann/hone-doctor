# Phone Doctor

A native Android app that checks why your phone runs hot, freezes or crashes apps.

## What it shows
- Battery temperature, colour-coded (normal / warm / hot / too hot), plus level, health and voltage
- Whether Android is slowing the processor down because of heat (Android 10+)
- Free RAM and free storage, with warning bars
- How long since the last restart
- Your most-used apps in the last 24 hours. Tap one to force stop it, clear its cache or uninstall it
- A plain-language diagnosis that updates every 3 seconds
- Shortcuts to Battery usage, Storage, Apps, Play Store updates and System update

## Build and install (about 15 minutes the first time)
1. Install Android Studio (free): https://developer.android.com/studio
2. Unzip this folder. In Android Studio choose File > Open and pick the PhoneDoctor folder.
3. Wait for "Gradle sync" to finish. The first time, it downloads the build tools.
   If Studio asks about the Gradle wrapper, accept the default.
4. Put the APK on your phone, either way:
   - USB: on the phone, go to Settings > About phone and tap "Build number" 7 times.
     Then go to Settings > Developer options and turn on USB debugging. Plug in the phone
     and press the green Run button in Studio.
   - APK file: choose Build > Build App Bundle(s) / APK(s) > Build APK(s). Copy
     app/build/outputs/apk/debug/app-debug.apk to your phone, open it and allow
     "Install unknown apps" when asked.
5. Open Phone Doctor. Tap "Allow usage access" and switch it on for Phone Doctor to
   see the most-used apps list.

Needs Android 8.0 or newer. It has no internet permission, so nothing leaves your phone.

## No computer? Let GitHub build the APK
1. Sign in at github.com and create a new repository (e.g. phone-doctor).
2. Upload every file from this folder, keeping the folder structure. That includes
   the hidden .github/workflows/build-apk.yml file.
3. Open the repository's Actions tab. The "Build APK" job runs on its own and takes about 3–5 minutes.
4. Open the Releases section. Download PhoneDoctor.apk on your phone, open it,
   and allow "Install unknown apps" for your browser or Files app.
