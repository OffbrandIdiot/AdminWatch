# AdminWatch

A small, open-source, **server-side** NeoForge mod for Minecraft **1.21.1** that stops silent admin abuse.

Every command typed by an operator or the console is announced in game chat for everyone to see and, optionally, logged to a Discord `#admin-watch` channel by a bot (called **MCMW** in the guide below).

---

## What it does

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

### Optional: don't announce `/stop` from the console
On first start, AdminWatch creates `config/mcmw-reporting.properties`. To hide the console running `/stop`, set:
```properties
report_console_stop=false
```
Only the console's `/stop` is affected. An OP typing `/stop` in game is still announced.

### What is *not* announced
Only commands a person types by hand are announced. These are ignored:
- Commands run automatically by other mods
- Datapack functions and `/schedule`
- Command blocks
- Commands from normal (non-OP) players

---

## Installation

1. Download the jar from the [Releases](../../releases) page.
2. Put it in your server's `mods/` folder.
3. Start the server once. This creates `config/mcmw-discord.properties`.
4. *(Optional)* Follow the Discord setup below, then restart. Without it, AdminWatch still announces everything in game chat.

It's **server-side only**, so players don't install anything.
**Requirements:** Minecraft 1.21.1 and NeoForge 21.1.x.

---

## Discord setup

Optional. You only do this once, and it takes about 10 minutes.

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

### Step 3: Invite the bot to your Discord server
1. In the left menu, click **OAuth2**.
2. Scroll to **OAuth2 URL Generator**.
3. Under **Scopes**, tick **bot**.
4. Under **Bot Permissions** (appears below), tick:
   - **View Channels**
   - **Send Messages**
5. Copy the **Generated URL** at the bottom and open it in your browser.
6. Pick your Discord server and click **Authorize**.

MCMW now shows in your server's member list (offline until the Minecraft server starts).

### Step 4: Create the channel
In your Discord server, create a text channel called `#admin-watch`.

**Tip:** make `#admin-watch` read-only for everyone except MCMW, so nobody can talk over the logs. In the channel's settings, go to **Permissions**, set **@everyone** → **Send Messages** to ❌, and add **MCMW** with **Send Messages** set to ✅.

### Step 5: Copy the channel ID
1. Turn on Developer Mode: **User Settings** (gear icon) → **Advanced** → **Developer Mode** on.
2. Right-click `#admin-watch` → **Copy Channel ID**. Paste it into Notepad.

### Step 6: Fill in the config
Open `config/mcmw-discord.properties` on the Minecraft server and fill it in:

```properties
bot_token=PASTE_YOUR_TOKEN_HERE
admin_watch_channel_id=123456789012345678
```

Save it and restart the Minecraft server. Run any command from the console, and it should appear in `#admin-watch`. Done!

### Troubleshooting
Check the server log (`logs/latest.log`) for lines starting with `[MCMW]` or `[AdminWatch]`:

| Log says | Fix |
|---|---|
| `rejected the bot token` | Re-copy the token (Step 2). Make sure there are no spaces. |
| `can't post in channel` | The bot is missing permissions in that channel. Check Step 3 and the channel's permissions. |
| `channel ... not found` | Wrong channel ID. Redo Step 5. |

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
   - Windows: `certutil -hashfile adminwatch-neoforge-1.21.1-1.2.0.jar SHA256`
   - Linux/macOS: `sha256sum adminwatch-neoforge-1.21.1-1.2.0.jar`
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

The jar is written to `adminwatch/build/libs/`.

## License

[MIT](LICENSE)
