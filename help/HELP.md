# MoveAPiece Help

MoveAPiece starts straight into a game. Everything you can choose is in
the New Game dialog, and the app remembers it for next time.

## Playing

- **New Game** (the first button) picks the opponent: Stockfish, Maia, a
  second person at the same screen, the Opening Trainer, Puzzles, or Endgames.
  Choose your color there; in the Android app the strength too.
- **Stockfish** plays at an Elo strength from 1320 to 3190. **Maia**
  plays like a human player of the chosen rating, from 800 to 2400,
  mistakes included. In the desktop app the strength is set with the
  slider next to the board, also during a game.
- New Game also offers a **clock**, against Stockfish or Maia and for
  two players: 5, 10 or 30 minutes, or 15 minutes plus 10 seconds a
  move. Against an engine your time runs from your first move whenever
  it is your turn, also at an earlier position; the engine's clock runs
  while it thinks. While you make its move on a connected board, both
  clocks stand for up to 5 seconds; then yours runs, made or not. With a clock Maia takes longer over hard moves than over
  clear ones, as people do, and faster when its time runs short. Between two players the clock starts with
  White's first move and stands at an earlier position. It also stands
  while the app is not in front (in the desktop app: while its window is
  minimized). Who runs out of time loses, unless the other side has
  nothing left to mate with: then it is a draw. "No clock", the default,
  plays as before.
- To move, tap or click a piece and then its target square; in the
  desktop app you can also drag the piece there. A pawn that
  reaches the last rank asks which piece it becomes; in the desktop app a
  key chooses too: the piece's letter, as in the move history or in
  English, or Enter for a queen.
- **Undo** and **Redo** step through the moves; against an engine, Undo
  takes back your move and its reply together. **Flip Board** turns the
  board around.
- Tap or click a move in the move history to see exactly that position;
  the move is marked in the list. If it is your turn there, you can play
  on from it. Against Stockfish or Maia, a position with the opponent to
  move is only shown: go on with Redo or another move of the history.
- While an earlier position is on the board, the status line says so; a
  move you make there drops the moves that followed. In the desktop app
  the left and right arrow keys go through the moves, and Cmd+Z,
  Cmd+Shift+Z and Cmd+N (Ctrl on Windows and Linux) are Undo, Redo and
  New Game.
- With the evaluation switched on, the score stands beside each row of the
  move history. After an analysis every row has its score, and the graded
  moves carry their mark (?!, ?, ??).
- The move history, the report, hints and opening names write moves with
  the piece letters K, Q, R, B, N.

## Help during a game

- **Hint** marks the best move on the board. Under the buttons it lists
  other moves that are about as good, if there are any. With the
  evaluation on, each shows its score from White's point of view, a mate
  as `#3`.
- With the evaluation switched on, after each of your moves against an
  engine a weak move is named as inaccuracy, mistake or blunder, with the
  loss in pawns.
- **Show evaluation** shows the engine's assessment of the position in
  pawns, from White's point of view: plus is good for White. It is off by
  default.
- **Analyze Game** in the menu (the three dots) checks a game move by
  move and lists the mistakes: yours against Stockfish or Maia,
  otherwise those of both sides. If the game followed one of the Opening
  Trainer's lines – continued from a drill or not – the report names the
  line and its last move, leaves those moves ungraded, and says where
  your first mistake after the line came, or that there was none:
  whether you know only the moves or also what to do after them. While
  it runs, the board, Undo, Redo and the move history wait; tap or click
  its progress under the buttons to cancel it (in the desktop app Esc
  does too).
- **Practice Mistakes** in that report sets each of your mistakes and
  blunders as a puzzle: the position before the opponent's last move,
  that move, then you find a better move than the one you played; a
  mistake on the game's first move starts from the starting position,
  with you to move. One of
  the engine's three best moves counts too if it is within half a pawn of
  the best, and so does any move that mates. Against Stockfish or Maia
  only your own mistakes are practiced; in a game between two players or
  an imported one, both sides'. **Hint** and **Show Solution** work as in
  puzzles, and nothing counts for the puzzle rating. After a clean solve
  the next mistake follows by itself; **Next Mistake** moves on at any
  time, and on the last one **Back to the Game** puts the game back as it
  was. New Game and Import PGN end the practice. Closing the app ends it
  too; a game still in progress is kept. An electronic board is not used
  for it: play on the screen; the board rests meanwhile.
- In the report, **avoidable** marks a mistake where most players find a
  good move, and **hard to see** one that few would have avoided.
  Without either, it lies in between or there is no clear estimate. Maia
  estimates this from how people play on Lichess: in a game against Maia
  for players of its rating, otherwise for players rated 1500 there.
  Practice starts with the avoidable mistakes; in each group, those made
  with one side already far ahead come last. After a solution it usually
  says how many players find a good move there. Chess960 games go
  without all this.

## Openings

- The **Opening Trainer** in New Game drills one of 20 well-known
  openings. The app plays the other side and accepts only the right
  reply; with “Show move hint” it marks that reply. At the end you can
  repeat the line, pick another one or play on freely.
