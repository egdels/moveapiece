# Privacy Policy

*MoveAPiece for Android and desktop (Windows, macOS, Linux). Effective
2026-12-17. Both apps show this text in their menu.*

## Who is responsible

MoveAPiece is free software developed and published by Christian Kierdorf
as a private, non-commercial project. The source code is at
https://github.com/egdels/moveapiece. Questions about this policy go to the
project's issue tracker at https://github.com/egdels/moveapiece/issues or
to the contact e-mail address shown on the app's Google Play listing.

## The short version

MoveAPiece does not collect, store, transmit, sell or share any personal
data. There is no account, no analytics, no crash reporting, no
advertising, no tracking and no telemetry. The Android app does not have
the Internet permission, so it cannot send anything anywhere; the desktop
app never opens a network connection either.

## What the app stores on your device

- **Settings**: the last game setup (opponent, colour, strength, opening,
  puzzle difficulty, and the ticks of the New Game dialog: Chess960, move
  hints, variations, an opponent that may leave the line), whether the
  evaluation is shown and which type of board was connected last. On Android they are in the app's private
  storage, on the desktop in the operating system's user preferences.
- **Puzzles**: your puzzle rating, how many puzzles you have played and
  which ones you played recently, so the next puzzles fit your level and
  do not repeat soon. Also a puzzle you left unsolved for a game or
  the trainer - which puzzle, how far you got and whether it was
  already counted -, so it comes back when you start puzzles again; it
  is deleted then. Stored next to the settings.
- **Opening trainer**: for each opening line you have drilled and the
  colour you had, how many drills in a row (up to three) you played
  without a mistake - or only that you have drilled it -, so the app can
  show what you know and bring up the other lines more often. No dates and no moves. Stored next to the settings;
  the Progress page in the menu shows it and can erase it, as it can
  reset the puzzle rating.
- **Endgames**: which endgame you trained last, which of the ten you
  have done, and the endgame on the board - its starting position and
  your moves -, so it comes back when you start endgames again. No
  dates. Stored next to the settings; the Progress page shows the
  endgames done and can erase them.
- **The game in progress**: its moves, opponent and colour, the opening
  line you are training and how far you got, or the puzzle you are
  solving, so it picks up where it was when you open the app again. For a
  game imported from a PGN file this includes the names, event, site,
  date and result the file gave it. It is stored next to the settings and
  deleted when the opening line ends or a new game replaces it; the
  desktop app also deletes a finished game, the Android app keeps it until
  the next one so that it can still be analysed. After a puzzle only
  puzzle mode itself is kept, so the next start goes on with a new puzzle.
- **The chess engines' network files**: on Android, the networks of
  Stockfish and Maia are unpacked from the app into its private storage
  when they are first needed.
- **Games you export** in PGN, only when you ask for it: as a file where
  you choose to save it, or on Android handed to the app you pick in the
  system's share dialog.

Nothing else is written. Uninstalling the Android app removes its settings
and files; exported games stay where you put them. The Android system
may include the app's settings, progress and saved game in a device backup you have set up with
Google, under the terms of that backup service, not of MoveAPiece.

## What the app reads

- **PGN files you import**, only the file you pick in the system's file
  picker.
- **Your electronic chess board**, if you connect one: the positions of
  the pieces, the board's buttons and its battery level, and the times of
  a DGT clock on a DGT e-Board's cable, over Bluetooth or, for a DGT
  e-Board, over USB. This is used only to play the game on
  screen. To find a DGT e-Board on classic Bluetooth, the app looks at the
  names of the devices paired with your phone or computer; it keeps none of
  them.
- **A photo of your board**, on Android and only when you take one to
  take a position over from a DGT Pegasus. It is read on the device and
  not kept.

## Android permissions

MoveAPiece declares these permissions and nothing else. The Bluetooth
permissions are requested only when you connect a board, the camera only
when you photograph a board; if you never do, no permission is requested
at all.

- `BLUETOOTH_SCAN` and `BLUETOOTH_CONNECT` (Android 12 and later): to find
  and talk to a DGT Pegasus, a Chessnut or a DGT e-Board on Bluetooth. The scan is
  declared as never being used to derive location.
- `BLUETOOTH` and `BLUETOOTH_ADMIN` (Android 8 to 11): the same, for older
  Android versions.
- `ACCESS_FINE_LOCATION` (Android 8 to 11 only): Android up to version 11
  requires this permission before an app may see Bluetooth scan results.
  MoveAPiece does not determine, store or use your location.

- `CAMERA`: to take a position over from a DGT Pegasus by photographing
  the board, since that board cannot tell which piece stands on a square.
  The photo is read on your device by a network that is part of the app,
  held in memory until you have confirmed the position, and not stored or
  sent anywhere.

A DGT e-Board on USB needs no permission of its own: when you plug it in
or connect it, Android asks you whether MoveAPiece may use that one board.

There is no Internet, storage, microphone, contacts or phone
permission. On macOS the system asks once for Bluetooth access, for the
same purpose, when you first look for a board. On the desktop, a DGT
e-Board is reached through the computer's serial ports, which the app
lists only when you look for a board.

## Third parties

The chess engines Stockfish and Maia and the network that reads a photo of
a board are part of the app and run entirely on your device. The ONNX
Runtime library that runs the two networks comes with
telemetry of its own; MoveAPiece switches it off on every platform, and on
Android the permissions it would need are removed. The app contains no
third-party SDKs for advertising, analytics or crash reporting, and no
data is shared with anyone.

## Children

MoveAPiece is a chess app for everyone. It collects no data from anyone,
of any age.

## Changes

This policy changes only if the app's behaviour changes. Each change is
noted in `CHANGELOG.md` and the effective date above is updated. The
current version is always at
https://github.com/egdels/moveapiece/blob/main/PRIVACY.md.
