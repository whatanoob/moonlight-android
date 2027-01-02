# Artemide fork

A personal fork of [Artemide](https://github.com/derflacco/moonlight-android), an Android client for streaming games from a PC that runs [Sunshine](https://github.com/LizardByte/Sunshine), [Apollo](https://github.com/ClassicOldSong/Apollo) or a fork of these.

It is based on Artemide's [`Artemide_Experimental_Async`](https://github.com/derflacco/moonlight-android/tree/Artemide_Experimental_Async) branch, which is the one Artemide is released from. Everything here is on `main`.

## What is different from Artemide

- **Touch while zoomed:** in absolute touch mode, taps land where you touch while Pan/Zoom is active.
- **Zoom keys:** on-screen keys that each remember their own zoomed view. Hold one to choose the view, and tap it to switch the view on and off. The key stays lit while its view is shown.
- **Layout editor for the special keys:** a floating toolbar with undo, a grid, exact sizes and positions, and tools to line up several buttons. Layouts fit any screen size, and can be copied, pasted or imported while streaming.
- **Layouts per app:** an app can use its own layout instead of the shared one.
- **New stream menu:** the back button opens a side panel with tabs, instead of a list.

This is work in progress. The new features were checked on an emulator and partly on a phone.

## Building

1. Clone the repository with `git clone --recursive`.
2. Install the Android SDK (platform 36), NDK 27.0.12077973 and JDK 17.
3. Run `./gradlew assembleNonRoot_gameDebug`.

## Credits and license

This builds on the work of others:

- [Artemide](https://github.com/derflacco/moonlight-android) by derflacco
- [Artemis](https://github.com/ClassicOldSong/moonlight-android) (formerly Moonlight Noir) by ClassicOldSong
- [Moonlight Android](https://github.com/moonlight-stream/moonlight-android) by Cameron Gutman, Diego Waxemberg, Aaron Neyer, Andrew Hennessy and the other Moonlight contributors

It is licensed under the [GNU General Public License v3.0](LICENSE.txt). See also the [third-party notices](THIRD_PARTY_NOTICES.md).
