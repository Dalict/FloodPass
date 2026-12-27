# FloodPass Wiki

[简体中文](https://github.com/Dalict/FloodPass/blob/main/WIKI_CN.md) | English

## Overview

FloodPass is an AuthMe addon that gives Floodgate (Bedrock) players passwordless access. Bedrock players joining through Geyser + Floodgate have already verified their Xbox account, so FloodPass lets them skip the AuthMe password:

- Registered Bedrock players are signed in automatically after joining
- First-time Bedrock players are registered with a random password and signed in
- Java players are never affected; they keep using AuthMe exactly as before

| Component | Requirement |
|---|---|
| Server | Spigot / Paper / Purpur / Folia 1.13+, Java 8 or newer |
| AuthMe | 5.2+, official AuthMeReloaded (5.x / 6.x) |
| Floodgate | 2.x |
| PacketEvents | Optional; required for the premium name-collision guard |

FloodPass is not a proxy plugin. It goes on the backend server that runs AuthMe.

---

## Installation

1. Install and configure **Geyser** and **Floodgate** (2.x) so Bedrock players can join
2. Install **AuthMe** (AuthMeReloaded, 5.2+) and configure it for your Java players
3. Drop `FloodPass-x.x.x.jar` into `plugins/` and restart the server

Verify with a Bedrock account: the first join should say "registered and signed in", the next one "signed in".

> If you use an AuthMe fork with built-in Bedrock auto-login: when the fork's feature is disabled (the default), FloodPass works normally and also gives you auto-registration. If the fork's own auto-login is enabled, do not stack FloodPass on top.

---

## Proxies (Velocity / BungeeCord)

FloodPass is not a proxy plugin. Do not put it in Velocity's or BungeeCord's plugins folder — it will not load there. It goes wherever AuthMe goes: **on the backend server that runs AuthMe.**

| Component | Proxy | Backend (the server running AuthMe) |
|---|---|---|
| Geyser | install | not needed |
| Floodgate | install | **install too** (same key.pem as the proxy) |
| AuthMe | no | install |
| FloodPass | no | install |

**Why the backend needs its own Floodgate**: the proxy's Floodgate only forwards the Bedrock identity. The backend's Floodgate is what lets backend plugins recognize "this is a Bedrock player". With Floodgate only on the proxy, backend plugins cannot recognize Bedrock players.

**key.pem**: copy the proxy's Floodgate `key.pem` into every backend's Floodgate folder; both sides must be identical.

Two more things:

- On Velocity, enable modern forwarding and match the backend Paper's `forwarding-secret`; on BungeeCord, set `bungeecord: true` (ip-forward) in the backend's `spigot.yml`
- If you use AuthMe's `/premium`, install the official companion on the proxy (`authme-velocity` for Velocity, `authme-bungee` for BungeeCord), and set `Hooks.bungeecord: true` plus the same `proxySharedSecret` on the backend AuthMe

Connect with a Bedrock client to Geyser's port (default UDP 19132). The auto-login message should appear about a second after joining.

---

## Commands and Permissions

| Command | Permission | Description |
|---|---|---|
| `/floodpass` | `floodpass.admin` (default OP) | Show status (enabled, delay, auto-register) |
| `/floodpass reload` | `floodpass.admin` | Reload config and language files, and restore missing files, options and message keys |

Alias: `/fpass`

---

## Configuration

File: `plugins/FloodPass/config.yml`

| Option | Default | Description |
|---|---|---|
| `language` | `en` | Uses `lang/messages_<language>.yml`; 17 languages are bundled, custom files work too |
| `enabled` | `true` | Master switch for automatic sign-in |
| `login-delay-ticks` | `20` | Ticks to wait after join before signing in; keep at 10 or above |
| `auto-register.enabled` | `true` | Register first-time Bedrock players automatically |
| `auto-register.password-length` | `32` | Random registration password length (8-64) |
| `bypass-nickname-check` | `true` | Stop AuthMe's name rules from kicking prefixed Bedrock names |
| `premium-conflict-guard` | `true` | Premium name-collision guard (needs PacketEvents) |
| `bypass-prejoin-dialog` | `true` | Skip AuthMe's pre-join dialog automatically |
| `debug` | `false` | Log every sign-in decision to the console |
| `config-version` | `3` | Internal layout version, do not edit |

### Messages and Language Files

- Location: `plugins/FloodPass/lang/messages_<language>.yml`
- To add a language: copy a bundled file under a new name (for example `messages_zh_tw.yml`) and set `language` to match
- To reword a message: edit the key's value; placeholders (such as `{name}` and `{uuid}`) and color codes (`&`) are documented in the comments above each key
- To turn a message off: set the key to an empty string. Deleting the key does not work — self-healing adds it back
- Missing keys fall back to the bundled file of the same language, then to bundled English, so partially edited files keep working
- When a Bedrock player is let through, the console prints one line (player name, UUID, sign-in or registration); empty `console-login` / `console-register` to silence it

### Self-Healing

On startup and on `/floodpass reload`, the plugin compares the bundled default files with the disk files:

- `config.yml` is missing keys / has an old version / wrong types: back up as `config.yml.backup-<timestamp>`, migrate old values into the new layout, and keep the bundled comments
- `config.yml` is corrupt: back up as `config.yml.broken-<timestamp>` and reset to defaults
- Language files are missing keys: append them with their comments at the template position, leaving your translations untouched
- Custom languages (not among the 17 bundled ones) have no template and are not refreshed; they work through the English fallback

Comments added manually by the owner are kept only in the backup when a migration rewrites the file, because the rewrite uses the bundled template's comments.

---

## Usage Scenarios

### Enabling AuthMe's Pre-Join Dialog

If you enable `settings.registration.dialog.preJoin.enable` in AuthMe 6.x, Bedrock players get blocked by AuthMe's password dialog. Keep `bypass-prejoin-dialog: true` and FloodPass lets verified Bedrock players skip it:

- Registered players are signed in automatically
- Unregistered players join normally and are registered by FloodPass
- Java players still see the dialog and are not affected

Requires AuthMe 6.x; AuthMe 5.x has no such dialog, so the option is inactive there.

### Using Premium Verification (/premium)

AuthMe 6.x premium verification needs PacketEvents. When enabled, a Bedrock player whose gamertag matches a premium-enrolled Java account would receive a challenge the Bedrock client cannot answer, and could not join.

Keep `premium-conflict-guard: true` and install PacketEvents; FloodPass lets the same-named Bedrock player join while the Java account keeps premium passwordless login. Without PacketEvents the guard is inactive; the rest of the plugin works normally.

### Using an AuthMe Fork

- Fork's built-in Bedrock auto-login disabled: FloodPass works normally and adds auto-registration
- Fork's built-in feature enabled: do not stack FloodPass on top, to avoid two implementations doing the same job

### Changing the Floodgate Prefix

Bedrock accounts are stored under their Floodgate-prefixed name (`.Steve` by default). **Changing Floodgate's `username-prefix` later breaks the name mapping for existing accounts**: migrate the AuthMe data, or let players re-register with a random password. Avoid changing it if you can.

---

## Security Notes

- Passwordless sign-in is only offered to Bedrock players verified through Floodgate / Xbox Live
- Java players still go through AuthMe's password flow, and the name rules still apply to them
- Keep Floodgate's `key.pem` private, and keep Geyser's `validate-bedrock-login` set to `true`

---

## Known Limitations

- Bedrock accounts are stored under their Floodgate-prefixed name (`.Steve` by default). Changing the prefix later breaks existing account mapping; migrate the AuthMe data or let players re-register
- `bypass-nickname-check` recognizes the deny through AuthMe's language files; if detection fails, the console shows the actual kick text and a fix hint
- The premium name-collision guard needs at least one character in the prefix that is not a letter, digit or underscore — the default `.` qualifies. A prefix made only of letters/digits/underscores (such as `BR_`) or an empty prefix leaves the collision scenario unprotected; auto sign-in, registration and the nickname bypass are unaffected
- AuthMe's nickname length limit (`maxNicknameLength`) is not part of the bypass. A prefixed Bedrock name is longer than the gamertag by the prefix length; if it exceeds AuthMe's limit, the player is still kicked. Raise AuthMe's `maxNicknameLength` or shorten the Floodgate prefix
- Automatic sign-in bypasses AuthMe two-factor authentication for that Bedrock account. For an Xbox-verified identity this is intended behavior
- On AuthMe 6.x, a Bedrock player may see the **post-join** login dialog flash briefly; the **pre-join** dialog is skipped automatically
- The pre-join bypass needs AuthMe 6.x; on AuthMe 5.x the option is inactive
- Config self-healing preserves the bundled template comments; comments added manually by the owner live only in the backup
- Session resume, proxies and BungeeCord messaging are untouched; if AuthMe already signed the player in through a session, FloodPass stays silent
- AuthMe's `/premium` targets Java accounts and is safely rejected for regular Bedrock players; Bedrock players do not need it

---

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| Plugin fails to load with `NoClassDefFoundError: ...packetevents...` | 1.0.2 and older treated PacketEvents as a load-time dependency | Upgrade to 1.0.3+ |
| Bedrock player kicked with "username does not meet the standard" | AuthMe's name rules rejected the prefixed name and the bypass did not fire | Upgrade to 1.0.3+; enable `debug` and check for a detection warning |
| Bedrock player stuck in a password dialog, then "login timeout" after 2-5 minutes | AuthMe's pre-join dialog blocked the join | Upgrade to 1.0.4+ and keep `bypass-prejoin-dialog: true` |
| LuckPerms logs `Player connection was re-allowed` and kicks the player | Older version restored the connection at the wrong time | Upgrade to 1.0.3+ |
| Player joins, but FloodPass's auto-login message is missing | AuthMe's session feature signed the player in first | Expected; with `debug: true` you see `already authenticated, skipping` |
| Geyser logs "tried to log in as a Java player" | The name-collision guard did not fire (PacketEvents missing or guard disabled) | Install PacketEvents and keep `premium-conflict-guard: true` |
| No Floodgate-prefixed name appears on the backend at all | Geyser is not sending the Floodgate identity | Check Geyser's `java.auth-type: floodgate`, `validate-bedrock-login: true`, `key.pem`, and the backend Floodgate |
| No console output on Windows with `nogui` | Started from a non-console host, invalid stdin handle | Remove `nogui`, or start the script from Explorer |
| Config comments disappear after an upgrade | Versions before 1.0.4 rewrote the file through Bukkit's YAML save | Upgrade to 1.0.4+; old comments are in the backup |
| No Bedrock sign-in notice in the console | The message key is emptied, or the language file is missing keys and fell back | Check whether `console-login` / `console-register` are empty; look at the "Loaded messages" line in the startup log |
| Startup reports `Required dependency ... is unavailable` | Floodgate or AuthMe is not installed, or is installed but failed to enable | Check that plugin's startup log and fix its error; FloodPass comes back on the next restart once the dependency actually enables |

Useful checks:

```bash
# FloodPass startup state
grep -i floodpass logs/latest.log

# Whether Floodgate recognized the player
grep "Floodgate 玩家" logs/latest.log

# Who AuthMe actually signed in
grep "\[AuthMe\].*logged in" logs/latest.log

# Current nickname rule
grep allowedNicknameCharacters plugins/AuthMe/config.yml

# AuthMe's name-check message template
grep -A1 characters_in_name plugins/AuthMe/messages/messages_*.yml
```

---

## Building

```bash
mvn package
```

The jar lands in `target/FloodPass-<version>.jar`. It is compiled for Java 8 and runs on Java 8 or newer.

---

## License and Feedback

MIT License.

- Source and issues: https://github.com/Dalict/FloodPass
- Issues: https://github.com/Dalict/FloodPass/issues

---
