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
<summary><h3>Layout editor</h3><br>Move, resize and line up the on-screen special keys while streaming, with a grid and undo.</summary>

It replaces the old move, resize and hide modes. Open it while streaming with **back → Controls → Edit layout**.

![Dragging a button in the layout editor, with a line that shows it is level with another button](docs/screenshots/editor-lining-up.jpg)

- **Floating toolbar** that you can drag out of the way, with undo and redo.
- **Grid** that buttons snap to. They also snap into line with each other.
- **Size slider** that keeps a button's shape, with 1× as the default size.
- **Several buttons at once:** drag across them, or hold each extra one. You can then line them up, space them evenly or give them the same size.

The arrow in the toolbar opens exact values for the size and position, which you can also type. Width and height can be changed separately, for example to make an oval.

![Changing the width and height of a button separately](docs/screenshots/editor-exact-size.jpg)

The **+** button lists every key, to add or remove them.

![The list of buttons that can be added or removed](docs/screenshots/editor-add-buttons.jpg)

Layouts are stored relative to the screen, so they fit other screen sizes. You can copy and paste them as text or import them from a file without going back to the settings. Importing from a file closes the stream for a moment and reconnects afterwards.

The gear that used to be on the stream is off by default. To bring it back, turn on **Show the layout editor button** under **Special Key Layout** in the settings.

The on-screen *controller* still uses Artemide's own editor.

</details>

<details>
<summary><h3>A layout for each app</h3><br>Give a game its own on-screen layout, or share one between all of them.</summary>

Every app can have its own layout, use one of the five profiles, or share the same layout as the other apps. Tap **Layout** in the editor's toolbar to choose.

![Choosing which layout an app uses](docs/screenshots/app-layouts.jpg)

This goes by the apps in your PC's app list. Games that you start from the Desktop or from Steam Big Picture share that entry's layout.

</details>

<details>
<summary><h3>New stream menu</h3><br>The back button opens a side panel with tabs instead of a list.</summary>

![The Controls tab of the stream menu](docs/screenshots/menu-controls.jpg)

- **Switches** show what is on, and work without closing the menu.
- **Mouse** shows which touch mode is active.
- **Keys** has your custom keys first, then the built-in shortcuts.
- It opens on the tab you used last, and also works with a controller.

![The Keys tab of the stream menu](docs/screenshots/menu-keys.jpg)

</details>

<details>
<summary><h3>Zoom keys</h3><br>On-screen keys that switch to a zoomed view and back.</summary>

Each key remembers its own view, so you can have several.

- **Hold** the key to choose a view, by moving and zooming with your fingers. **Tap** it to save.
- After that, **tap** it to switch the view on or off.

The key stays lit while its view is shown.

![The Zoom 1 key, lit while its view is shown](docs/screenshots/zoom-key.jpg)

To get one, import a file like this with **Import Custom Keys** in the settings, then add the key in the layout editor. Importing replaces your current custom keys, so include those in the file too.

```json
{
  "data": [
    { "id": "zoom1", "name": "Zoom 1", "action": "toggle_zoom" },
    { "id": "zoom2", "name": "Zoom 2", "action": "toggle_zoom" }
  ]
}
```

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
