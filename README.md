# AdminWatch + ServerLogger

Two small, open-source, **server-side** NeoForge mods for Minecraft **1.21.1**, made for the MCMW server.

| Mod | What it does |
|---|---|
| **AdminWatch** | Announces every command typed by an operator or the console, in game chat **and** in a Discord `#admin-watch` channel. Stops silent admin abuse. |
| **ServerLogger** | Links Minecraft chat with a Discord `#server-chat` channel, in both directions. |

Both mods use the same Discord bot, called **MCMW**. They work separately, so you can install one or both. Discord is optional for AdminWatch.

---

## AdminWatch

### Tells every player it's installed
About 5 seconds after a player joins (so other mods' join messages appear first), they see:

> **[AdminWatch]** This server runs AdminWatch. Every command typed by an operator or the console is announced to all players. Source: https://github.com/OffbrandIdiot/AdminWatch

### Announces every hand-typed admin command

| Who | In game | In Discord `#admin-watch` |
|---|---|---|
| An operator (permission level 2+) | `[AdminWatch] OP Steve ran: /gamemode creative` | **OP Steve** ran `/gamemode creative` |
| The server console | `[AdminWatch] CONSOLE ran: /give Steve diamond 64` | **CONSOLE** ran `/give Steve diamond 64` |
| RCON (remote panels) | `[AdminWatch] RCON ran: /tp Steve 0 100 0` | **RCON** ran `/tp Steve 0 100 0` |

**`/op` and `/deop` are highlighted**, because they change who has admin powers:
- In game: **OP CHANGE!** in red
- In Discord: 🚨 **OP CHANGE** — **CONSOLE** ran `/op Steve`

Every alert is also written to the server log.

### What is *not* announced
Only commands a person types by hand are announced. These are ignored:
- Commands run automatically by other mods
- Datapack functions and `/schedule`
- Command blocks
- Commands from normal (non-OP) players

---

## ServerLogger

| Minecraft → `#server-chat` | `#server-chat` → Minecraft |
|---|---|
| Chat messages: **Steve**: hello | Messages typed in `#server-chat` show in game as **[Discord] Alex: hi!** |
| 📥 **Steve** joined the server / 📤 left the server | |
| 💀 Steve was slain by Zombie | |
| ✅ Server started / 🛑 Server stopped | |

Messages from bots are ignored, and nobody gets pinged by `@everyone`.

---

## Installation

1. Download the jars from the [Releases](../../releases) page.
2. Put them in your server's `mods/` folder.
3. Start the server once. This creates `config/mcmw-discord.properties`.
4. Follow the Discord setup below, then restart.

They're **server-side only**, so players don't install anything.
**Requirements:** Minecraft 1.21.1 and NeoForge 21.1.x.

---

## Discord setup

You only do this once. It takes about 10 minutes.

### Step 1: Create the MCMW app
1. Go to **https://discord.com/developers/applications** and sign in.
2. Click **New Application** (top right).
3. Name it **MCMW**, tick the box to agree to the terms, and click **Create**.
4. *(Optional)* Upload a profile picture on the **General Information** page.

### Step 2: Get the bot token
1. In the left menu, click **Bot**.
2. Under **Token**, click **Reset Token**, then **Yes, do it!** (it may ask for your 2FA code).
3. Click **Copy**. Paste it into Notepad for now.

> ⚠️ **The token is like a password for the bot.** Never share it, post it, or put it on GitHub. If it leaks, come back here and press **Reset Token** again.

### Step 3: Turn on Message Content Intent
Still on the **Bot** page, scroll down to **Privileged Gateway Intents**:
1. Turn on **MESSAGE CONTENT INTENT**.
2. Click **Save Changes**.

ServerLogger needs this to read what people type in `#server-chat`.

### Step 4: Invite the bot to your Discord server
1. In the left menu, click **OAuth2**.
2. Scroll to **OAuth2 URL Generator**.
3. Under **Scopes**, tick **bot**.
4. Under **Bot Permissions** (appears below), tick:
   - **View Channels**
   - **Send Messages**
   - **Read Message History**
5. Copy the **Generated URL** at the bottom and open it in your browser.
6. Pick your Discord server and click **Authorize**.

MCMW now shows in your server's member list (offline until the Minecraft server starts).

### Step 5: Create the channels
In your Discord server, create two text channels:
- `#admin-watch`
- `#server-chat`

**Tip:** make `#admin-watch` read-only for everyone except MCMW, so nobody can talk over the logs. In the channel's settings, go to **Permissions**, set **@everyone** → **Send Messages** to ❌, and add **MCMW** with **Send Messages** set to ✅.

### Step 6: Copy the channel IDs
1. Turn on Developer Mode: **User Settings** (gear icon) → **Advanced** → **Developer Mode** on.
2. Right-click `#admin-watch` → **Copy Channel ID**. Paste it into Notepad.
3. Right-click `#server-chat` → **Copy Channel ID**. Paste it into Notepad.

### Step 7: Fill in the config
Open `config/mcmw-discord.properties` on the Minecraft server and fill it in:

```properties
bot_token=PASTE_YOUR_TOKEN_HERE
admin_watch_channel_id=123456789012345678
server_chat_channel_id=234567890123456789
```

Save it and restart the Minecraft server. You should see ✅ **Server started** in `#server-chat`. Done!

### Troubleshooting
Check the server log (`logs/latest.log`) for lines starting with `[MCMW]`, `[AdminWatch]` or `[ServerLogger]`:

| Log says | Fix |
|---|---|
| `rejected the bot token` / `token is invalid` | Re-copy the token (Step 2). Make sure there are no spaces. |
| `Message Content Intent is OFF` | Do Step 3, then restart. |
| `can't post in channel` | The bot is missing permissions in that channel. Check Step 4 and the channel's permissions. |
| `channel ... not found` | Wrong channel ID. Redo Step 6. |
| Discord messages don't show in game | Make sure `server_chat_channel_id` is the `#server-chat` ID, and Step 3 is done. |

---

## Why trust AdminWatch? Read the code.

The whole of AdminWatch is a few short files:

| File | What it does |
|---|---|
| [`AdminWatch.java`](adminwatch/src/main/java/dev/offbrandidiot/adminwatch/AdminWatch.java) | Join notice, chat broadcast, Discord logging, `/op` highlighting |
| [`ServerGamePacketListenerImplMixin.java`](adminwatch/src/main/java/dev/offbrandidiot/adminwatch/mixin/ServerGamePacketListenerImplMixin.java) | Catches commands a player typed on their own client; announces them if that player is an OP |
| [`DedicatedServerMixin.java`](adminwatch/src/main/java/dev/offbrandidiot/adminwatch/mixin/DedicatedServerMixin.java) | Catches console and RCON commands |
| [`discord/`](adminwatch/src/main/java/dev/offbrandidiot/adminwatch/discord) | Reads the config and posts to Discord |

**How it tells "typed by a human" apart from "run by a mod":** it doesn't watch the general command system. It hooks the exact spots where Minecraft receives a typed command from a player's client, a console line, or an RCON request. Mods, functions and command blocks run commands through a different path, so they never reach these hooks.

### Verifying a server's jar is genuine
Every release is built by GitHub Actions straight from the code in this repo, and lists the commit it came from plus a `SHA256SUMS.txt`.

1. Ask the server owner for the SHA-256 hash of the jar in their `mods/` folder:
   - Windows: `certutil -hashfile adminwatch-neoforge-1.21.1-1.1.0.jar SHA256`
   - Linux/macOS: `sha256sum adminwatch-neoforge-1.21.1-1.1.0.jar`
2. If it matches the hash on the release page, it's the real, unmodified mod.

### Limitations
AdminWatch makes abuse **visible**. It can't make it impossible. Someone with access to the server's files can remove the mod, edit save files directly, or swap in a modified jar, and a Discord admin can delete messages in `#admin-watch`. That's why the join notice exists: if you stop seeing it, the mod is gone.

---

## Building from source

Needs **Java 21**. The Gradle wrapper is included.

```
gradlew.bat build      # Windows
./gradlew build        # Linux/macOS
```

Jars are written to `adminwatch/build/libs/` and `serverlogger/build/libs/`.

## License

[MIT](LICENSE)
