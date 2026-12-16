# GeForce

Player reports for Paper servers. Players send `/report <player> <reason>`; staff handle them in game with
`/reports`, and, if the [Hexalon](https://github.com/HexalonMC/Hexalon) plugin is installed, in Discord with
**Claim / Close / Dismiss** buttons. GeForce works fine without Hexalon.

## Commands and permissions

| Command                        | Permission                  | What it does                                                                                               |
|--------------------------------|-----------------------------|------------------------------------------------------------------------------------------------------------|
| `/report <player> <reason>`    | `geforce.report` (everyone) | Send a report. Has a cooldown, rejects duplicates and saves the reported player's recent chat as evidence. |
| `/reports` or `/reports list`  | `geforce.staff` (op)        | Open reports, oldest first.                                                                                |
| `/reports info <id>`           | `geforce.staff`             | Details and evidence, with clickable actions.                                                              |
| `/reports claim <id>`          | `geforce.staff`             | Mark a report as being handled.                                                                            |
| `/reports close <id> [note]`   | `geforce.staff`             | Resolve it. The reporter is told, including the note.                                                      |
| `/reports dismiss <id> [note]` | `geforce.staff`             | Reject it. The reporter is told.                                                                           |
| `/reports tp <id>`             | `geforce.staff`             | Teleport to where the reported player was.                                                                 |
| `/reports reload`              | `geforce.staff`             | Reload `config.yml`.                                                                                       |
| `/staffchat <message>`         | `geforce.staff`             | Talk to other staff members.                                                                               |

`geforce.bypass-cooldown` (op) skips the report cooldown. Staff also get an alert (with a sound) when a report
arrives, and a reminder of how many are open when they join.

## Discord (optional)

1. Install Hexalon and connect its bot.
2. Add a channel to Hexalon's `config.yml`, e.g. `discord.channels.reports-id: "<channel id>"`.
3. In GeForce's `config.yml`, set `discord.channel` to that name (`reports`) and list the Discord role IDs
   that may press the buttons under `discord.staff-role-ids`.

Each report becomes an embed that updates as the report is handled. A button press and the matching in-game
command do the same thing, so the two always agree. Without `staff-role-ids`, nobody can use the buttons.

## Building

```bash
./gradlew shadowJar     # build/libs/GeForce.jar
```
