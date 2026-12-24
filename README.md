# Kids Video – Android project

This is a simple local-only Android video player.

## App behavior
- Tap the `+` button to select one or more videos from the phone.
- The app remembers the selected video files using Android document permissions.
- Swipe up for the next video and swipe down for the previous video.
- Videos automatically advance when playback finishes.
- No account, online video catalogue, ads, recommendations, or backend.

## Build without installing Android Studio (GitHub Actions)
You can build the APK in the cloud using GitHub's free Actions workflow.

1. On a computer or phone browser, sign in to GitHub and create a new **private** repository named `KidsVideo`.
2. Upload the contents of this project folder to the repository (not the outer ZIP folder).
3. Open the repository's **Actions** tab and enable Actions if GitHub asks.
4. The workflow named **Build Kids Video APK** should start after the upload. If it does not, open the workflow and choose **Run workflow**.
5. Wait for the run to finish successfully.
6. Open the completed run, scroll to **Artifacts**, and download `KidsVideo-debug-apk`.
7. Extract the downloaded artifact ZIP on your phone and tap `app-debug.apk` to install.
8. If Android blocks installation, allow **Install unknown apps** for the browser or file manager you used, then retry.

## Samsung Galaxy A30 / Android 10
The app's minimum Android version is 6.0 (API 23), so Android 10 is within the supported range.

## Add videos
Open Kids Video, tap `+`, choose video files, and confirm. You can select multiple videos at once.

## Notes
- Videos are not uploaded to a server; the app stores selected file references locally on the phone.
- Do not delete or move the original video files after selecting them, or the app may lose access.
- MP4 files using H.264 video and AAC audio generally offer broad Android compatibility.
- This project has not been compiled or tested on a physical Samsung A30 in this environment. The APK is produced by the cloud build workflow, not by this chat.
