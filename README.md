# AdminWatch

**A tiny, open-source NeoForge mod for Minecraft 1.21.1 that stops silent admin abuse.**

If a server runs AdminWatch, every command typed by an operator or the server console is announced in chat for everyone to see. No more secret `/gamemode creative`, `/give`, `/tp` or `/kill` while nobody is looking.

---

## What it does

### 1. Tells every player it's installed
About 5 seconds after joining (so other mods' join messages show up first), each player sees:

> **[AdminWatch]** This server runs AdminWatch. Every command typed by an operator or the console is announced to all players. Source: https://github.com/OffbrandIdiot/AdminWatch

The link is clickable.

### 2. Announces every manually-typed admin command
Whenever one of these runs a command, all online players get a chat message:

| Who | Example alert |
|---|---|
| An operator (permission level 2+) typing in chat | `[AdminWatch] OP Steve ran: /gamemode creative` |
| The server console | `[AdminWatch] CONSOLE ran: /op Steve` |
| RCON (remote console tools/panels) | `[AdminWatch] RCON ran: /give Steve diamond 64` |

Every alert is also written to the server log.

### What is *not* announced
Only commands a **person types by hand** are announced. These are ignored, because they aren't admin actions:

- Commands run automatically by other mods
- Datapack functions and `/schedule`
- Command blocks
- Commands typed by normal (non-OP) players

## Installation

1. Download the latest `adminwatch-neoforge-1.21.1-*.jar` from the [Releases](../../releases) page.
2. Put it in your server's `mods/` folder.
3. Restart the server.

It's **server-side only**: players don't need to install anything.

**Requirements:** Minecraft 1.21.1, NeoForge 21.1.x, a dedicated server.

## Why trust it? Read the code.

The entire mod is about 150 lines across three files, so anyone can check it in a couple of minutes:

| File | What it does |
|---|---|
| [`AdminWatch.java`](src/main/java/dev/offbrandidiot/adminwatch/AdminWatch.java) | The delayed join notice and the chat broadcast |
| [`ServerGamePacketListenerImplMixin.java`](src/main/java/dev/offbrandidiot/adminwatch/mixin/ServerGamePacketListenerImplMixin.java) | Catches commands a player typed on their own client and announces them if that player is an OP |
| [`DedicatedServerMixin.java`](src/main/java/dev/offbrandidiot/adminwatch/mixin/DedicatedServerMixin.java) | Catches console and RCON commands |

**How it tells "typed by a human" apart from "run by a mod":** it doesn't watch the general command system. It hooks the exact spots where Minecraft receives a typed command from a player's client, a console line, or an RCON request. Mods, functions and command blocks run commands through a different path, so they never reach these hooks.

## Verifying a server's jar is genuine

A jar file can be swapped for a fake that looks the same in chat. To check:

1. Each release built by GitHub Actions lists the commit it came from and a `SHA256SUMS.txt`.
2. Ask the server owner for the SHA-256 hash of the jar in their `mods/` folder:
   - Windows: `certutil -hashfile adminwatch-neoforge-1.21.1-1.0.0.jar SHA256`
   - Linux/macOS: `sha256sum adminwatch-neoforge-1.21.1-1.0.0.jar`
3. If it matches the release hash, it's the real, unmodified mod.

You can also build it yourself from source and compare.

## Building from source

Needs **Java 21**. The Gradle wrapper is included, so you don't need Gradle installed.

```
gradlew.bat build      # Windows
./gradlew build        # Linux/macOS
```

The jar is written to `build/libs/`.

## Limitations

AdminWatch makes abuse **visible**. It can't make it impossible. Someone with access to the server's files can still remove the mod, edit save files directly, or run a modified jar. That's why the join notice exists: if you stop seeing it, the mod is gone. Players who care should check the jar's hash as described above.

## License

[MIT](LICENSE). Use it, fork it, improve it.
