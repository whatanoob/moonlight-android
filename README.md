# <img src="store-assets/logo.svg" width="48" align="absmiddle" alt=""> Artevibe

A fork of [Artemide](https://github.com/derflacco/moonlight-android) (which is a fork of Moonlight), the Android client for streaming games from your PC, with some tweaks, features and fixes that I had Claude Opus 5.6 work on.

> [!WARNING]
> **This is a personal project, and it isn't thoroughly tested.** The changes were mostly checked on an emulator, without a real stream. I use the app myself, but I don't intend to spend much time testing it, so expect bugs. I make no promises about active development or support.
>
> That's also why these changes aren't all pull requests to Artemide: I don't want to waste its developer's time with features I haven't properly tested.
>
> **If you just want a good streaming app, use [Artemide](https://github.com/derflacco/moonlight-android).** Please don't report problems with this fork there.

It's based on Artemide's [`Artemide_Experimental_Async`](https://github.com/derflacco/moonlight-android/tree/Artemide_Experimental_Async) branch, and has everything that branch had when it was last merged. This project isn't affiliated with Artemide's developer or with Anthropic.

## Download

Get the APK from the [latest release](https://github.com/whatanoob/artevibe-android/releases/latest). It's for 64-bit ARM devices, which covers most recent Android phones.

It installs as a separate app, so you need to pair your PC again. If you come from Artemide, you can bring your settings along with **Backup & restore → Export / import settings**.

## Features

Tap a feature to see what it does. The screenshots are from an emulator, so they show a colored background instead of a game.

<details>
<summary><h3>On-screen controls for everything</h3><br>Keyboard keys, mouse and gamepad in one layout, with your own colors, shapes and icons.</summary>

Artemide has separate special keys and an on-screen gamepad. Here they are the same thing, a lot like in [GameNative](https://github.com/utkarshdalal/GameNative): a layout is made of **buttons, sticks, D-pads and touchpads**, and each of them can do anything.

![Keys, mouse buttons and gamepad buttons with different colors and shapes](docs/screenshots/controls.jpg)

- **Keyboard, Mouse, Gamepad and Extra** are the sections to choose an action from. Extra has things like the menu, the keyboards, the clipboard and zoom keys.
- **Several at once:** a button can press a combination like Ctrl + Shift + Esc.
- **Hold, toggle or lock:** decide how a button reacts to a tap.
- **Sticks and D-pads** can be WASD, the arrow keys, a stick of the gamepad or the mouse. Every direction can also be changed by itself.
- **Touchpads** move the mouse or the right stick.
- **Look:** label or icon, shape, colors, fill, outline and opacity. One tap gives all controls the same look.

![What a button does, next to the button itself](docs/screenshots/control-action.jpg)

![Choosing the colors of a button](docs/screenshots/control-look.jpg)

Layouts from older versions and from Artemide are converted, also when you import them from a file.

</details>

<details>
<summary><h3>Layout editor</h3><br>Move, resize and line up the controls while streaming, with a grid and undo.</summary>

Open it while streaming with **back → Controls → Edit layout**. Tap a control to select it, and tap it again to change what it does.

![Dragging a button in the layout editor, with a line that shows it is level with another button](docs/screenshots/editor-lining-up.jpg)

- **Floating toolbar** that you can drag out of the way, with undo and redo.
- **Grid** that controls snap to. They also snap into line with each other.
- **Size slider** that keeps a control's shape, with 1× as the default size.
- **Several controls at once:** drag across them, or hold each extra one. You can then line them up, space them evenly, or give them the same size and look.

The arrow in the toolbar opens exact values for the size and position, which you can also type. Width and height can be changed separately, for example to make an oval.

Layouts are stored relative to the screen, so they fit other screen sizes. You can copy and paste them as text or import them from a file without going back to the settings. Importing from a file closes the stream for a moment and reconnects afterwards.

</details>

<details>
<summary><h3>A layout for each app</h3><br>Give a game its own on-screen layout, or share one between all of them.</summary>

Every app can have its own layout, use one of the five profiles, or share the same layout as the other apps. Choose it with **back → Controls → Layout**, or in the editor's toolbar.

![Choosing which layout an app uses](docs/screenshots/app-layouts.jpg)

This goes by the apps in your PC's app list. Games that you start from the Desktop or from Steam Big Picture share that entry's layout.

</details>

<details>
<summary><h3>New stream menu</h3><br>The back button opens a side panel with tabs instead of a list.</summary>

![The Controls tab of the stream menu](docs/screenshots/menu-controls.jpg)

- **Switches** show what is on, and work without closing the menu.
- **Touch** explains each touch mode, and has its settings right below it, like the cursor speed of the trackpad.
- **Keys** has shortcuts to send to the PC. You can add, change, move and remove them.
- It opens on the tab you used last, and also works with a controller.

![The Touch tab of the stream menu](docs/screenshots/menu-touch.jpg)

![The Keys tab of the stream menu](docs/screenshots/menu-keys.jpg)

</details>

<details>
<summary><h3>Zoom keys</h3><br>On-screen keys that switch to a zoomed view and back.</summary>

Add one with **+ → Zoom key** in the layout editor. You can have several, and each of them remembers its own view.

- **Hold** the key to choose a view, by moving and zooming with your fingers. **Tap** it to save.
- After that, **tap** it to switch the view on or off.

The views are saved for every app separately, also if several apps share a layout. Until you choose one for an app, its keys use the view that you chose first.

The key stays lit while its view is shown.

![A zoom key, lit while its view is shown](docs/screenshots/zoom-key.jpg)

</details>

## Fixes

- **Touch while zoomed:** in both Absolute touch and Multi touch mode, taps now land where you touch while Pan/Zoom is active. Before, they were offset.
- **Layout profiles:** the five profiles in the settings were all called "Profile 1".

## Building

To build the app yourself:

1. Clone the repository with `git clone --recursive`.
2. Install the Android SDK (platform 36), NDK 27.0.12077973 and JDK 17.
3. Run `./gradlew assembleNonRoot_gameDebug`.

## Credits and license

Nearly everything in this app is the work of others:

- [Artemide](https://github.com/derflacco/moonlight-android) by derflacco
- [Artemis](https://github.com/ClassicOldSong/moonlight-android) (formerly Moonlight Noir) by ClassicOldSong
- [Moonlight Android](https://github.com/moonlight-stream/moonlight-android) by Cameron Gutman, Diego Waxemberg, Aaron Neyer, Andrew Hennessy and the other Moonlight contributors

It is licensed under the [GNU General Public License v3.0](LICENSE.txt). See also the [third-party notices](THIRD_PARTY_NOTICES.md).
