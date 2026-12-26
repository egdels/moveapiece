# Changelog

All notable changes to MoveAPiece, for the Android app and the desktop app
(macOS, Windows, Linux) alike. The Android store entry for each release is the
matching file in `fastlane/metadata/android/en-US/changelogs/`.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/);
versions follow [Semantic Versioning](https://semver.org/). Release
candidates (`-rc`) and test tags are not listed.

## [Unreleased]

### Added

- On Android, "About MoveAPiece" in the menu: rate the app on Google Play
  (or, if it was installed from elsewhere, give the project a star on
  GitHub), open the website or the source code, report a problem; it also
  names the installed version. An installation from Google Play asks for a
  rating once, at the earliest after a week and ten successes such as a
  game won or a puzzle solved, and never during a game. The app still has
  no Internet permission: the links open in the browser or the store.

- "About MoveAPiece" in the menu of the desktop app: the project on GitHub,
  the website, reporting a problem, and the installed version. The links
  open in the browser; the app itself still opens no network connection.

### Changed

- In both apps, the privacy policy and the licenses are under "About
  MoveAPiece"; on Android the menu now fits on a phone's screen.

## [1.15.0] - 2026-12-22

### Added

- Endgames, in both apps: New Game sets a position of one of ten basic
  endgames to play against Stockfish at full strength - the mates with
  queen, rook, two bishops and bishop and knight, king and pawn, queen
  against a pawn on its seventh rank, the Lucena and the Philidor
  position; which one is chosen in the New Game dialog. The app says what
  is to be done (checkmate, win, or hold the draw) and whether it was; a
  draw counts as held after 30 moves if Stockfish sees no win then. "Try Again" sets the same position once
  more, "New Position" another one of the same endgame. The hint shows
  Stockfish's move; an endgame done with it does not count. The Progress
  page lists the endgames done and can reset them.
- A DGT e-Board on USB connects without a cable to the device or
  computer through a [Chessconnect Adapter](https://chessconnect.de/chessconnect-adapter/)
  on the board's port; the adapter appears in the list of boards, in
  both apps. Thanks to @rebefede81-bit for testing it with a
  real adapter, board and DGT3000
  ([#4](https://github.com/egdels/moveapiece/issues/4)).

### Changed

- Android: in landscape the New Game dialog shows the opponents in two columns, so that all of them and the current choice are on screen without scrolling.
- Maia now runs on the NCNN library, built from source with each app,
  instead of ONNX Runtime; in the Android app the reading of a position
  from a photo does too. Maia plays the same moves and a photo is read as
  before. The Android download is about 11 MB smaller, the installed
  desktop app about 15 MB.
- Desktop: the app no longer starts itself a second time to switch off
  ONNX Runtime's telemetry; that library is gone from both apps.
- Android: Maia's network is read straight from the app and no longer
  copied into its storage; the copy earlier versions made is deleted.
- Building the Android app needs the cmake version named in
  `app/ncnn.gradle`; with another one the build stops, unless
  `-PncnnAnyCmake` is given.
- Privacy policy: names what endgame training stores, NCNN in place of
  ONNX Runtime, and that Maia's network is no longer unpacked on Android.

### Fixed

- DGT3000: when the clock answers a new time with an unexpected code but
  shows it all the same, the app no longer sends the time again and waits
  1.5 seconds before the clock's next message.

## [1.14.0] - 2026-12-17

### Added

- Analyze Game, in both apps: the report says which of the mistakes it
  lists were avoidable and which were hard to see. Maia estimates how many players
  would have found a good move: players of Maia's rating in a game against
  it, otherwise players rated 1500 on Lichess. "Practice Mistakes" starts
  with the avoidable ones and usually says after a solution how many
  players find a good move there. Not for Chess960 games.
- Android: a DGT3000 or DGT XL on the cable of a DGT e-Board shows the
  game's times and the engine's move until it is made on the board. The
  app's clock stays the one that counts.

### Changed

- In a game with a clock, in both apps, Maia takes its time like a person:
  quick where the move is clear, longer where it is not, and faster when
  its time runs short. Without a clock it answers as before.
- In a game with a clock on a connected board, in both apps, neither clock
  runs for up to 5 seconds while you make the engine's move on the board;
  then yours does. Before, the engine's clock ran until the move stood on the board.
- Desktop: in a game against Stockfish or Maia the report lists your
  mistakes only, as on Android; the opponent's are marked in the move
  history.
- Practice Mistakes: a mistake on the game's first move now accepts other
  good moves too, like every other mistake.
- Privacy policy: names Maia's network file next to Stockfish's, and the
  times read from a DGT clock on a DGT e-Board.

## [1.13.0] - 2026-12-15

### Added

- DGT e-Boards, in both apps: the classic DGT boards connect over USB or,
  once paired, over classic Bluetooth. The board recognizes every piece, so
  a position set up on it can be taken over; it has no lights, so the
  opponent's reply and the squares to put right are shown on the screen.
  On Android, plug the board in (with an OTG adapter) and allow the app to
  use it; boards with an FTDI, CH340/CH341 or CP210x chip and standard USB
  serial devices are recognized. On the desktop, such boards appear at the
  top of the connect list. Thanks to @rebefede81-bit for testing it on a
  real board ([#4](https://github.com/egdels/moveapiece/issues/4)).
- A clock for games against Stockfish or Maia and between two players,
  in both apps, chosen in New Game (5, 10 or 30 minutes, or 15 minutes
  plus 10 seconds a move) and kept for the next game. "No clock" stays
  the default. Against an engine your time runs from your first move
  whenever it is your turn, also at an earlier position; with a
  connected board the engine's time runs until its move is made there.
  Between two players the clock stands at an earlier position. It also
  stands while the app is not in front or its window is minimized. Who
  runs out of time loses, or draws if the other side cannot mate. An
  exported game names its time control.

### Changed

- Desktop, macOS: the app asks for the Bluetooth permission only when you
  look for a board, no longer at start.
- Desktop: the packages are about a quarter smaller, around 140 MB instead
  of 190 MB.
- Privacy policy: says what the app reads from a DGT e-Board on USB or
  classic Bluetooth, and that Android asks before the app may use a USB
  board.

## [1.12.0] - 2026-12-09

### Added

- Analyze Game, in both apps: a game that followed one of the Opening
  Trainer's lines - continued from a drill, imported or simply played that
  way - is recognised from its moves. The report names the line and its last
  move and says where your first mistake after it came, or that there was
  none.

- Opening Trainer, in both apps: the app remembers which lines you know. A
  line is solid after three drills in a row without a mistake and without
  move hints; a wrong move or one played for you with Redo starts the count
  again (taking a move back does not), and the completion dialog says how
  the drill counted. A drill that Maia leaves counts what you played up to
  there. With "Play variations",
  lines that are not solid yet come up three times as often as those that
  are. Drills with move hints are practice and do not count.

- Progress, a new page in the menu of both apps: your puzzle rating and the
  number of puzzles played, and for each opening and colour whether its main
  line is solid - or, with "Play variations", how many of its variations are.
  Each of the two can be reset there.

- Opening Trainer, in both apps: every one of the 20 openings now has
  several variations, 103 lines in all. With "Play variations" ticked in New
  Game each drill takes one of them, another one than last time, and shows
  its name as soon as the other side's choice is on the board; your own
  moves stay unambiguous, there is one right move in every position. The
  variations differ by the colour you train. "Repeat" at the end drills the
  same line again, New Game a new one. Off by default: without the tick the
  trainer drills the opening's main line as before. The Opening Library
  shows the variations of an opening.

- Opening Trainer, in both apps: with "Opponent may leave the line (Maia)"
  ticked in New Game, the other side plays like a human opponent. Once the
  opening is on the board, Maia at the rating last chosen for it sometimes
  plays another common move instead of the line's move. The game then goes
  on against Maia, with a short note and no dialog; New Game offers the line
  again. Off by default: without the tick the trainer plays the line as
  before. On an electronic board the move Maia plays instead is shown like
  any engine move.

- Puzzles, in both apps: a puzzle left unsolved for a game or the trainer
  waits, unrated, and comes back when you start puzzles again, also after
  a restart.

- Desktop: in the promotion dialog a key chooses the piece - its letter in
  the app's language or in English - and Enter takes a queen.

- Desktop: the Opening Library's search finds the variations too, by their
  names in the app's language or in English, and opens the opening on the
  variation found.

- Desktop: screen readers describe the board (pieces, last move, a marked
  move and a king in check), say which move of the history is the current
  one, and name the strength sliders; the Stockfish slider steps by 50 Elo.

- Desktop: a piece can also be dragged to its square. Esc stops the game
  analysis; Esc and Cmd+W (Ctrl+W) close the Progress page and an opening's
  preview too.

- Desktop: screen readers say the grade of a move in the history in words
  ("blunder"), what a score beside it is, and which opening and colour a
  status on the Progress page belongs to.

### Changed

- Analyze Game: the moves of a recognised opening line are no longer graded.
  They do not show up as inaccuracies (2.f4 in the King's Gambit did), do not
  count in the average loss and are not offered under "Practise mistakes".
- Opening Trainer: without an electronic board connected, a wrong move
  tapped on the screen is now shown briefly and taken back, as in the
  puzzles, instead of being ignored without a sign.
- Tactics puzzles: the bundled set has grown from about 4,600 to about
  20,000 puzzles, and a puzzle now comes back after 1,000 others at the
  earliest instead of 500.

- Move history, in both apps: a table with one row per move number, White's
  and Black's moves side by side, in a larger font. The move of the position
  on the board stands on a filled background, and the list follows it when
  you step back and forth.

- Against Stockfish or Maia, a tap or click on a move of the history shows
  exactly that position, with only that move marked; before, it went on to
  the opponent's reply. A position with the opponent to move is only shown:
  Redo or another move of the history leads on, and the opponent does not
  search a new move there. With an electronic board, making the reply it
  played then leads on as well; any other move for the opponent is shown as
  a deviation.

- While an earlier position of the game is on the board, the status line
  says so ("Earlier position"). In the desktop app the left and right arrow
  keys go through the moves one by one.

- Android: a tap anywhere in a row of the move history counts for a move
  of that row, not only one on its letters, and the rows stand a little
  further apart.

- Move history, in both apps: with "Show evaluation" switched on, the
  engine's score stands beside each row as the game goes on. After "Analyze
  game" every row has its score, and the moves the analysis graded carry
  their mark (?!, ?, ??) in the list.

- Analyze Game, in both apps: it always covers the whole game, also when an
  earlier position is on the board, and so does the PGN export. While it
  runs, the board and the move buttons wait; a tap or click on its progress
  line cancels it. A missed or slower mate no longer counts as a loss of
  hundreds of pawns, and the report says "1 mistake" and "2 mistakes" in
  every language, with the language's decimal separator.

- Both apps: moves are written with the language's piece letters (for
  example Sf3 in German), in the move list, the report, the hints and the
  opening names. PGN files keep the English letters.

- Both apps: a draw says why (stalemate, repetition, fifty-move rule, no
  mate possible). A puzzle says which colour you play before the first move,
  confirms a correct move, and the notice after a wrong move stays a little
  longer.

- PGN, in both apps: files in other encodings (UTF-16, Windows-1252) are
  read, an imported game keeps its players, event, date and result, also
  after a restart, and the app asks before an import replaces a game in
  progress. Android can save the game as a PGN file.

- Hints, in both apps: "Also good" lists only moves about as good as the
  best one; their score, shown with the evaluation on, is from White's side.

- Opening Trainer: move hints are off by default, and their checkbox says
  that drills with hints do not count. The trainer's opening stays chosen
  for the next start whatever is played in between. Its progress counts
  moves, not half-moves.

- Terms are the same in every language across the apps and the help (for
  example "Neue Partie" in German).

- Android: the board's file and rank labels are drawn in the other square's
  colour again, as in the desktop app, in the larger bold type.

- PGN import, in both apps: moves in long notation (e2-e4), files with
  moves only and comments that begin with a semicolon are read. A comment
  or variation that is never closed no longer hides the rest of the file:
  the game is read up to there, and the app says so.

- Practice Mistakes, in both apps: a mistake on the game's very first move
  is practised too, from the starting position.

- Puzzles, in both apps: skipping a puzzle keeps the change of your rating
  in sight on the next puzzle.

- Stockfish, in both apps: when it stops, it is started again by itself,
  and an analysis or hint it broke off is taken up again; if it stops once
  more, your next move or Undo tries again too, not only New Game, and the
  status line says why evaluation, hint and analysis are missing.

- Desktop: export suggests a file name in the app's language; the window
  no longer shrinks below the size its controls need; the Privacy Policy
  and the Licenses open side by side; long move numbers fit in the move
  list; the Opening Library's board gives way in a low window; long options
  in the New Game dialog wrap.

### Fixed

- Opening Trainer: Redo that plays the last move of a line now ends the
  drill with its dialog, instead of leaving the finished line on the screen.
- Desktop, French: the battery warning of a DGT Pegasus and the message
  about a file that cannot be written show their values again instead of
  "{0}" and "{1}".
- German: the London System is called "Londoner System".

- Desktop app: stepping back while the engine was thinking and then forward
  again to the end of the game with Redo left the engine silent; it now
  moves.

- DGT Pegasus: the squares to put right went dark at once when the app did
  not take a move made on the board.

- Android: the app no longer closes when it is left or its theme, font size
  or language changes while an engine is thinking. A finished game, the
  analysis marks and open dialogs survive these changes and a restart.

- Both apps: a PGN file with an impossible position (no king, castling
  rights without a rook) is refused with a message instead of closing the
  app or playing an impossible game. A knight against a knight, or two
  knights against a bare king, are no longer called a draw.

- Android: TalkBack can read and play the board, and moves are spoken as
  words. Without Bluetooth switched on, the app asks to switch it on.

- Desktop app: Maia's mating move shows the game-over dialog, and the
  dialog no longer comes back when you step through a finished game. Undo or
  Redo while the engine is thinking no longer leaves it silent. An engine
  that cannot start says so until New Game tries again. Board errors are
  described in words, and the board search says when it found nothing.

- Positions, in both apps: a position with more pieces than a game can
  bring about, or with a check no move can give, is refused; very large
  move counters in a FEN no longer stop Stockfish.

- PGN import, in both apps: a header line inside a comment no longer starts
  a new game, and the Result header is taken from the moves when it is
  missing or invalid.

- Engine lines, in both apps: the best moves of a search are handed out
  only as a whole round of one depth, so hints and the analysis no longer
  mix scores of different depths.

- Scores that round to zero are written without a sign (0.0, not -0.0).

- Desktop: setting up a position from the board refuses one that cannot be
  played instead of starting from it.

- PGN import, in both apps: the game list of a file with moves only shows
  each game's first moves and result instead of "? – ?", and two entries
  that would read the same are numbered; a player's name quoted in a
  comment no longer names the game. In such a file a second game on the
  same line, or after a comment never closed, is no longer lost. A FEN
  that is no FEN at all is reported as unreadable, and an en-passant
  square no pawn can have left is dropped.

- Opening Trainer, in both apps: the dialog at the end of a drill that does
  not count (taken up again after a restart, or played again) says so. A
  drill saved before your first move, with no wrong move made, counts when
  taken up again; one saved after a wrong first move ends as a drill with
  a mistake. Progress writes a count of variations as "1 of 3 solid".

- Android: turning the Opening Library preview from landscape to portrait
  no longer closes the app; the Continue Freely dialog keeps the chosen
  opponent and strength when the device is turned.

- Android: Maia loads on phones with little memory per app, where it
  closed the app before (also at every start after it); the puzzle
  difficulty choices stand under each other when
  they do not fit side by side; the game list of a PGN file keeps its place
  when the device is turned; a second quick tap on New Game opens no second
  dialog; up to Android 11 the app says why it asks for location access; a
  board made smaller is centred, also when the status takes two lines at
  the start; changing language and font size quickly one after the other
  no longer closes the app.

- Both apps: with nothing to take up, the app starts with the last New Game
  setup, a drill or puzzles included; a puzzle's hint stays marked after a
  wrong move; the analysis no longer grades the best move as an
  inaccuracy when two searches disagree a little; the last move of a
  finished game shows the final position's score (mate, or 0.0 for a
  draw), and a move that stalemates instead of mating is named a blunder
  at once; an imported game without a date is exported with the date
  unknown instead of today's.

- Puzzles and Practice Mistakes, in both apps: a connected electronic board
  rests while they are played on the screen - its lights stay dark and it
  no longer asks for the starting position; a line on the screen says so.

- PGN import, in both apps: games without tags that follow a tagged game in
  the same file are read as games of their own; a comment of several
  paragraphs after a game's result stays with that game.

- Puzzles, in both apps: after resetting the puzzle rating, a puzzle on the
  board, waiting or taken up after a restart no longer claims to count as
  lost.

- Analyze Game, in both apps: a move that turns a won game into a lost one
  counts as the decisive loss of ten pawns, not twenty.

- Stockfish, in both apps: an engine that hangs or sends a move that is not
  legal is treated as failed and started again, instead of leaving the game
  stuck.

- Desktop: Import PGN asks before replacing a game that was stepped back to
  an earlier position; a game of more than about 800 moves is kept across a
  restart; Hint or Analyze Game counts as your action for Stockfish's
  restart.

- Desktop: a file that cannot be read or written is reported with a reason
  in the app's language; OK, Cancel and Close are in Dutch too; the New
  Game dialog no longer cuts off the move hint option; the trainer's
  opening search finds English names and variations as the Opening Library
  does, and a variation found by its name is drilled itself, shown openly
  also after a restart; after Hint, the
  keyboard focus goes to the board, not to Connect Board; the game list for a
  file of several games keeps its width with long names; a Progress page
  left open shows a finished drill at once and keeps its place after a
  reset; Practice Mistakes sits at the left of the analysis report's
  buttons; screen readers say mate scores in words; a variation of the
  other side found by name leads to its opening; the game list numbers each
  game once and its prompt wraps; a drag starts only from the piece pressed;
  a very long imported
  game keeps its result after a restart; Help, Privacy Policy and Licenses
  scroll with the keyboard; an export into a missing folder says so.

- Desktop: the Progress page shows a solved puzzle or a finished drill at
  once, opens at its top, and keeps its status words readable; it, the
  Opening Library and the help pages have a minimum size, and the main
  window grows its minimum with longer texts.

## [1.11.0] - 2026-11-26

### Added

- Android, DGT Pegasus: a position set up on the board can be taken over by
  photographing it. The app reads the pieces from the photo, shows the
  position for checking and correcting, and keeps no photo.

### Changed

- Practising mistakes: a mistake completed without a clean solution now
  says "Mistake practised" instead of "Puzzle finished".

## [1.10.0] - 2026-11-10

### Added

- Tactics puzzles, in both apps: "Puzzles" in New Game sets positions from
  real games in which one move or a short sequence wins material or mates,
  about 4,600 of them from the free Lichess puzzle database.
  - The app makes the opponent's move, then you find the best reply; any
    move that mates solves the puzzle. A wrong move is shown briefly and
    taken back. Hint marks the piece to move, Show solution plays the rest.
  - A puzzle rating starts at 1200 and adapts after every puzzle, fast at
    first; the next puzzle is picked close to it, and Easier / Normal /
    Harder in New Game shifts that by about 300 points. Recently played
    puzzles do not come back soon. A puzzle solved without a wrong move,
    hint or the solution raises the rating; one left unsolved counts as not
    solved.
  - After a clean solve the next puzzle follows by itself. A puzzle in
    progress is kept when the app is closed.
  - Electronic boards are not used for puzzles yet; the Chessnut's NEW
    GAME button starts the next puzzle (twice while a puzzle is unsolved).
- Practise your mistakes, in both apps: after Analyze Game, "Practise
  mistakes" sets each mistake and blunder of the game as a puzzle - the
  position before the opponent's last move, that move, then you find a
  better move than the one played. One of the engine's three best moves
  counts too if it is within half a pawn of the best, and any move that
  mates. Against Stockfish or Maia only your own mistakes, in a game
  between two players or an imported one both sides'. Nothing counts for
  the puzzle rating; "Next mistake" moves on at any time, and "Back to the
  game" puts the game back as it was.

### Changed

- The privacy policy names the puzzle data the app keeps on the device:
  the puzzle difficulty, rating and count, the recently played puzzles and
  a puzzle in progress.
- Analyze Game searches the positions of mistakes and blunders a second
  time for the engine's three best moves (for practising mistakes), which
  takes a few seconds longer; the grades are unchanged.
- Export PGN is not offered during puzzles, where the board holds a
  puzzle's position rather than a game.

## [1.9.0] - 2026-10-26

### Changed

- Maia castles in Chess960 about as often as human players of its rating,
  in roughly a third of its games instead of under a fifth, at unchanged
  strength.
- Maia varies its openings in standard chess: in a new game it picks its
  first two moves at random, weighted by how likely players of its rating
  are to play them, instead of always the same ones, and then plays as
  before. Measured without a
  noticeable loss of strength. Chess960 games and games continued from the
  Opening Trainer, the board or an import are not affected.

## [1.8.1] - 2026-10-21

### Fixed

- Android: the version from Google Play crashed when a game started. Play's
  automatic app protection changed the app in a way that broke it on
  Android 14 and newer. The F-Droid and GitHub builds were not affected.

## [1.8.0] - 2026-10-20

### Added

- Chess960: a checkbox in New Game starts every game against Stockfish, Maia
  or a second person from one of the 960 starting positions, picked at
  random; the app shows its number. Each new game, also one started with
  the Chessnut's NEW GAME button, gets a new starting position.
  - Castling: move the king onto its own rook. King and rook then stand
    as in standard chess, on g1/f1 or c1/d1. If no ordinary king move goes
    to g1 or c1, the king can also be moved there directly. With the king
    selected, the rook gets a green dot for castling; the help explains it.
  - Electronic boards: set the pieces up as on the screen; the squares
    that differ light up until they match. Castle as the FIDE rules
    recommend: lift the king, move the rook, put the king down. The
    Pegasus cannot see a castle in which king and rook only swap squares;
    make that one on the screen.
  - Hints, the blunder warning, the evaluation and the game analysis work
    in Chess960 as in standard chess; a hint to castle shows the king's
    destination square.
  - PGN export writes the variant and the starting position; PGN import
    reads Chess960 games, also as Fischer Random.
  - Maia learnt from standard games only. In Chess960 it predicts human
    moves somewhat less well, mostly in the first moves, but stays a
    human-like opponent. The opening trainer stays standard chess.
- Help and Privacy Policy in the menu, on Android and the desktop. The help
  is in all six UI languages and explains playing, the training and
  analysis features, PGN and the electronic boards; both texts are shown
  inside the app, so it stays offline. The privacy policy now also names
  who is responsible, what the app reads and stores, and every Android
  permission, as Google Play asks.
- Licenses in the menu of both apps: every open-source component the app
  contains, with its copyright and license, and the full license texts.
- The game in progress, opening training included, is kept when the app is
  closed and picks up where it was at the next start, in both apps. On
  Android it also survives the screen being rebuilt, for example when
  switching to dark mode or changing the font size or language; until now
  that started a new game. A finished game or a finished opening line is
  not kept. A connected board has to be reconnected afterwards.

### Fixed

- En passant: the capture played the sound of an ordinary move, and its
  destination was marked with a dot instead of the capture ring.
- Android: the status bar icons were white on the light background, and in
  landscape the toolbars of the opening library and preview stopped short
  of the camera cutout, leaving a strip. The toolbars now reach under the
  status bar and the cutout, and the main screen's status bar icons follow
  the light or dark theme.
- Android, dark mode: the Next button of the opening preview had dark
  purple text on green; text on the brand colours is now white in both
  themes. The links in the help, privacy policy and licenses and the moves
  in the move history were dark green on the dark background and hard to
  read; they now use lighter greens there.

## [1.7.0] - 2026-10-10

### Added

- Pegasus: the app says when the board reports its battery as low, and
  once the board reports it empty, the board line keeps saying so until the
  board goes off; from that point the board shuts itself down within a few
  minutes. The earlier warning waited for a combination of signals the
  board never sends, so it never appeared.

### Changed

- Blunder warning against Stockfish or Maia: only your own moves are graded
  now, and the note stays until your next move. Before, the opponent's reply
  could replace or clear it.
- Evaluation: the live evaluation, the blunder warning and the game analysis
  always use Stockfish at full strength, whatever strength you play
  against. With the evaluation switched on, Stockfish evaluates the position
  before it searches its own move, so its reply arrives about half a second
  later than before.
- Move list and PGN: a game taken over from the board with Black to move
  starts as "1... c6 2. Nf3" instead of counting Black's move as White's.
  The exported PGN of such a game carries the start position (SetUp and FEN
  tags), and PGN import reads them.

### Fixed

- Pegasus: a piece lifted or placed within the first seconds after
  connecting - between the board's first position report and its switch to
  move reporting - was never noticed, so a move started in that window hung
  until the piece was put back. The app now asks for the position once more
  after the switch.
- Pegasus, desktop: on checkmate the king's square only lit up once the
  game-over dialog had been dismissed; it now pulses as soon as the move is
  on the board.
- Evaluation: after an undo, a jump in the move list or a new game, the
  tail of a search that had already been replaced could show up as the
  evaluation or the grade of the new position.
- Game analysis: a game Black opened (position taken over from the board)
  had its moves attributed to the wrong side and numbered from White's move
  one.
- Hint: a hint the engine was still working on is dropped when another
  search starts instead of appearing later for a position that has moved on.
- Boards: a timer left over from a connection that had already been closed
  could still fire afterwards.

### Build

- The board bridges, the engine search flow and the grading logic are now
  shared between the Android and the desktop app (`core`), with JVM tests
  for the bridges, the engine process and the search flow. Compiler lints
  are on for the library modules; Error Prone and coverage reports run with
  `-Perrorprone` and in CI, and plain builds (F-Droid) stay unchanged.

## [1.6.0] - 2026-10-07

### Changed

- Chessnut: the board is quieter. Ordinary moves and captures no longer
  beep, the LEDs show them. A tone remains for check, two for checkmate,
  and a low one when a piece is put where it cannot go.
- Chessnut: while a game is under way, the NEW GAME button has to be
  pressed twice in quick succession to start over, so a bumped button no
  longer throws the game away. Before the first move and after the game
  has ended, one press is enough as before.
- Engine: Stockfish 19 instead of 18. It plays stronger and needs one
  evaluation network instead of two; the networks of the previous version
  are removed from the device on first start.
- Maia: the opponent now runs on Maia-3, the current generation of the
  model, which predicts human moves more accurately. One network covers
  every rating instead of one network per rating, and the ratings on offer
  now run from 800 to 2400 instead of 1100 to 1900. The Maia-3 network is
  licensed under AGPL-3.0, see `THIRD-PARTY-NOTICES.md`.

### Fixed

- Chessnut, "load position from board": a board with more pieces of a kind
  than promotions could have produced (for example a second queen next to
  all eight pawns) is turned down as an invalid position instead of being
  handed to the engine.
- If the engine process ends unexpectedly, the app now says so instead of
  waiting for a move that never comes.

### Build

- The Foojay toolchain resolver is gone from `settings.gradle`; F-Droid's
  source scanner rejects it, which stopped the 1.5.2 build there. Running the
  desktop app from Gradle with a JDK older than 22 needs an installed JDK 23
  again.

## [1.5.2] - 2026-10-02

### Changed

- Main screen (Android and desktop): six buttons for what you do every game
  (new game, undo, redo, flip, hint, board) and a "more" menu for the rest
  (opening library, PGN import/export, game analysis). The texts above the
  board are down to one line: training progress or engine strength, replaced
  briefly by the blunder warning when there is one. Android buttons show a
  tooltip on long-press; the board button is filled green while a board is
  connected.
- The evaluation display is now off until you switch it on; a stored choice
  still wins.
- Boards: there is no board type to choose any more. "Connect board" lists
  the devices in range, recognised boards first, and the app finds out
  whether the one you pick is a DGT Pegasus or a Chessnut by probing its
  Bluetooth services, trying the next candidate when the first does not
  match. On Android a Pegasus is recognised by its advertised UART service
  even after it has been renamed.
- Chessnut: messages name the model the board announces, e.g. "Chessnut Air
  connected". Air+, Pro and Go speak the same protocol as the Air and are
  listed alongside it; only the Air has been tested. The Move is not
  supported.
- Desktop: the "more" button is a plain button with a context menu, so its
  glyph sits centred.

### Fixed

- Android, landscape: the New Game dialog no longer hides the colour choice
  and the strength slider below the fold on short screens (phones, 7-inch
  tablets); it now lays out in two columns, opponent on the left and the
  rest on the right.
- Android, DGT Pegasus: disconnecting within the board's start-up sequence
  no longer leaves one "write failed" error per remaining init command
  behind, and a reconnect inside that sequence no longer starts a second,
  interleaved one.
- macOS: the app connects through a freshly created Bluetooth central and
  says why Bluetooth is unavailable instead of failing silently.
- Windows: a board that drops the link while its services are still being
  looked up no longer triggers a cascade of "service not found" / "connect
  failed" reports and a given-up reconnect; the next attempt starts clean.
  Boards advertising a random address now connect reliably. Error messages
  name the Bluetooth status. A second disconnect while already reconnecting
  no longer starts two reconnect timers.
- Linux: the same guard for the BlueZ transport, covered by a test against a
  fake BlueZ. Still unverified on real hardware.
- Linux, macOS: a second disconnect while already reconnecting no longer
  starts two reconnect attempts in parallel.

### Build

- Building from source on Windows: Visual Studio and MSYS2 are found
  automatically, so a plain terminal or IDE build works.
- Running the desktop app from Gradle no longer needs a separately installed
  JDK 23; the Foojay toolchain resolver provisions it.

## [1.5.1] - 2026-09-27

### Changed

- Android: the release build now removes unused library code (R8 shrinking),
  as requested in the F-Droid review. Smaller APK, no functional changes.

## [1.5.0] - 2026-09-26

### Added

- Chessnut Air support on Android and desktop, next to the DGT Pegasus
  (board type in the connect dialog). The board knows every piece, so
  captures and promotions are detected directly, a position set up on the
  board can be taken over, move sounds play on the board's speaker and a low
  battery is announced. On promotion the app tells you to swap the pawn for
  the promotion piece.
- The Chessnut's NEW GAME button restarts what was last played (same training
  line or same opponent) and closes any open dialog.
- The New Game dialog remembers your last choice (opponent, colour, training
  line, hints) and opens pre-filled with it.
- Pegasus: banner hints explain what the board cannot see: a capture swapped
  too quickly ("lift the piece on that square briefly") and a lifted piece
  without a legal move (naming its destinations, or why it has none).
- Desktop: a recording switch for board traffic.
- New `chessnut-core` module with the hardware-verified Chessnut protocol, a
  BLE sniffer under `tools/chessnut-sniffer/` and protocol notes.

### Fixed

- Pegasus: engine-move LEDs are re-asserted once, 800 ms after being shown
  (fixes guides that stayed dark).

### Build

- `appVersionCode` is spelled out in `gradle.properties` for F-Droid's update
  checker; the build fails if it disagrees with the value derived from
  `appVersion`.
- Documented DGT's answer on the developer key.

## [1.4.1] - 2026-09-25

### Fixed

- Pegasus, opening trainer: castling in a trainer line was reported as a
  board mismatch (the rook's squares lit up as wrong) as soon as it was
  shown.
- With a board connected, the move sounds for your move and the reply played
  at the same instant. The reply now sounds when it is actually played on the
  board, in the trainer and against the engine.
- Desktop: the "opening complete" dialog could not be closed with the
  window's close button.

### Internal

- The opening trainer's move flow lives in `core` as `TrainingFlow`, with
  tests for its board transitions.

## [1.4.0] - 2026-09-25

### Added

- Pegasus: if the board no longer matches the position, the app shows which
  squares differ, on screen and via LEDs, and waits until they are fixed
  before the engine or the trainer plays its next move.

### Fixed

- Pegasus: after the opponent's capture, the app could stop accepting moves
  if the captured and the capturing piece were swapped quickly.
- The opening trainer no longer stalls when a line starts with a piece in
  hand.

## [1.3.5] - 2026-09-23

### Fixed

- Windows: the Maia opponent could fail to start at all. The Java runtime
  bundled with the desktop app shipped a Microsoft C++ runtime too old for
  the ONNX Runtime library Maia runs on; the desktop app is now built with
  Temurin 25.
- If Maia's native library cannot be loaded, the app now reports the error
  instead of silently never making a move (Android and desktop).

### Changed

- Added `MAIA_PROVENANCE.md` describing where the Maia models come from;
  README, `AI_POLICY.md` and the F-Droid description brought up to date.
- Release workflow: re-pushing a tag updates the existing GitHub release
  instead of failing; desktop tests run in CI.

## [1.3.4] - 2026-09-19

### Added

- Maia now takes a brief, human-like pause before replying instead of moving
  instantly.

### Fixed

- Move-quality/blunder-check now also works during Maia games, not just
  against Stockfish.
- Android: in the New Game dialog, the White/Black colour choice was
  vertically misaligned.

## [1.3.3] - 2026-09-16

### Fixed

- Privacy: the bundled ONNX Runtime library (used for the Maia opponent)
  silently started its own telemetry on every launch, on Android requesting
  network access MoveAPiece itself never needed. Disabled on both Android
  and desktop; the app stays fully offline, no accounts, no telemetry.

## [1.3.2] - 2026-09-15

### Fixed

- Desktop: the Maia opponent still failed to start on Intel-based Macs
  running macOS 12; the 1.3.1 fix only covered macOS 13.3 and later.

## [1.3.1] - 2026-09-14

### Fixed

- Desktop: the Maia opponent failed to start on Intel-based Macs. ONNX
  Runtime is pinned to 1.23.2.

## [1.3.0] - 2026-09-13

### Added

- Maia, a human-like chess opponent that plays like a real person rather
  than a search engine, on desktop and Android. Choose its rating
  (1100 to 1900); Android uses the same slider style as the Stockfish Elo.

### Fixed

- Android: the New Game dialog could appear broken after rotating the
  device; open dialogs are now dismissed on rotation.
- Pegasus: disconnecting the board mid-setup could trigger spurious errors;
  pending init-sequence writes are cancelled on disconnect.
- `THIRD-PARTY-NOTICES.md` lists the dependencies that ship with Maia.

## [1.2.0] - 2026-09-12

### Added

- Redo button, mirroring undo's engine and training pairing.
- The move list is clickable: jump to any position.
- Game analysis can run anytime, not just after the game ends.
- The board can show file and rank coordinates (a-h, 1-8).
- The Pegasus board warns when its battery is critically low; battery status
  is only surfaced on connect or when newly critical, not on every 1 % drift.
- The move list auto-scrolls to the end on a new move or PGN import.

### Fixed

- An occasional incorrect evaluation after fast undo/redo (stale engine
  "info" lines from an abandoned search were discarded).
- Desktop: square macOS Dock icon while the app is running.

## [1.1.0] - 2026-09-08

### Added

- Desktop: DGT Pegasus board over Bluetooth LE on macOS, Windows and Linux,
  with a battery toast.
- Desktop: choose your colour against Stockfish; game mode, colour, opening
  and hints share one New Game dialog, as on Android.

### Changed

- Android: redesigned game screen. The board and action buttons stay fixed
  while only the move list scrolls, so a long game cannot push the buttons
  out of view; action buttons wrap to fit the screen width.

### Fixed

- Android: the board shifted when a move-quality hint appeared or
  disappeared.
- Desktop: the packaged app crashed at launch because the trimmed runtime
  was missing modules.
- Desktop: the opening trainer's "Continue freely" option never appeared
  after finishing a line as White.
- Windows: Pegasus discovery and a startup crash in the BLE bridge.

## [1.0.1] - 2026-09-06

### Fixed

- Android: the Pegasus board could fail to appear when scanning on
  Android 11 and earlier if the system location service was off (required
  by Android for Bluetooth LE scanning on these versions). The app now
  detects this and asks you to turn location on instead of scanning
  silently forever.

## [1.0.0] - 2026-09-05

Initial public release, for Android and for desktop (macOS DMG, Windows MSI,
Linux .deb).

### Added

- Local play against Stockfish or against a second human.
- Opening training with a fixed line library.
- Evaluation display, move-quality assessment, multi-line hints and
  post-game analysis.
- PGN import and export.
- Android: physical DGT Pegasus board via Bluetooth LE.
- Engine strength and evaluation display persist across restarts.
- Available in German, English, French, Spanish, Italian and Dutch.

### Build

- One source of truth for the app version; the Android `versionCode` is
  derived from it. The APK is split per ABI for smaller F-Droid downloads.
- Reproducible builds with a fixed debug keystore and a CI hash gate;
  release signing and a tag-triggered GitHub Release workflow that attaches
  the Android APKs and the desktop packages.
- Windows: move sounds were silent because of a malformed ID3 tag in the
  mp3 files.

[1.15.0]: https://github.com/egdels/moveapiece/compare/v1.14.0...v1.15.0
[1.14.0]: https://github.com/egdels/moveapiece/compare/v1.13.0...v1.14.0
[1.13.0]: https://github.com/egdels/moveapiece/compare/v1.12.0...v1.13.0
[1.12.0]: https://github.com/egdels/moveapiece/compare/v1.11.0...v1.12.0
[1.11.0]: https://github.com/egdels/moveapiece/compare/v1.10.0...v1.11.0
[1.10.0]: https://github.com/egdels/moveapiece/compare/v1.9.0...v1.10.0
[1.9.0]: https://github.com/egdels/moveapiece/compare/v1.8.1-rc1...v1.9.0
[1.8.1]: https://github.com/egdels/moveapiece/compare/v1.8.0...v1.8.1-rc1
[1.8.0]: https://github.com/egdels/moveapiece/compare/v1.7.0...v1.8.0
[1.7.0]: https://github.com/egdels/moveapiece/compare/v1.6.0...v1.7.0
[1.6.0]: https://github.com/egdels/moveapiece/compare/v1.5.2...v1.6.0
[1.5.2]: https://github.com/egdels/moveapiece/compare/v1.5.1...v1.5.2
[1.5.1]: https://github.com/egdels/moveapiece/compare/v1.5.0...v1.5.1
[1.5.0]: https://github.com/egdels/moveapiece/compare/v1.4.1...v1.5.0
[1.4.1]: https://github.com/egdels/moveapiece/compare/v1.4.0...v1.4.1
[1.4.0]: https://github.com/egdels/moveapiece/compare/v1.3.5...v1.4.0
[1.3.5]: https://github.com/egdels/moveapiece/compare/v1.3.4...v1.3.5
[1.3.4]: https://github.com/egdels/moveapiece/compare/v1.3.3...v1.3.4
[1.3.3]: https://github.com/egdels/moveapiece/compare/v1.3.2...v1.3.3
[1.3.2]: https://github.com/egdels/moveapiece/compare/v1.3.1...v1.3.2
[1.3.1]: https://github.com/egdels/moveapiece/compare/v1.3.0...v1.3.1
[1.3.0]: https://github.com/egdels/moveapiece/compare/v1.2.0...v1.3.0
[1.2.0]: https://github.com/egdels/moveapiece/compare/v1.1.0...v1.2.0
[1.1.0]: https://github.com/egdels/moveapiece/compare/v1.0.1...v1.1.0
[1.0.1]: https://github.com/egdels/moveapiece/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/egdels/moveapiece/releases/tag/v1.0.0
