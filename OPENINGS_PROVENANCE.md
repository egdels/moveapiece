# Opening trainer: provenance of the lines

The opening trainer drills 20 openings. Each has a main line
(`OpeningRepository`) and, for either colour the trainee can have, two to four
lines one of which is drilled per start if the trainee asks for variations
(`OpeningVariations`); otherwise the main line is drilled. 103 lines in
all, 16 of the main lines among them and 87 variations. This file records
where they come from and how they were checked.

## Source

The lines are an own selection, written for MoveAPiece with an AI coding
agent from general opening knowledge (see [AI_POLICY.md](AI_POLICY.md)); they
are not copied from a book, a database or another program. No opening data is
bundled with the apps beyond these move sequences and their names in the six
UI languages.

The lines of one opening and colour part from each other only on a move of
the book side, so that the trainee has exactly one right move in every
position. That is why the lines differ by colour. In four openings
(Najdorf, King's Indian, Grünfeld, Benoni) the main line ends before the book
side has a choice of its own, so it is not among the variations; it is what
is drilled without them, and the library shows it.
`OpeningVariationsTest` enforces this rule, that every line is legal, and
that it starts with its opening's defining moves.

## Check

`tools/maia960-eval` (`OpeningLinesCheck`) compares every line with two
independent references:

- **lichess-org/chess-openings**, <https://github.com/lichess-org/chess-openings>,
  CC0, commit `a6189a30dc273ccb21fc2536a9a2fefd5592a67a`: the name and ECO
  code of the longest listed opening the line starts with, and how many of
  the line's plies that opening covers. The data is used for this check only
  and is not part of the apps.
- **Stockfish 19** (the engine the apps ship, pinned submodule), depth 20:
  the largest loss of any single move of the line - the evaluation before the
  move minus the evaluation after it, for the side that moves - and the
  evaluation at the end of the line for White, in pawns.

Reproduce, with the chess-openings files in `tools/maia960-eval/data/`
(`opening-study.sh` downloads them):

```sh
./gradlew -Pmaia960eval :maia960-eval:installDist
java -cp "tools/maia960-eval/build/install/maia960-eval/lib/*" \
    de.schliweb.moveapiece.maia960eval.OpeningLinesCheck \
    tools/maia960-eval/data/chess-openings desktop/build/stockfish/<host>/stockfish 20
```

## Result

- Every line starts with a named opening of chess-openings.
- No move of any line loses more than 0.84 pawns; that move is 2.f4, the
  King's Gambit itself. The next largest are 0.50 (3.Bh4 in the Trompowsky)
  and 0.49 (3.Nf3 in the Scandinavian).
- The lines end between -0.35 and +0.92 for White, with one exception: the
  Hanstein Gambit, drilled with Black, ends at -1.59. It is kept as a line a
  King's Gambit player really chooses.

"Named plies" is smaller than the line's length where chess-openings lists
the position under another move order or names it only up to an earlier
move; "Trainee" says with which colour the line is drilled, "both" for a
main line drilled with either.

| Line | Trainee | Plies | Named opening (chess-openings) | ECO | Named plies | Largest loss of a move | End, for White |
|---|---|---|---|---|---|---|---|
| ruy_lopez | both | 10 | Ruy Lopez: Closed | C84 | 10 | 0.08 (3. f1b5) | +0.30 |
| ruy_lopez:berlin | white | 14 | Ruy Lopez: Berlin Defense, l'Hermet Variation | C67 | 10 | 0.08 (3. f1b5) | +0.15 |
| ruy_lopez:open | white | 16 | Ruy Lopez: Open, Main Line | C80 | 16 | 0.08 (3. f1b5) | +0.29 |
| ruy_lopez:steinitz | white | 12 | Ruy Lopez: Steinitz Defense | C62 | 7 | 0.40 (3... d7d6) | +0.50 |
| ruy_lopez:exchange | black | 14 | Ruy Lopez: Exchange Variation, Gligoric Variation | C69 | 10 | 0.24 (4. b5c6) | +0.06 |
| ruy_lopez:d3 | black | 14 | Ruy Lopez: Morphy Defense, Anderssen Variation | C77 | 9 | 0.27 (5. d2d3) | +0.28 |
| italian | both | 10 | Italian Game: Classical Variation, Giuoco Pianissimo | C54 | 9 | 0.19 (3. f1c4) | +0.25 |
| italian:two_knights | white | 12 | Italian Game: Two Knights Defense, Modern Bishop's Opening | C55 | 8 | 0.19 (3. f1c4) | +0.22 |
| italian:d6 | white | 14 | Italian Game: Classical Variation, Giuoco Pianissimo | C54 | 10 | 0.19 (3. f1c4) | +0.20 |
| italian:evans | black | 14 | Italian Game: Evans Gambit, Tartakower Attack | C52 | 13 | 0.25 (4. b2b4) | -0.07 |
| italian:center | black | 16 | Italian Game: Classical Variation, Greco Gambit, Traditional Line | C54 | 11 | 0.19 (3. f1c4) | +0.06 |
| sicilian_najdorf:e5 | white | 14 | Sicilian Defense: Najdorf Variation, English Attack | B90 | 11 | 0.10 (5... a7a6) | +0.30 |
| sicilian_najdorf:e6 | white | 14 | Sicilian Defense: Scheveningen Variation, English Attack, with f3 | B90 | 13 | 0.10 (5... a7a6) | +0.34 |
| sicilian_najdorf:ng4 | white | 14 | Sicilian Defense: Najdorf Variation, English Attack, Anti-English | B90 | 12 | 0.10 (5... a7a6) | +0.31 |
| sicilian_najdorf:english_attack | black | 16 | Sicilian Defense: Najdorf Variation, English Attack | B90 | 15 | 0.10 (5... a7a6) | +0.33 |
| sicilian_najdorf:bg5 | black | 14 | Sicilian Defense: Najdorf Variation | B98 | 14 | 0.10 (5... a7a6) | +0.37 |
| sicilian_najdorf:be2 | black | 14 | Sicilian Defense: Najdorf Variation, Opocensky Variation | B92 | 11 | 0.20 (6. f1e2) | +0.14 |
| queens_gambit_declined | both | 10 | Queen's Gambit Declined | D53 | 8 | 0.10 (1. d2d4) | +0.04 |
| queens_gambit_declined:tarrasch | white | 14 | Tarrasch Defense: Prague Variation, Main Line | D34 | 14 | 0.10 (1. d2d4) | +0.23 |
| queens_gambit_declined:cambridge_springs | white | 14 | Queen's Gambit Declined: Modern Variation, Knight Defense | D51 | 10 | 0.14 (7... f8b4) | +0.35 |
| queens_gambit_declined:exchange | black | 14 | Queen's Gambit Declined: Normal Defense | D35 | 6 | 0.10 (1. d2d4) | +0.20 |
| queens_gambit_declined:bf4 | black | 14 | Queen's Gambit Declined: Normal Defense | D35 | 6 | 0.13 (7... e7c5) | +0.33 |
| kings_indian:mar_del_plata | white | 16 | King's Indian Defense: Orthodox Variation, Aronin-Taimanov Defense | E97 | 14 | 0.25 (3... f8g7) | +0.58 |
| kings_indian:na6 | white | 16 | King's Indian Defense: Orthodox Variation, Glek Defense | E94 | 14 | 0.28 (8... f6g4) | +0.62 |
| kings_indian:c5 | white | 16 | King's Indian Defense: Orthodox Variation | E91 | 11 | 0.26 (6... c7c5) | +0.69 |
| kings_indian:classical | black | 14 | King's Indian Defense: Orthodox Variation, Aronin-Taimanov Defense | E97 | 14 | 0.25 (3... f8g7) | +0.62 |
| kings_indian:saemisch | black | 14 | King's Indian Defense: Sämisch Variation | E86 | 14 | 0.34 (6... e7e5) | +0.69 |
| kings_indian:fianchetto | black | 14 | King's Indian Defense | E61 | 5 | 0.28 (4. g1f3) | +0.45 |
| french | both | 10 | French Defense: Classical Variation, Normal Variation | C13 | 8 | 0.16 (4... f8e7) | +0.34 |
| french:winawer | white | 12 | French Defense: Winawer Variation, Advance Variation | C18 | 12 | 0.16 (3... f8b4) | +0.63 |
| french:rubinstein | white | 12 | French Defense: Rubinstein Variation, Blackburne Defense | C10 | 8 | 0.07 (1... e7e6) | +0.34 |
| french:advance | black | 14 | French Defense: Advance Variation, Paulsen Attack | C02 | 9 | 0.28 (3. e4e5) | +0.16 |
| french:tarrasch | black | 16 | French Defense: Tarrasch Variation, Closed Variation, Main Line | C06 | 15 | 0.23 (3... g8f6) | +0.28 |
| french:exchange | black | 12 | French Defense: Exchange Variation | C01 | 5 | 0.23 (3. e4d5) | +0.10 |
| caro_kann | both | 10 | Caro-Kann Defense | B15 | 6 | 0.08 (2. d2d4) | +0.27 |
| caro_kann:karpov | white | 14 | Caro-Kann Defense: Karpov Variation, Modern Variation, Kasparov Attack | B17 | 11 | 0.23 (6. e4g3) | +0.02 |
| caro_kann:tartakower | white | 14 | Caro-Kann Defense: Tartakower Variation | B15 | 10 | 0.11 (4... g8f6) | +0.33 |
| caro_kann:advance | black | 12 | Caro-Kann Defense: Advance Variation, Short Variation | B12 | 7 | 0.08 (2. d2d4) | +0.40 |
| caro_kann:panov | black | 12 | Caro-Kann Defense: Panov Attack | B14 | 10 | 0.14 (6... f8e7) | +0.27 |
| english | both | 10 | English Opening: King's English Variation, Four Knights Variation, Fianchetto Line | A29 | 7 | 0.13 (1. c2c4) | +0.03 |
| english:symmetrical | white | 10 | English Opening: Symmetrical Variation, Four Knights Variation | A35 | 6 | 0.18 (4... g7g6) | +0.39 |
| english:bb4 | white | 12 | English Opening: King's English Variation, Four Knights Variation, Fianchetto Line | A29 | 8 | 0.13 (1. c2c4) | -0.05 |
| english:e3 | black | 12 | English Opening: King's English Variation, Four Knights Variation, Quiet Line | A28 | 7 | 0.13 (1. c2c4) | +0.08 |
| english:g3 | black | 10 | English Opening: King's English Variation | A20 | 2 | 0.13 (1. c2c4) | +0.13 |
| scandinavian | both | 10 | Scandinavian Defense: Main Line, Mieses Variation | B01 | 8 | 0.35 (1... d7d5) | +0.62 |
| scandinavian:qd6 | white | 12 | Scandinavian Defense: Gubinsky-Melts Defense | B01 | 6 | 0.35 (1... d7d5) | +0.63 |
| scandinavian:modern | white | 12 | Scandinavian Defense: Richter Variation | B01 | 8 | 0.35 (1... d7d5) | +0.68 |
| scandinavian:nf3 | black | 10 | Scandinavian Defense: Mieses-Kotroc Variation | B01 | 4 | 0.49 (3. g1f3) | +0.18 |
| scandinavian:bc4 | black | 12 | Scandinavian Defense: Main Line | B01 | 6 | 0.36 (5. d2d3) | +0.60 |
| slav | both | 10 | Slav Defense: Czech Variation | D17 | 10 | 0.12 (5... c8f5) | +0.33 |
| slav:semi_slav | white | 14 | Semi-Slav Defense | D43 | 8 | 0.10 (1. d2d4) | +0.11 |
| slav:chebanenko | white | 12 | Slav Defense: Chebanenko Variation | D15 | 8 | 0.15 (5. e2e3) | +0.22 |
| slav:exchange | black | 12 | Slav Defense: Exchange Variation, Symmetrical Line | D14 | 12 | 0.10 (1. d2d4) | +0.08 |
| slav:quiet | black | 12 | Slav Defense: Quiet Variation, Schallopp Defense | D12 | 10 | 0.10 (1. d2d4) | +0.15 |
| nimzo_indian | both | 10 | Nimzo-Indian Defense: Normal Variation, Classical Defense | E48 | 10 | 0.10 (1. d2d4) | +0.11 |
| nimzo_indian:huebner | white | 14 | Nimzo-Indian Defense: Rubinstein System, Hübner Variation | E41 | 14 | 0.10 (1. d2d4) | +0.13 |
| nimzo_indian:b6 | white | 14 | Nimzo-Indian Defense: Normal Variation, Schlechter Defense | E52 | 14 | 0.20 (4... b7b6) | +0.34 |
| nimzo_indian:classical | black | 14 | Nimzo-Indian Defense: Classical Variation, Keres Defense | E32 | 12 | 0.10 (1. d2d4) | +0.03 |
| nimzo_indian:saemisch | black | 14 | Nimzo-Indian Defense: Sämisch Variation | E26 | 11 | 0.15 (4. a2a3) | +0.00 |
| gruenfeld:rb1_cxd4 | white | 20 | Grünfeld Defense: Exchange Variation, Modern Exchange Variation | D85 | 14 | 0.18 (2... g7g6) | +0.12 |
| gruenfeld:rb1_nc6 | white | 20 | Grünfeld Defense: Exchange Variation, Modern Exchange Variation | D85 | 14 | 0.29 (9... b8c6) | +0.35 |
| gruenfeld:exchange | black | 16 | Grünfeld Defense: Exchange Variation, Classical Variation | D86 | 13 | 0.18 (2... g7g6) | +0.19 |
| gruenfeld:russian | black | 14 | Grünfeld Defense: Russian Variation, Hungarian Variation | D97 | 14 | 0.18 (2... g7g6) | +0.01 |
| gruenfeld:bf4 | black | 14 | Grünfeld Defense: Brinckmann Attack | D82 | 7 | 0.27 (4. c1f4) | +0.16 |
| scotch | both | 10 | Scotch Game: Schmidt Variation | C45 | 8 | 0.34 (3. d2d4) | +0.05 |
| scotch:classical | white | 14 | Scotch Game: Classical Variation | C45 | 8 | 0.34 (3. d2d4) | +0.20 |
| scotch:mieses | black | 14 | Scotch Game: Mieses Variation | C45 | 11 | 0.34 (3. d2d4) | +0.00 |
| scotch:gambit | black | 12 | Scotch Game: Haxo Gambit | C44 | 8 | 0.34 (3. d2d4) | -0.01 |
| pirc | both | 10 | Pirc Defense: Austrian Attack | B09 | 10 | 0.23 (3... g7g6) | +0.62 |
| pirc:c5 | white | 14 | Pirc Defense: Austrian Attack, Dragon Formation | B09 | 10 | 0.23 (3... g7g6) | +0.35 |
| pirc:classical | black | 12 | Pirc Defense: Classical Variation, Quiet System, Czech Defense | B08 | 12 | 0.29 (6... c7c6) | +0.57 |
| pirc:be3 | black | 12 | Pirc Defense | B07 | 6 | 0.45 (6. f2f3) | +0.23 |
| london | both | 10 | Queen's Pawn Game: Accelerated London System | D00 | 3 | 0.23 (2. c1f4) | +0.05 |
| london:c5 | white | 14 | Queen's Pawn Game: Accelerated London System | D00 | 3 | 0.23 (2. c1f4) | +0.16 |
| london:g6 | white | 12 | Queen's Pawn Game: Accelerated London System | D00 | 3 | 0.23 (2. c1f4) | +0.14 |
| london:nd2 | black | 14 | Queen's Pawn Game: Accelerated London System | D00 | 3 | 0.23 (2. c1f4) | +0.10 |
| london:bxd6 | black | 14 | Queen's Pawn Game: Accelerated London System | D00 | 3 | 0.23 (2. c1f4) | +0.18 |
| vienna | both | 10 | Vienna Game: Vienna Gambit, Main Line | C29 | 6 | 0.24 (3. f2f4) | -0.18 |
| vienna:be7 | white | 14 | Vienna Game: Vienna Gambit, Breyer Variation | C29 | 10 | 0.24 (3. f2f4) | -0.14 |
| vienna:nc6 | white | 12 | Vienna Game: Stanley Variation, Three Knights Variation | C28 | 6 | 0.23 (2. b1c3) | +0.08 |
| vienna:bc4 | black | 12 | Vienna Game: Stanley Variation | C26 | 5 | 0.23 (2. b1c3) | +0.04 |
| vienna:g3 | black | 12 | Vienna Game: Mieses Variation | C26 | 5 | 0.23 (2. b1c3) | +0.03 |
| kings_gambit | both | 10 | King's Gambit Accepted: Kieseritzky Gambit, Berlin Defense | C39 | 10 | 0.84 (2. f2f4) | -0.27 |
| kings_gambit:declined | white | 12 | King's Gambit Declined: Classical Variation | C30 | 4 | 0.84 (2. f2f4) | +0.30 |
| kings_gambit:falkbeer | white | 12 | King's Gambit Declined: Falkbeer Countergambit, Charousek Gambit Accepted | C32 | 9 | 0.84 (2. f2f4) | +0.62 |
| kings_gambit:modern | white | 12 | King's Gambit Accepted: Abbazia Defense | C36 | 8 | 0.84 (2. f2f4) | -0.05 |
| kings_gambit:bishops | black | 12 | King's Gambit Accepted: Bishop's Gambit, Bogoljubow Defense | C33 | 8 | 0.84 (2. f2f4) | -0.35 |
| kings_gambit:hanstein | black | 12 | King's Gambit Accepted: Hanstein Gambit | C38 | 9 | 0.84 (2. f2f4) | -1.59 |
| benoni:re8 | white | 20 | Benoni Defense: Classical Variation, Czerniak Defense, Tal Line | A77 | 19 | 0.49 (2... c7c5) | +0.75 |
| benoni:a6 | white | 20 | Benoni Defense: Classical Variation, Full Line | A74 | 19 | 0.49 (2... c7c5) | +0.57 |
| benoni:classical | black | 16 | Benoni Defense: Classical Variation | A72 | 16 | 0.49 (2... c7c5) | +0.60 |
| benoni:fianchetto | black | 16 | Benoni Defense: Modern Variation | A60 | 6 | 0.49 (2... c7c5) | +0.29 |
| benoni:taimanov | black | 16 | Benoni Defense: Taimanov Variation | A67 | 15 | 0.49 (2... c7c5) | +0.92 |
| catalan | both | 10 | Catalan Opening: Closed | E06 | 9 | 0.17 (4... f8e7) | +0.16 |
| catalan:open | white | 14 | Catalan Opening: Open Defense, Classical Line | E05 | 10 | 0.14 (4... d5c4) | +0.09 |
| catalan:bb4 | white | 12 | Bogo-Indian Defense: Retreat Variation | E11 | 12 | 0.10 (1. d2d4) | +0.06 |
| catalan:qc2 | black | 16 | Catalan Opening: Closed | E06 | 9 | 0.17 (4... f8e7) | +0.06 |
| catalan:ne5 | black | 16 | Catalan Opening: Closed | E06 | 9 | 0.17 (4... f8e7) | +0.00 |
| trompowsky | both | 10 | Trompowsky Attack | A45 | 3 | 0.21 (2. c1g5) | +0.35 |
| trompowsky:e6 | white | 12 | Trompowsky Attack: Classical Defense, Big Center Variation | A45 | 5 | 0.21 (2. c1g5) | -0.10 |
| trompowsky:d5 | white | 12 | Trompowsky Attack | A45 | 3 | 0.21 (2. c1g5) | -0.12 |
| trompowsky:bh4 | black | 12 | Trompowsky Attack: Edge Variation | A45 | 5 | 0.50 (3. g5h4) | -0.14 |
| trompowsky:d5_advance | black | 12 | Trompowsky Attack | A45 | 3 | 0.33 (4. d4d5) | +0.46 |

## Not covered

- The names shown in the apps are MoveAPiece's own short labels, not the
  names of chess-openings; where the two differ, the table gives the latter.
- The selection says nothing about how often a line is played. The lines of
  an opening are drilled equally often.
- Maia's choice of leaving a line (MAIA_PROVENANCE.md, "Leaving a trainer
  line") was measured on the 20 main lines only, not on the variations.