- Every opening has several variations. With **Play variations** ticked
  there, each start takes one of them, another
  one than last time, and names it as soon as the other side's
  choice is on the board. There is still one right move for you in every
  position. The variations depend on the color you train: with White
  you meet Black's choices, with Black White's.
- With **Opponent may leave the line (Maia)** ticked there, the other
  side plays like a human opponent: once the opening is on the board,
  Maia, at the rating last chosen for it, sometimes plays another common
  move instead of the line's. A note says so, and the game goes on
  against Maia; Undo then works as in any game against Maia. New Game
  offers the line again. How often the line is left depends on the
  opening and the rating.
- The app remembers how well you know a line. A drill counts when it is
  played to the end without move hints: three of them in a row without a
  mistake, and the line is solid. A wrong move, or one played for you with Redo, starts the count again; taking a move back with Undo does not. Without an
  electronic board a wrong move tapped on the screen is shown briefly and
  taken back. The dialog at the end says how the drill counted, or why it did not: a
  drill taken up again after a restart once you had moved, or played again after it counted, does not count. With
  variations, lines that are not solid yet come up more often. On an
  electronic board a piece put on a wrong square shows as a mismatch and
  is no mistake.
- **Progress** in the menu shows your puzzle rating and, for each opening
  and color, whether its main line is solid – or, if you play
  variations, how many of them are – and the endgames you have done.
  Each of the three can be reset there.
- The **Opening Library** in the menu shows each opening move by move,
  without a game, with its variations to choose from. Its search finds
  the variations too, by their names in the app's language or in
  English, and opens the opening on the variation found.

## Puzzles

- **Puzzles** in New Game sets tactics puzzles: positions from real games
  in which one move or a short sequence wins material or mates. The
  puzzle decides which color you play.
- The opponent moves first; its move is marked on the board. Then find
  the best move for your side. If the solution takes several moves, the
  app answers each correct one until the puzzle is solved. Any move that
  mates solves it, even if the stored solution mates another way.
- A wrong move is shown briefly and taken back; try again.
- **Hint** marks the piece that has to move. **Show Solution** plays the
  rest of the solution move by move.
- Your **puzzle rating** starts at 1200 and is shown next to the puzzle's
  own rating. Solving a puzzle without a wrong move, hint or solution
  raises it; otherwise it falls, and harder puzzles count for more. The
  first puzzles count most, so the rating usually finds your level within
  a few puzzles. The next puzzle is picked close to your rating; puzzles
  you played recently do not come up again soon. Moving on to the next
  puzzle before solving one counts as not solved; the change of your
  rating stays in sight on the next puzzle. Leaving a puzzle unsolved for
  a game or the trainer does not count: the puzzle waits, unrated, and
  comes back when you start puzzles again, also after a restart.
- If the puzzles are still too easy or too hard, set them **Easier** or
  **Harder** than your rating in New Game, by about 300 points;
  **Normal** is the default. Your rating counts the same way: a harder
  puzzle solved simply brings more.
- After a clean solve the next puzzle follows by itself. Otherwise the
  position stays on the board until you press **Next Puzzle**.
- Undo, the evaluation and the engine's hints are off during puzzles.
  Electronic boards are not used for puzzles yet; play them on the
  screen. The NEW GAME button of a Chessnut starts the next puzzle;
  while a puzzle is unsolved, press it twice.
- When the app is closed, a puzzle in progress is kept; after a finished
  one, the next start goes on with a new puzzle. The roughly 20,000
  puzzles come from the free Lichess puzzle database.

## Endgames

- **Endgames** in New Game sets a position of a basic endgame, which you
  play against Stockfish at full strength. The position decides which
  color you play; it is your move.
- Choose the endgame in the same dialog, in the list shown once Endgames
  is chosen. There are ten: queen against king, rook against king, king and pawn (to win, and to hold the
  draw against them), queen against a pawn on its seventh rank (to win,
  and to hold the draw with the pawn), the Lucena and the Philidor
  position, two bishops against king, and bishop and knight against king.
- The status line says what is to be done: checkmate the king, win the
  endgame, or hold the draw. An endgame to win is done when the opponent
  is mated or has only the king left against your queen or rook and
  cannot take it. A draw is held when the game is drawn, or when you
  have made 30 moves and Stockfish, with its reply to the last of them,
  sees no win; if it does, the endgame goes on. A draw where you had to
  win, being mated, or being left with only your king against a queen or
  rook you cannot take ends it as not done.
- The mates start from a new random position each time; the other
  endgames from a known position, moved along the board, mirrored or with
  the colors swapped.
- **Try Again** sets the same position once more, as soon as a move has
  been played. **New Position** sets another position of the same endgame. To
  train another endgame, choose it in New Game. Undo also works after the
  endgame has ended.
- An endgame you have done once is ticked in the list; **Progress** in
  the menu shows all ten and can reset the ticks.
- The hint shows Stockfish's move in an endgame too. An endgame done
  with a hint is not ticked; **Try Again** or **New Position** starts
  without it.
