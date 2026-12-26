# Trial runs of the desktop app

A trial run drives the JavaFX desktop app from a folder instead of by hand, so that it
can be checked without a person in front of the screen, by a script or an agent, in
several isolated instances side by side. It is the desktop counterpart of the native
Mac app's trial mode.

A trial is started with the system property `-Dmoveapiece.trial=<folder>`. Without it
the app is exactly what it always is: nothing of the trial is set up, no file is read
and nothing in the user interface changes.

## Starting an instance

Stockfish and Maia work as in any other run. The JavaFX version needs a JDK 22 or newer
to run.

```sh
# once, and after every change to the code: the jars and the Stockfish binary
./gradlew :desktop:prepareJpackageInput

# a trial instance in the background (its PID is also written to <folder>/pid)
java \
  -Dmoveapiece.trial=/tmp/trial-1 \
  -Dmoveapiece.trial.background=true \
  -cp "desktop/build/jpackage-input/*" de.schliweb.moveapiece.desktop.Launcher &

# or through Gradle (the trial's properties and -Duser.language are passed on)
./gradlew :desktop:run -Dmoveapiece.trial=/tmp/trial-1 -Dmoveapiece.trial.background=true &
```

Options:

- `-Dmoveapiece.trial.background=true` keeps the app in the background: on macOS it runs
  as an accessory app (no Dock icon, no menu bar, it does not make itself the active
  app), every window it opens is sent behind the other windows, and it never takes the
  focus from the user's work. Shots work all the same, as they are drawn from the scene,
  not taken from the screen. Nothing moves the real mouse; there is no Robot.
- `-Duser.language=de` (also `en`, `es`, `fr`, `it`, `nl`) runs the app in that language.
  The app follows the system's language and has no language setting of its own;
  `relaunch <language>` switches a running trial.

Stop an instance with `quit` or, if it hangs, by the PID in `<folder>/pid`.

A `preferences.properties` that cannot be read is moved aside to
`preferences.properties.unreadable` and the instance starts afresh; if it cannot be
written (a folder in its place), what the app remembers is kept in memory only, and
the log says so.

## Isolation

In a trial nothing of the user's own data is read or written:

- What the app remembers (settings, the game in progress, puzzle rating and recent
  puzzles, opening progress, the last game setup) goes to
  `<folder>/preferences.properties` instead of the Java preferences (`FilePreferences`,
  the same `java.util.prefs` API, so `Settings` is unchanged). Every change is written
  at once.
- No file chooser opens: `nextfile <path>` says what the next one returns.
- No browser opens: the log says `browser: <address>` instead.
- The app is silent; the state's `sound` line says what it would have played.
- The log goes to `<folder>/log` (and the console as usual).
- JavaFX itself keeps no window positions, and the trial writes nothing else.

This was checked with `defaults export` of `com.apple.java.util.prefs` (where Java keeps
its preferences on macOS), of `net.java.openjdk.java` and of the app's own domains
before and after trials that played games, opened and resized every window, imported
and exported games and switched languages: identical.

A second run with the same folder takes up the first one's game and settings and carries
out only the commands added after it started (its state file shows how many were done).
Start with an empty folder for a fresh app.

The physical board's Bluetooth connection is not part of the isolation: the connect
button scans for real boards, as it does outside a trial.

## Commands

The app carries out the lines appended to `<folder>/command`, one every 50 ms, on the
FX thread, as a player's actions. Only complete lines (ending in a newline) are read.
Empty lines and lines starting with `#` are skipped. A path that is not absolute is in
the trial's folder.

The commands go through the user interface: board moves are clicks on the board, menu
items and buttons are fired as a click fires them, keys are key events sent into the
window. A command that opens a modal dialog (New Game, a confirmation, the promotion
picker) waits in it as the app's own code does, and the trial goes on meanwhile: the
next command answers the dialog. The state's `waiting` line shows such commands. While
a modal dialog is open, a command for a window behind it (a board move, a menu item, a
click into the main window) is refused with an error, as a player could not reach it
either.

### Naming windows and controls

