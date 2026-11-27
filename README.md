# LastMinuteLegends Android

A small native Kotlin Android app that displays the existing LastMinuteLegends site in a WebView. Base44 remains the application's backend for accounts, authentication, materials, and file storage.

## Build in GitHub Actions

The workflow at `.github/workflows/android-build.yml` builds a debug APK on GitHub-hosted Ubuntu. It installs JDK 17 and Android SDK API 36 on the runner, uses the Gradle Wrapper, and uploads `LastMinuteLegends-debug-apk` for 14 days. Gradle caching uses GitHub's basic cache provider to avoid relying on a paid cache service.

The workflow runs on pushes to `main` and can also be started manually from the repository's **Actions** tab. No Android Studio, SDK, emulator, signing key, or Base44 secret is needed on the Mac for this debug build. The APK uses the application ID `com.lastminutelegends.app`.

### Put this project in your public GitHub repository

No repository URL was supplied and this workspace is not connected to a Git repository, so these files have only been created locally; nothing has been pushed to GitHub.

1. Create an empty public repository named `LastMinuteLegends` in your GitHub account. Do not initialize it with a README or other files.
2. Open Terminal in this project directory and run:

   ```sh
   git init --initial-branch=main
   git add .
   git commit -m "Add Android WebView app and cloud build"
   git remote add origin https://github.com/YOUR-ACCOUNT/LastMinuteLegends.git
   git push -u origin main
   ```

3. Replace `YOUR-ACCOUNT` with your GitHub username or organization. GitHub may ask you to sign in through its normal credential manager.
4. In GitHub, open **Actions**, select **Android debug APK**, and open the run for your `main` push. When it succeeds, download the `LastMinuteLegends-debug-apk` artifact.

The first workflow run installs the Android command-line SDK and accepts its SDK licenses on the temporary GitHub runner. Nothing is installed on the Mac by that workflow.

## Install the APK on a Moto G34 5G

1. Extract the downloaded ZIP file. It contains `app-debug.apk`.
2. Transfer `app-debug.apk` to the phone and open it from the phone's file manager.
3. If Android prompts you, allow the file manager you used to install apps from that source, then install the APK. You can turn that permission off again in Android settings.
4. Launch **LastMinuteLegends**. The app needs an internet connection to load the Base44 website.

This is a debug APK for direct testing. It is not signed with a release key and is not a Play Store release. A signed release APK and AAB need a separately protected signing setup; do not commit signing credentials or keystores to this public repository.

## App behavior and security

- Loads `https://lastminutelegends.base44.app/`; cleartext HTTP is blocked.
- Enables JavaScript and DOM storage for the site, keeps WebView cookies for sessions, and enables third-party cookies for authentication flows.
- Keeps the LastMinuteLegends site, Base44 subdomains, and the listed common identity-provider sign-in hosts in the WebView. Other HTTPS links open in the external browser.
- Uses Android's document picker for site file uploads and Android Download Manager for HTTPS downloads.
- Uses system TLS validation, Safe Browsing where available, and no privileged JavaScript bridge. Local file and content access from the WebView are disabled.
- Shows a retry screen for offline and main-frame load errors, and uses Android back navigation to return through WebView history.

The Base44 site loaded publicly during project setup, but sign-in, third-party authentication redirects, upload, download, and phone-sized layout have not yet been exercised in this APK. Verify those flows on the Moto G34 before relying on them. If Base44 uses another identity-provider host, add only the verified host to `AUTHENTICATION_HOSTS` in `WebViewManager.kt`.

## If a GitHub build fails

Open the failed workflow run and expand **Build debug APK**. The Gradle stack trace is included in the job log. Check that the Gradle Wrapper JAR is present, that the Android SDK packages are available to the runner, and that the project files were committed. The last workflow step prints any APK outputs that were created before the failure.