- The evaluation and the game analysis are off in an endgame. When you start a game or close the app, the endgame is kept
  and comes back as it was when you choose Endgames again.

## Chess960

- With **Chess960** in New Game, every game starts from one of the 960
  starting positions, picked at random: the back-rank pieces are
  shuffled, the same for both sides, and the pawns stand as usual. It
  works against Stockfish, Maia or a second person; the app shows the
  number of the position.
- Maia learned from standard games only. In Chess960 it plays noticeably
  weaker than the chosen rating; a higher rating still plays stronger than
  a lower one.
- To castle, move the king onto its own rook. King and rook then stand as
  in standard chess: on g1 and f1 or on c1 and d1. If no ordinary king
  move goes to g1 or c1, you can also move the king straight there.
  When you select the king, the rook also gets a green dot:
  it stands for castling, not for capturing your own piece.
- On an electronic board, set up the pieces as shown on the screen; until
  they match, the squares that differ light up. Castle the way the FIDE
  rules recommend: lift the king, move the rook, put the king down. If
  king and rook merely swap squares, the Pegasus cannot tell the
  difference; make that castling move on the screen.

## Saving and loading games

- **Export PGN** in the menu passes the whole game on in PGN, the
  standard format other chess programs read, even while an earlier
  position is on the board: on Android to an app of your choice, on the
  desktop as a file. On Android, **Save PGN as File** saves it to a place
  you choose. An imported game keeps its players, event, date and result.
- **Import PGN** opens a PGN file; if a game is in progress, it asks
  first, since the imported game replaces it. If the file holds several
  games, choose one. The game is loaded at its last move; Undo steps back
  through it, and you can play on from any point. A file whose position
  cannot be played, such as one without a king or with more pieces than
  a game can bring about, is refused with a note.
- Moves in long notation (e2-e4) and files with moves only, without
  headers, are read too. A game whose comment or variation is never
  closed is read up to that point, and a note says so.

## Electronic boards

MoveAPiece works with the DGT Pegasus and the Chessnut Air, Air+, Pro and
Go over Bluetooth, and with the classic DGT e-Boards over USB or
Bluetooth.

- Switch the board on and press the board button (next to Hint). Pick
  your board from the list; the app recognizes the type by itself. On
  Android, allow Bluetooth access when asked; if Bluetooth is off, the app
  asks to switch it on.
- Moves made on the board appear on the screen, and the opponent's reply
  lights up on the board: make it there. You can still move on the screen
  at the same time.
- If the pieces do not match the game, a note names the squares and the
  LEDs show where. The app's move waits until the board is right.
- **Pegasus**: the board only senses that a square is occupied, not by
  which piece. Promotions are chosen on the screen. If a capture is
  unclear, briefly lift the piece on the target square.
  A position set up on the board can be taken over in the Android app by
  photographing it: choose “Take Position from Board” in the menu or tap
  the note that appears, and photograph the board at an angle with all of
  it in the picture. Compare every piece of the position that was read with the board,
  tap a square to change it, and confirm. The photo is read on your device and not kept.
- **Chessnut**: the board recognizes every piece. A position set up on
  the board can be taken over: tap or click the note that appears. The
  NEW GAME button on the board starts a new game; during a game, press it
  twice.
- **DGT e-Board** (USB or Bluetooth): the board recognizes every piece; a
  position set up on it can be taken over as on a Chessnut. It has no
  lights: the opponent's reply and the squares to put right are shown on
  the screen. On Android, a DGT3000 or DGT XL on the board's cable also
  shows the game's times and the opponent's reply until it is on the
  board: set the DGT3000 to option 25 and switch it on before you connect
  the board or start a new game. White's time is on the left; the app's
  clock is the one that decides: a move on the board switches it, the clock's lever and buttons do nothing. On Android, plug a USB board in (with an OTG adapter)
  and allow MoveAPiece to use it; the board button then connects to it
  directly. A Bluetooth board is paired once in Android's Bluetooth
  settings and then appears at the top of the list. A USB board with a
  Chessconnect Adapter (chessconnect.de/chessconnect-adapter) on its port needs no cable to the device or computer: in both apps
  the adapter appears at the top of the list as "Chessconnect
  Adapter". On the desktop, both
  kinds appear at the top of the list. On Linux, your user has to be in
  the `dialout` group, and a Bluetooth board needs an `rfcomm` binding.
- Press the board button again to disconnect.

## Good to know

- MoveAPiece works fully offline and collects no data; the privacy
  policy is under “About MoveAPiece” in the menu.
- If Stockfish stops, it is started again by itself; if it stops once
  more, the status line says so, and your next move, Undo or New Game
  tries again.
- When the app is closed, a game, drill or puzzle in progress is kept;
  after a finished one, the next start begins with what you last chose
  in New Game.
- The app is free software under the GPL. Source code, releases and the
  issue tracker for questions and bug reports are at
  github.com/egdels/moveapiece.
- The website is egdels.github.io/moveapiece. “About MoveAPiece” in the
  menu leads there, to the issue tracker, the privacy policy and the
  licenses, and names the version; in the Android app from Google Play it
  also leads to rating the app.