A **window** is `main`, `top` (the newest window that is not a popup; also what an
omitted window means), `popup`, `#n` (numbered as in the state's `window` lines), or its
title: as shown or in English, exact, then its beginning, then a part of it (`Help`
finds "MoveAPiece Help", also in German as "MoveAPiece Hilfe").

A **control** in a window is found by:

- a text: its shown text, accessible text, tooltip or prompt, as shown or in English
  (the English text of the message whose translation is shown), exact before
  beginnings; case, mnemonics and a trailing colon or ellipsis do not matter;
- `@key`: the text of that message key in the language the app runs in;
- `#id`: its id;
- `Type:n`: the n-th shown node of that class, from 0 (`Slider:0`, `TextField:0`,
  `ListView:0`);
- with `@n` appended, the n-th match, from 1 (`e4 @2`).

Only shown nodes count. `tree <window>` lists what is there.

Where a command takes a window, it is written `window|...` and may be left out.

### The board

| Command | What it does |
|---|---|
| `move e2e4`, `move e2-e4`, `move e7e8q` | clicks the from and the to square of the main board; with a piece letter (q r b n) it also picks that piece in the promotion picker, before the next command runs |
| `tap e4` | one click on a square |
| `drag e2 e4` | press on one square, drag, release on the other, and the click JavaFX adds on release: the piece is dragged to its square, as with the mouse |
| `promote q` | picks the piece (q r b n) in the open promotion picker |

### The user interface

| Command | What it does |
|---|---|
| `menu <item>`, `menu <menu> > <item>` | fires a menu item, as shown or in English: the overflow menu (`menu More > Progress`, `menu Import PGN`), context menus, menu buttons; the menu's enabled states are brought up to date first, a disabled item is refused |
| `click [window\|]<control>` | a button, check box, radio button or toggle is fired (and takes the focus as on a click); any other node gets a mouse press, release and click at its middle (move list cells, list rows, labels with a click action) |
| `doubleclick [window\|]<control>`, `rightclick [window\|]<control>` | the same with two clicks, or with the secondary button |
| `set [window\|]<control>\|<value>` | slider: the number (as a drag: changing, value, released); check box or radio/toggle button: `on`/`off`; text field: the text; combo box, choice box, list: the item by its text or `#n` (from 0) |
| `focus [window\|]<control>` | gives the control the keyboard |
| `keys [window\|]<keys>` | key presses into the window's focused node: pressed, typed, released; one key per tick, the line counts as done after the last. Plain characters are typed; `{esc}` `{bs}` `{del}` `{return}` `{tab}` `{space}` `{left}` `{right}` `{up}` `{down}` `{home}` `{end}` `{pgup}` `{pgdn}` `{f1}`..`{f12}`; modifiers: `{shift-tab}` `{shortcut-z}` (Command on macOS, Control elsewhere) `{cmd-shift-z}` `{ctrl-a}` `{alt-x}`; `{bar}` `{lbrace}` `{rbrace}` for the characters `\|` `{` `}`. Scene shortcuts work (`{shortcut-n}`, `{shortcut-z}`, the arrows through the moves) |
| `answer [window\|]<button>` | a button of the newest dialog (or the named window): by its text as shown or in English; JavaFX's own `OK` `Cancel` `Yes` `No` `Close` `Apply` also in English in any language |
| `nextfile <path>` | the next file chooser (Import PGN, Export PGN) returns this file instead of opening; the state's `filechooser` line says what was asked |
| `nofile` | the next file chooser is cancelled (also what happens without `nextfile`) |
| `endgame <key> [<fen>]` | endgame training with that endgame (`kq-k`, `kr-k`, `kp-k-win`, `kp-k-hold`, `kq-kp-win`, `kq-kp-hold`, `lucena`, `philidor`, `kbb-k`, `kbn-k`), from the position of the FEN (the trainee to move) or, without one, from a new position |

### Windows

| Command | What it does |
|---|---|
| `close <window>` | as its close button does (a close request the window may refuse) |
| `minimize <window>`, `unminimize <window>` | minimizes the window to the Dock or task bar, or brings it back (the clock of a game stands while the main window is minimized) |
| `resize <window> <width> <height>` | the window's content size |
| `shot <window> <file.png>`, `shot <window>\|<file with spaces.png>` | the window's content as JavaFX draws it, at the screen's scale; a window behind others or in the background does not matter |
| `tree <window>[\|<file>]` | the window's node tree to `<folder>/tree.txt` (or the file): class, id, text, value, check state, accessible role, accessible text and help, tooltip, the text a screen reader is given, disabled, focused, bounds |

Windows open the way a player opens them: `menu Progress`, `menu Opening Library`,
`menu Help`, `menu Privacy Policy`, `menu Licenses`, `click New Game` (the New Game
dialog), a move to the last rank (the promotion picker), `menu Analyze Game` (the
report).

### The run

| Command | What it does |
|---|---|
| `sleep <ms>` | waits before the next command (the engine thinks meanwhile) |
| `watchdog reset` | the state's `mainthread` figure starts over |
| `relaunch [<language>]` | quits and starts the app again with the same command line and folder, optionally in another language; the new process carries out the commands after this one (its PID is in `<folder>/pid`, its output in `<folder>/console.log`) |
| `quit` | quits the app as closing its window does |
| `state` | does nothing; the state is written after it |
| `appearance` | refused: the desktop app has no dark mode |

## The state file

`<folder>/state` is written after every command and once a second, through a temporary
file, so it is never half written. One `key: value` per line:

- `trial`, `pid`, `language`
- `commands`: the command lines taken up so far, to wait on (a command waiting in a
  dialog it opened counts; a `keys` line counts once its last key is pressed);
  `waiting`, `keys`: what is still under way
- `last`, `recent`: the latest commands with their outcome (`ok`, what was done, or
  `error: ...` with the reason, such as the windows or menu items there are); `error`:
  the last error, also an uncaught exception in the app
- `mainthread`: the longest time the FX thread took to get to a beat posted every
  20 ms, and the last one, and how many times it was stuck for more than 2 s; each such
  stall writes the FX thread's stack to `<folder>/stall`
- `filechooser`, `sound`, `log` (the last warning logged)
- `window`: every open window with its kind (main, window, dialog, menu, popup,
  tooltip), modality, title, content size and focus; `dialog`: a dialog's header,
  content and buttons; `texts`: what a window other than the main one shows
- `focus`: the focused node of the topmost window
- `event`: windows opened (with their text) and closed lately, also short-lived ones
  such as a notification
- from the app: `mode`, `opponent`, `player`, `fen`, `start`, `moves` (with moves
  ahead that can be redone), `ply`, `tomove`, `outcome`, `engine` (ready, thinking,
  analysing), `maia`, `strength`, `maiarating`, `status`, `info`, `note`,
  `clock` (none, or both sides' time in ms, which side runs, which ran out),
  `evaluation`, `hint` (the move shown on the board and the alternatives), `board`
  (orientation, whether it takes moves, the selected square), `buttons` (enabled
  states), `endgame` (the chosen endgame, how the one on the board stands, the
  endgames done), `puzzle`, `training`, `progress` (puzzle rating and opening lines),
  `lastsetup`, `physicalboard`

## Example session

```sh
T=/tmp/trial-1
c() { printf '%s\n' "$@" >> $T/command; }

c 'move e2e4'                      # Stockfish answers
c 'sleep 2000'
c 'click Show evaluation'
c 'click Hint'
c 'shot main board.png'

c 'click New Game'                 # opens the dialog; the next lines answer it
c 'set Human vs Maia|on'
c 'set Play Black|on'
c 'answer Start'
c 'set Slider:0|1900'              # Maia's rating

c 'menu More > Progress'
c 'shot Progress progress.png'
c 'close Progress'

c 'nextfile games/short.pgn'
c 'menu Import PGN'
c 'answer Replace'                 # the confirmation, if a game was in progress
c 'move b7a8q'                     # promotion with the picker answered
c 'keys {shortcut-z}'              # undo
c 'keys {left}{left}'              # back through the moves
c 'menu Analyze Game'
c 'sleep 8000'
c 'answer OK'

c 'click New Game'
c 'set Opening Trainer|on'
c 'focus TextField:0'
c 'keys Sicil'
c 'set ListView:0|#0'
c 'answer Start'

c 'tree main'
c 'relaunch de'                    # the same game, now in German
c 'quit'
```

To wait for a command, compare the state's `commands:` with the number of lines in the
command file.

## What the trial does not do

- The overflow menu's popup is not shown; `menu` fires its items directly, after the
  same update of their enabled states that showing the menu makes.
- Events are delivered to the scene, not through the operating system: the trial does
  not test the native window system, such as which window the system makes key.
- No native file chooser opens, so it is not tested itself.
- The desktop app has no dark mode and no language setting, so there is nothing of
  either to switch at run time (languages go through `relaunch`).
