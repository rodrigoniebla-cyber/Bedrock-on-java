# The item checker

This is how `RESULTS.md` was made. A script on the official Bedrock server gives each item to a Java player, the player
uses it, and both sides write down what they see. The Python scripts compare the two.

- `server.js` is the server's half, as a behavior pack script. `mod/` is the game's half, a small Fabric mod built by `build.sh`.
- `scenes/` has the lists: `use` (every item), `var` (variants and enchantments), `final` (items used on certain blocks and
  animals), `cre` and `tab` (the creative menu),
  `bad` (broken messages must not end the session), `rod` and `rod2` (crossbows and fishing).
- `run.sh` plays one scene with several players, on top of the setup that `tests/game/prepare.sh` makes.
- `showuse.py` and `shows.py` list differences, and `table.py` writes `RESULTS.md`.

These are working scripts and not part of the release test. `@WORK@` and `@REPO@` stand for the work folder and this
repository, so fill those in first.

Every other function (crafting, smelting, enchanting, potions, inventory moves, breaking, tools, weapons and armor)
has a row for each item in [FUNCTIONS.tsv](FUNCTIONS.tsv).
