# Chat Macros

A lightweight, client-side **Fabric** mod for **Minecraft 26.3** by **melonengolemm**.

Open a clean macro menu with a configurable hotkey to send saved chat messages and commands with a single click — complete with per-macro cooldowns, individual auto-post intervals, color code previews, and a draggable HUD overlay.

## Features

- **Configurable Hotkey** – Default `K` (rebindable in *Options → Controls → Key Binds → Chat Macros*).
- **Chat & Command Auto-Detection** – Messages starting with `/` are sent as commands (`CMD`), everything else as regular chat (`CHAT`).
- **Recently Used First** – Macros are automatically sorted by last sent time, with a search bar to filter quickly.
- **Dedicated Macro Editor** – Clean modal window to create, edit, or delete macros.
- **Per-Macro Cooldowns & Alerts** – Set a cooldown per macro (e.g. `30m` for server ad limits). Sending early asks for confirmation, and an action-bar alert (with optional sound) notifies you when a macro is ready again.
- **Per-Macro Auto-Post** – Enable or stop automatic posting individually for each macro at its configured interval (stops automatically on disconnect).
- **Color Code Preview** – Renders Minecraft color/format codes (`&0`–`&f`, `&l`, `&r`, `§...`) as well as hex gradients (`&#RRGGBB`, `&x&R&R&G&G&B&B`) directly in the menu preview.
- **Draggable & Scalable HUD** – Compact overlay showing active auto-posts and running cooldowns. Move it freely via drag & drop and scale it from `50%` to `200%`.
- **Localized** – Automatically follows your Minecraft language setting (English & German).

## Time Formats

Cooldowns and auto-post intervals accept:

| Input | Meaning |
| --- | --- |
| `30` or `30m` | 30 minutes |
| `90s` | 90 seconds |
| `1h 30m` | 1 hour 30 minutes |
| `1:30` / `1:30:00` | 1m 30s / 1h 30m |

## Installation

1. Install **Fabric Loader** (`>= 0.19.0`) and **Fabric API** for Minecraft **26.3** (Java 25+).
2. Drop `chatmacros-<version>.jar` into your `mods` folder.
3. Configuration is stored in `config/chatmacros.json`.

## Building from Source

```bash
./gradlew build
```

The built jar is output to `build/libs/`.
