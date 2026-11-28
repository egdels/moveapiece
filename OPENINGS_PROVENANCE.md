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
(Najdorf, King's Indian, Grünfeld, Benoni), and in the Catalan with Black,
the main line ends before the book side has a choice of its own, so it is
not among the variations; it is what is drilled without them, and the
library shows it.
`OpeningVariationsTest` enforces this rule, that every line is legal, and
that it starts with its opening's defining moves.

## Check

`tools/maia960-eval` (`OpeningLinesCheck`) holds every line against three
references:

- **lichess-org/chess-openings**, <https://github.com/lichess-org/chess-openings>,
  CC0, commit `a6189a30dc273ccb21fc2536a9a2fefd5592a67a`: 3,507 named lines.
- **Scid's `scid.eco`**, the opening classification of the chess database
  Scid, <https://scid.sourceforge.net>, copyright Shane Hudson and
  distributed with Scid under the GNU General Public License, version 2
  (Scid's `COPYING`): 10,360 named lines. The file used is `scid.eco` from the
  head of Scid's source repository, 1,089,733 bytes, SHA-256
  `acd73837668a0791aa4d1b174fdfe8b19efa361ac2437b45735b397b0e20c4a7`.
- **Stockfish 19** (the engine the apps ship, pinned submodule), one thread,
  depth 20: the largest loss of any single move of the line - the evaluation
  before the move minus the evaluation after it, for the side that moves -
  and the evaluation at the end of the line for White, in pawns.

From either collection of names the table gives the name of the last named
position the line has passed through at the move that sets it apart from the
other lines of its opening, and after an arrow, where it differs, the name at
the end of the line. Positions are compared, not move orders, so a line
reached by another move order is found as well. No file of either collection
is part of the apps or of this repository; they are read for this check.

Reproduce, with the five `*.tsv` files of chess-openings at that commit in a
directory and `scid.eco` from Scid's source:

```sh
./gradlew -Pmaia960eval :maia960-eval:installDist
java -cp "tools/maia960-eval/build/install/maia960-eval/lib/*" \
    de.schliweb.moveapiece.maia960eval.OpeningLinesCheck \
    <chess-openings directory> desktop/build/stockfish/<host>/stockfish \
    20 scid.eco
```

The tool prints the table and, under it, the numbers of the next section.
Evaluations at a fixed depth still shift by a few hundredths with the
engine's version and build.

## Result

- At or beyond the move that makes the variation, chess-openings names a
  position for 72 of the 87 variations and Scid for 83.
- The largest loss of a single move is 0.84 pawns, for 2.f4 - the King's
  Gambit itself. The next are 0.61 for 6...e5 (`kings_indian:saemisch`), 0.51
  for 3.Nf3 (`scandinavian:nf3`) and 0.48 for 3.Bh4 (`trompowsky:bh4`). In
  the apps a move counts as a mistake from 1.50.
- The lines end between -0.72 (the King's Gambit's main line) and +0.79 for
  White, with one exception: the Hanstein Gambit, drilled with Black, ends at
  -1.49. It is kept as a line a King's Gambit player really chooses.

"Trainee" says with which colour the line is drilled, "both" for a main line
drilled with either.

| Line | Trainee | Plies | chess-openings | ECO | Scid | Largest loss of a move | End, for White |
|---|---|---|---|---|---|---|---|
| ruy_lopez | both | 10 | Ruy Lopez: Closed | C84 | Spanish: Closed System | 0.09 (3. f1b5) | +0.29 |
| ruy_lopez:berlin | white | 14 | Ruy Lopez: Berlin Defense → Ruy Lopez: Berlin Defense, l'Hermet Variation | C67 | Spanish: Berlin Defence → Spanish: Open Berlin, 5.d4 Nd6 6.Bxc6 dxc6 7.dxe5 Nf5 | 0.11 (6. b5c6) | +0.18 |
| ruy_lopez:open | white | 16 | Ruy Lopez: Open → Ruy Lopez: Open, Main Line | C80 | Spanish: Open → Spanish: Open, 8...Be6 | 0.09 (3. f1b5) | +0.19 |
| ruy_lopez:steinitz | white | 12 | Ruy Lopez: Steinitz Defense → Ruy Lopez: Berlin Defense, Hedgehog Variation | C66 | Spanish: Old Steinitz → Spanish: Closed Berlin, Hedgehog Variation | 0.29 (6. e1g1) | +0.58 |
| ruy_lopez:exchange | black | 14 | Ruy Lopez: Exchange Variation → Ruy Lopez: Exchange Variation, Gligoric Variation | C69 | Spanish: Exchange Variation → Spanish: Exchange, Gligoric, 6.d4 exd4 7.Nxd4 c5 | 0.25 (4. b5c6) | +0.03 |
| ruy_lopez:d3 | black | 14 | Ruy Lopez: Morphy Defense, Anderssen Variation | C77 | Spanish: Anderssen Variation → Spanish: Anderssen, 5...d6 6.c3 | 0.25 (5. d2d3) | +0.26 |
| italian | both | 10 | Italian Game: Classical Variation, Giuoco Pianissimo | C54 | Giuoco Pianissimo: 5.d3 | 0.22 (3. f1c4) | +0.12 |
| italian:two_knights | white | 12 | Italian Game: Two Knights Defense → Italian Game: Two Knights Defense, Modern Bishop's Opening | C55 | Two Knights Defence → Two Knights: 4.d3 Be7 5.O-O O-O 6.Re1 | 0.22 (3. f1c4) | +0.14 |
| italian:d6 | white | 14 | Italian Game: Classical Variation, Giuoco Pianissimo | C54 | Giuoco Pianissimo: 5.d3 d6 → Giuoco Pianissimo: 5.d3 d6 6.O-O | 0.22 (3. f1c4) | +0.24 |
| italian:evans | black | 14 | Italian Game: Evans Gambit → Italian Game: Evans Gambit, Tartakower Attack | C52 | Evans Gambit → Evans Gambit: Tartakower Attack, 7...Qd7 | 0.22 (3. f1c4) | -0.13 |
| italian:center | black | 16 | Italian Game: Classical Variation, Center Attack → Italian Game: Classical Variation, Greco Gambit, Traditional Line | C54 | Giuoco Piano: 5.d4 → Giuoco Piano: 6.cxd4 Bb4+ 7.Bd2 | 0.22 (3. f1c4) | +0.00 |
| sicilian_najdorf:e5 | white | 14 | Sicilian Defense: Najdorf Variation, English Attack | B90 | Sicilian: Najdorf, 6.Be3 e5 → Sicilian: Najdorf, 6.Be3 e5 7.Nb3 | 0.13 (5... a7a6) | +0.41 |
| sicilian_najdorf:e6 | white | 14 | Sicilian Defense: Najdorf Variation, English Attack → Sicilian Defense: Scheveningen Variation, English Attack, with f3 | B90 | Sicilian: Scheveningen, 6.Be3 a6 → Sicilian: Scheveningen, English Attack, 7...b5 | 0.13 (5... a7a6) | +0.43 |
| sicilian_najdorf:ng4 | white | 14 | Sicilian Defense: Najdorf Variation, English Attack, Anti-English | B90 | Sicilian: Najdorf, 6.Be3 Ng4 → Sicilian: Najdorf, 6.Be3 Ng4 7.Bg5 | 0.13 (5... a7a6) | +0.26 |
| sicilian_najdorf:english_attack | black | 16 | Sicilian Defense: Najdorf Variation, English Attack | B90 | Sicilian: Najdorf, 6.Be3 → Sicilian: Najdorf, 6.Be3 e5 7.Nb3 Be6 8.f3 Be7 | 0.13 (5... a7a6) | +0.34 |
| sicilian_najdorf:bg5 | black | 14 | Sicilian Defense: Najdorf Variation | B98 | Sicilian: Najdorf, 6.Bg5 → Sicilian: Najdorf, 7...Be7 | 0.13 (5... a7a6) | +0.22 |
| sicilian_najdorf:be2 | black | 14 | Sicilian Defense: Najdorf Variation, Opocensky Variation | B92 | Sicilian: Najdorf, 6.Be2 → Sicilian: Najdorf, 6.Be2 e5 7.Nb3 Be7 | 0.13 (5... a7a6) | +0.26 |
| queens_gambit_declined | both | 10 | Queen's Gambit Declined | D53 | QGD: 4.Bg5 Be7 → QGD: 4.Bg5 Be7 5.e3 O-O | 0.16 (1. d2d4) | +0.09 |
| queens_gambit_declined:tarrasch | white | 14 | Tarrasch Defense → Tarrasch Defense: Prague Variation, Main Line | D34 | QGD Tarrasch → QGD Tarrasch: 7.Bg2 Be7 | 0.16 (1. d2d4) | +0.25 |
| queens_gambit_declined:cambridge_springs | white | 14 | Queen's Gambit Declined: Modern Variation, Knight Defense → Queen's Gambit Declined: Cambridge Springs Defense | D52 | QGD: 4.Bg5 Nbd7 → QGD: Cambridge Springs, Bogoljubow Variation | 0.21 (7... f8b4) | +0.44 |
| queens_gambit_declined:exchange | black | 14 | Queen's Gambit Declined: Exchange Variation → Queen's Gambit Declined: Exchange Variation, Positional Variation | D35 | QGD: Exchange → QGD: Exchange, 5.Bg5 Be7 6.e3 O-O | 0.16 (1. d2d4) | +0.23 |
| queens_gambit_declined:bf4 | black | 14 | Queen's Gambit Declined: Three Knights Variation → Queen's Gambit Declined: Harrwitz Attack, Main Line | D37 | QGD: 4.Nf3 → QGD: Classical, 5...O-O 6.e3 c5 7.dxc5 Bxc5 | 0.30 (6... c7c5) | +0.25 |
| kings_indian:mar_del_plata | white | 16 | King's Indian Defense: Orthodox Variation, Aronin-Taimanov Defense | E97 | King's Indian: Mar del Plata → King's Indian: Mar del Plata, 8.d5 Ne7 | 0.21 (3... f8g7) | +0.58 |
| kings_indian:na6 | white | 16 | King's Indian Defense: Orthodox Variation, Glek Defense | E94 | King's Indian: Glek Variation → King's Indian: Glek, 8.Be3 Ng4 | 0.21 (3... f8g7) | +0.53 |
| kings_indian:c5 | white | 16 | King's Indian Defense: Orthodox Variation | E91 | King's Indian: 6.Be2 c5 → King's Indian: 6.Be2 c5 7.O-O | 0.21 (3... f8g7) | +0.65 |
| kings_indian:classical | black | 14 | King's Indian Defense: Normal Variation, Rare Defenses → King's Indian Defense: Orthodox Variation, Aronin-Taimanov Defense | E97 | King's Indian: 5.Nf3 → King's Indian: Mar del Plata | 0.21 (3... f8g7) | +0.58 |
| kings_indian:saemisch | black | 14 | King's Indian Defense: Sämisch Variation | E86 | King's Indian: Saemisch Variation → King's Indian: Saemisch, Orthodox, 7.Nge2 c6 | 0.61 (6... e7e5) | +0.62 |
| kings_indian:fianchetto | black | 14 | King's Indian Defense → King's Indian Defense: Fianchetto Variation, Classical Fianchetto | E67 | King's Indian: 4.Nf3 → King's Indian: Fianchetto, Classical Variation | 0.37 (5. g2g3) | +0.44 |
| french | both | 10 | French Defense: Classical Variation → French Defense: Classical Variation, Normal Variation | C13 | French: 3.Nc3 Nf6 → French: Classical, 5.e5 Nfd7 | 0.09 (4... f8e7) | +0.31 |
| french:winawer | white | 12 | French Defense: Winawer Variation → French Defense: Winawer Variation, Advance Variation | C18 | French: Winawer → French: Winawer, 6...Ne7 | 0.29 (3... f8b4) | +0.59 |
| french:rubinstein | white | 12 | French Defense: Rubinstein Variation → French Defense: Rubinstein Variation, Blackburne Defense | C10 | French: Rubinstein → French: Rubinstein, 5.Nf3 Ngf6 6.Nxf6+ | 0.19 (3... d5e4) | +0.37 |
| french:advance | black | 14 | French Defense: Advance Variation → French Defense: Advance Variation, Paulsen Attack | C02 | French: Advance → French: Advance, 5.Nf3 Qb6 6.Be2 cxd4 7.cxd4 | 0.06 (5... d8b6) | +0.08 |
| french:tarrasch | black | 16 | French Defense: Tarrasch Variation → French Defense: Tarrasch Variation, Closed Variation, Main Line | C06 | French: Tarrasch → French: Tarrasch, Closed, 8...f6 | 0.37 (3... g8f6) | +0.28 |
| french:exchange | black | 12 | French Defense: Exchange Variation | C01 | French: Exchange → French: Exchange, 4.Nf3 Bd6 5.Bd3 | 0.17 (3. e4d5) | +0.11 |
| caro_kann | both | 10 | Caro-Kann Defense: Classical Variation | B18 | Caro-Kann: Classical → Caro-Kann: Classical, 5.Ng3 Bg6 | 0.17 (3... d5e4) | +0.31 |
| caro_kann:karpov | white | 14 | Caro-Kann Defense: Karpov Variation → Caro-Kann Defense: Karpov Variation, Modern Variation, Kasparov Attack | B17 | Caro-Kann: Steinitz Variation → Caro-Kann: Steinitz, 5.Nf3 Ngf6 6.Ng3 e6 | 0.23 (6. e4g3) | +0.00 |
| caro_kann:tartakower | white | 14 | Caro-Kann Defense: Main Line → Caro-Kann Defense: Tartakower Variation | B15 | Caro-Kann: 4.Nxe4 Nf6 → Caro-Kann: Tartakower, 6.c3 | 0.19 (4... g8f6) | +0.30 |
| caro_kann:advance | black | 12 | Caro-Kann Defense: Advance Variation → Caro-Kann Defense: Advance Variation, Short Variation | B12 | Caro-Kann: Advance Variation → Caro-Kann: Advance, 4.Nf3 e6 5.Be2 Nd7 | 0.24 (5... b8d7) | +0.33 |
| caro_kann:panov | black | 12 | Caro-Kann Defense: Exchange Variation → Caro-Kann Defense: Panov Attack | B14 | Caro-Kann: Exchange Variation → Caro-Kann: Panov-Botvinnik, 5...e6 6.Nf3 Be7 | 0.14 (3. e4d5) | +0.23 |
| english | both | 10 | English Opening: King's English Variation, Four Knights Variation, Fianchetto Line | A29 | English: Four Knights, 4.g3 d5 → English: Four Knights, 4.g3 d5 5.cxd5 Nxd5 | 0.23 (1. c2c4) | +0.11 |
| english:symmetrical | white | 10 | English Opening: Symmetrical Variation → English Opening: Symmetrical Variation, Full Symmetry Line | A38 | English: Symmetrical → English: Symmetrical, Main Line | 0.23 (1. c2c4) | +0.36 |
| english:bb4 | white | 12 | English Opening: King's English Variation, Four Knights Variation, Fianchetto Line | A29 | English: Four Knights, 4.g3 Bb4 → English: Four Knights, Main Line 6.O-O e4 | 0.23 (1. c2c4) | +0.10 |
| english:e3 | black | 12 | English Opening: King's English Variation, Four Knights Variation, Quiet Line | A28 | English: Four Knights, 4.e3 → English: Four Knights, 4.e3 Bb4 5.Qc2 | 0.23 (1. c2c4) | -0.02 |
| english:g3 | black | 10 | English Opening: King's English Variation | A20 | English: King's, 2.g3 → English: Bremen, Reverse Dragon, 4.cxd5 Nxd5 5.Bg2 Nb6 | 0.23 (1. c2c4) | +0.14 |
| scandinavian | both | 10 | Scandinavian Defense: Main Line → Scandinavian Defense: Main Line, Mieses Variation | B01 | Scandinavian: 2...Qxd5 3.Nc3 Qa5 → Scandinavian: 2...Qxd5, Main Line | 0.18 (1... d7d5) | +0.61 |
| scandinavian:qd6 | white | 12 | Scandinavian Defense: Gubinsky-Melts Defense | B01 | Scandinavian: Schiller Defence → Scandinavian: Schiller, 4.d4 Nf6 | 0.18 (1... d7d5) | +0.69 |
| scandinavian:modern | white | 12 | Scandinavian Defense: Modern Variation → Scandinavian Defense: Richter Variation | B01 | Scandinavian: 2...Nf6 → Scandinavian: Marshall, 4.Nf3 g6 5.Be2 Bg7 | 0.18 (1... d7d5) | +0.69 |
| scandinavian:nf3 | black | 10 | Scandinavian Defense: Mieses-Kotroc Variation | B01 | Scandinavian: 2...Qxd5 3.Nf3 | 0.51 (3. g1f3) | +0.06 |
| scandinavian:bc4 | black | 12 | Scandinavian Defense: Main Line | B01 | Scandinavian: 2...Qxd5 3.Nc3 Qa5 4.Bc4 → Scandinavian: 2...Qxd5 3.Nc3 Qa5 4.Bc4 Nf6 | 0.27 (4. f1c4) | +0.34 |
| slav | both | 10 | Slav Defense: Two Knights Attack → Slav Defense: Czech Variation | D17 | Slav: Accepted → Slav: Czech Defence | 0.16 (1. d2d4) | +0.42 |
| slav:semi_slav | white | 14 | Semi-Slav Defense → Semi-Slav Defense: Meran Variation | D47 | Semi-Slav → Semi-Slav: Meran, 7...b5 | 0.16 (1. d2d4) | +0.10 |
| slav:chebanenko | white | 12 | Slav Defense: Chebanenko Variation | D15 | Slav: Chameleon Variation → Slav: Chameleon, 5.e3 b5 6.b3 | 0.20 (5... b7b5) | +0.26 |
| slav:exchange | black | 12 | Slav Defense: Exchange Variation → Slav Defense: Exchange Variation, Symmetrical Line | D14 | Slav: Exchange → Slav: Exchange, 6.Bf4 Bf5 | 0.16 (1. d2d4) | +0.23 |
| slav:quiet | black | 12 | Slav Defense: Quiet Variation → Slav Defense: Quiet Variation, Schallopp Defense | D12 | Slav: 4.e3 → Slav: 4.e3 Bf5 5.Nc3 e6 6.Nh4 | 0.16 (1. d2d4) | +0.25 |
| nimzo_indian | both | 10 | Nimzo-Indian Defense: Normal Variation → Nimzo-Indian Defense: Normal Variation, Classical Defense | E48 | Nimzo-Indian: 4.e3 O-O → Nimzo-Indian: 4.e3 O-O 5.Bd3 d5 | 0.16 (1. d2d4) | +0.10 |
| nimzo_indian:huebner | white | 14 | Nimzo-Indian Defense: Rubinstein System → Nimzo-Indian Defense: Rubinstein System, Hübner Variation | E41 | Nimzo-Indian: 4.e3 c5 → Nimzo-Indian: 4.e3 c5, Huebner Variation | 0.16 (1. d2d4) | +0.09 |
| nimzo_indian:b6 | white | 14 | Nimzo-Indian Defense: St. Petersburg Variation → Nimzo-Indian Defense: Normal Variation, Schlechter Defense | E52 | Nimzo-Indian: Nimzowitsch (Fischer) Variation → Nimzo-Indian: Main Line, 6...b6 7.O-O Bb7 | 0.28 (4... b7b6) | +0.18 |
| nimzo_indian:classical | black | 14 | Nimzo-Indian Defense: Classical Variation → Nimzo-Indian Defense: Classical Variation, Keres Defense | E32 | Nimzo-Indian: Classical Variation → Nimzo-Indian: Classical, 4...O-O 5.a3, 6...b6 7.Bg5 Bb7 | 0.16 (1. d2d4) | +0.03 |
| nimzo_indian:saemisch | black | 14 | Nimzo-Indian Defense: Sämisch Variation | E29 | Nimzo-Indian: Saemisch → Nimzo-Indian: Saemisch, 5...O-O 6.e3 c5 7.Bd3 Nc6 | 0.31 (4. a2a3) | +0.00 |
| gruenfeld:rb1_cxd4 | white | 20 | Grünfeld Defense: Exchange Variation, Modern Exchange Variation | D85 | Gruenfeld: Modern Exchange, 8.Rb1 O-O 9.Be2 cd → Gruenfeld: Modern Exchange, 8.Rb1 O-O 9.Be2 cd 10.cd Qa5+ | 0.16 (1. d2d4) | +0.12 |
| gruenfeld:rb1_nc6 | white | 20 | Grünfeld Defense: Exchange Variation, Modern Exchange Variation | D85 | Gruenfeld: Modern Exchange, 8.Rb1 O-O 9.Be2 Nc6 | 0.16 (1. d2d4) | +0.27 |
| gruenfeld:exchange | black | 16 | Grünfeld Defense → Grünfeld Defense: Exchange Variation, Classical Variation | D86 | Gruenfeld: Exchange Variation → Gruenfeld: Classical Exchange, 7...c5 | 0.16 (1. d2d4) | +0.26 |
| gruenfeld:russian | black | 14 | Grünfeld Defense: Three Knights Variation → Grünfeld Defense: Russian Variation, Hungarian Variation | D97 | Gruenfeld: Three Knights Variation → Gruenfeld: Russian, Alekhine (Hungarian) Variation | 0.16 (1. d2d4) | +0.08 |
| gruenfeld:bf4 | black | 14 | Grünfeld Defense: Brinckmann Attack | D82 | Gruenfeld: 4.Bf4 → Gruenfeld: 4.Bf4 Bg7 5.e3 c5 6.dxc5 Qa5 7.Rc1 | 0.23 (4. c1f4) | +0.11 |
| scotch | both | 10 | Scotch Game: Schmidt Variation | C45 | Scotch: 4.Nxd4 Nf6 → Four Knights: Scotch, 4...exd4 5.Nxd4 Bb4 | 0.38 (3. d2d4) | +0.05 |
| scotch:classical | white | 14 | Scotch Game: Classical Variation | C45 | Scotch: 4.Nxd4 Bc5 → Scotch: 4.Nxd4 Bc5 5.Be3 Qf6 6.c3 Nge7 7.Bc4 | 0.38 (3. d2d4) | +0.24 |
| scotch:mieses | black | 14 | Scotch Game: Schmidt Variation → Scotch Game: Mieses Variation | C45 | Scotch: 4.Nxd4 Nf6 5.Nxc6 → Scotch: Mieses, 6...Qe7 7.Qe2 | 0.38 (3. d2d4) | -0.17 |
| scotch:gambit | black | 12 | Scotch Game: Scotch Gambit → Italian Game: Classical Variation, Greco Gambit, Traditional Line | C54 | Scotch Gambit → Giuoco Piano: 6.cxd4 Bb4+ | 0.38 (3. d2d4) | +0.00 |
| pirc | both | 10 | Pirc Defense: Austrian Attack | B09 | Pirc: Austrian, 5...O-O | 0.21 (3... g7g6) | +0.61 |
| pirc:c5 | white | 14 | Pirc Defense: Austrian Attack, Dragon Formation | B09 | Pirc: Austrian, 5...c5 → Pirc: Austrian, 5...c5 6.Bb5+ Bd7 7.e5 Ng4 | 0.21 (3... g7g6) | +0.39 |
| pirc:classical | black | 12 | Pirc Defense: Classical Variation → Pirc Defense: Classical Variation, Quiet System, Czech Defense | B08 | Pirc: Classical → Pirc: Classical, 5.Be2 O-O 6.O-O c6 | 0.27 (4. g1f3) | +0.56 |
| pirc:be3 | black | 12 | Pirc Defense | B07 | Pirc: 4.Be3 → Pirc: 4.Be3, 150 Attack | 0.46 (6. f2f3) | +0.29 |
| london | both | 10 | Queen's Pawn Game: Accelerated London System | D00 | Queen's Pawn: Mason Variation | 0.17 (2. c1f4) | +0.09 |
| london:c5 | white | 14 | Queen's Pawn Game: Accelerated London System → Queen's Pawn Game: London System | D02 | Queen's Pawn: Mason Variation | 0.17 (2. c1f4) | +0.14 |
| london:g6 | white | 12 | Queen's Pawn Game: Accelerated London System | D00 | Queen's Pawn: Mason Variation | 0.17 (2. c1f4) | +0.17 |
| london:nd2 | black | 14 | Queen's Pawn Game: Accelerated London System | D00 | Queen's Pawn: Mason Variation | 0.25 (7... b8c6) | +0.11 |
| london:bxd6 | black | 14 | Queen's Pawn Game: Accelerated London System | D00 | Queen's Pawn: Mason Variation | 0.17 (2. c1f4) | +0.20 |
| vienna | both | 10 | Vienna Game: Vienna Gambit, Main Line | C29 | Vienna Gambit: 5.Nf3 | 0.36 (3. f2f4) | -0.13 |
| vienna:be7 | white | 14 | Vienna Game: Vienna Gambit, Breyer Variation | C29 | Vienna Gambit: Breyer Variation → Vienna Gambit: Breyer, 6.Qe2 Nxc3 7.dxc3 | 0.36 (3. f2f4) | -0.13 |
| vienna:nc6 | white | 12 | Vienna Game: Max Lange Defense → Bishop's Opening: Vienna Hybrid | C24 | Vienna: 2...Nc6 → Vienna: 3.Bc4 Nc6 4.d3 Na5 5.Nge2 | 0.26 (2. b1c3) | +0.16 |
| vienna:bc4 | black | 12 | Vienna Game: Stanley Variation → Bishop's Opening: Vienna Hybrid | C24 | Vienna: 3.Bc4 → Vienna: 3.Bc4 Nc6 4.d3 Na5 5.Nge2 | 0.26 (2. b1c3) | +0.19 |
| vienna:g3 | black | 12 | Vienna Game: Mieses Variation | C26 | Vienna: Smyslov Variation → Vienna: Smyslov, 3...d5, 5...Nxc3 6.bxc3 Bd6 | 0.26 (2. b1c3) | +0.04 |
| kings_gambit | both | 10 | King's Gambit Accepted: King's Knight's Gambit → King's Gambit Accepted: Kieseritzky Gambit, Berlin Defense | C39 | KGA: 3.Nf3 g5 → KGA: Kieseritsky, Berlin Defence | 0.84 (2. f2f4) | -0.72 |
| kings_gambit:declined | white | 12 | King's Gambit Declined: Classical Variation | C30 | King's Gambit: Classical KGD → Vienna: 3.Bc4 Nc6 4.d3 Bc5 5.f4 d6 6.Nf3 Bg4 | 0.84 (2. f2f4) | +0.33 |
| kings_gambit:falkbeer | white | 12 | King's Gambit Declined: Falkbeer Countergambit → King's Gambit Declined: Falkbeer Countergambit, Charousek Gambit Accepted | C32 | KGD: Falkbeer Countergambit → KGD: Falkbeer, 5.dxe4 Nxe4 6.Nf3 | 0.84 (2. f2f4) | +0.73 |
| kings_gambit:modern | white | 12 | King's Gambit Accepted: Modern Defense → King's Gambit Accepted: Abbazia Defense | C36 | KGA: Scandinavian (Abbazia) Variation → KGA: Scandinavian, Modern, 5.Bc4 | 0.84 (2. f2f4) | +0.00 |
| kings_gambit:bishops | black | 12 | King's Gambit Accepted: Bishop's Gambit → King's Gambit Accepted: Bishop's Gambit, Bogoljubow Defense | C33 | KGA: Bishop's Gambit → KGA: Bishop's Gambit, Jaenisch Variation | 0.84 (2. f2f4) | -0.32 |
| kings_gambit:hanstein | black | 12 | King's Gambit Accepted: King's Knight's Gambit → King's Gambit Accepted: Hanstein Gambit | C38 | KGA: 3.Nf3 g5 4.Bc4 → KGA: Hanstein Gambit | 0.84 (2. f2f4) | -1.49 |
| benoni:re8 | white | 20 | Benoni Defense: Classical Variation, Czerniak Defense | A78 | Benoni: Classical, Main Line → Benoni: Classical, Main Line, 10.Nd2 Na6 | 0.20 (2... c7c5) | +0.52 |
| benoni:a6 | white | 20 | Benoni Defense: Classical Variation, Main Line → Benoni Defense: Classical Variation, Argentine Counterattack | A75 | Benoni: Classical, 9.O-O a6 → Benoni: Classical, 9.O-O a6 10.a4 Bg4 | 0.20 (2... c7c5) | +0.54 |
| benoni:classical | black | 16 | Benoni Defense: Classical Variation | A72 | Benoni: Classical → Benoni: Classical, 8.Be2 O-O | 0.20 (2... c7c5) | +0.49 |
| benoni:fianchetto | black | 16 | Benoni Defense: Modern Variation → Benoni Defense: Fianchetto Variation | A62 | Benoni: 4.Nc3 exd5 5.cxd5 d6 6.Nf3 → Benoni: Fianchetto, 8.Bg2 O-O | 0.25 (7. g2g3) | +0.20 |
| benoni:taimanov | black | 16 | Benoni Defense: Pawn Storm Variation → Benoni Defense: Taimanov Variation | A67 | Benoni: Four Pawns Attack → Benoni: Four Pawns, Taimanov, 8...Nfd7 | 0.20 (2... c7c5) | +0.79 |
| catalan | both | 10 | Catalan Opening: Open Defense → Catalan Opening: Closed | E06 | Catalan: Closed → Catalan: Closed, 5.Nf3 O-O | 0.16 (1. d2d4) | +0.14 |
| catalan:open | white | 14 | Catalan Opening: Open Defense → Catalan Opening: Open Defense, Classical Line | E05 | Catalan: Open → Catalan: Open, Classical Main Line | 0.16 (1. d2d4) | +0.16 |
| catalan:bb4 | white | 12 | Catalan Opening → Bogo-Indian Defense: Retreat Variation | E11 | Catalan: 3...Bb4+ → Bogo-Indian: 4.Bd2 Be7 5.g3 d5 6.Bg2 O-O | 0.16 (1. d2d4) | +0.03 |
| catalan:qc2 | black | 16 | Catalan Opening: Open Defense, Classical Line | E05 | Catalan: Open, Classical, 7.Qc2 → Catalan: Open, Classical, 8.a4 Bd7 | 0.16 (1. d2d4) | +0.07 |
| catalan:ne5 | black | 16 | Catalan Opening: Open Defense, Classical Line | E05 | Catalan: Open, Classical, 7.Ne5 | 0.16 (1. d2d4) | +0.16 |
| trompowsky | both | 10 | Trompowsky Attack | A45 | Trompowsky: 2...Ne4 → Trompowsky: 2...Ne4 3.Bf4 c5 4.f3 Qa5+ | 0.33 (3... c7c5) | +0.62 |
| trompowsky:e6 | white | 12 | Trompowsky Attack: Classical Defense → Trompowsky Attack: Classical Defense, Big Center Variation | A45 | Trompowsky: 2...e6 → Torre Attack: 3...h6 4.Bxf6 Qxf6 5.e4 d6 6.Nc3 Nd7 | 0.17 (2. c1g5) | -0.04 |
| trompowsky:d5 | white | 12 | Trompowsky Attack | A45 | Trompowsky: 2...d5 → Trompowsky: 2...d5 3.Bxf6 exf6 4.e3 Bd6 | 0.17 (2. c1g5) | -0.09 |
| trompowsky:bh4 | black | 12 | Trompowsky Attack: Edge Variation | A45 | Trompowsky: 2...Ne4 3.Bh4 → Trompowsky: 2...Ne4 3.Bh4 c5 4.f3 | 0.48 (3. g5h4) | -0.14 |
| trompowsky:d5_advance | black | 12 | Trompowsky Attack | A45 | Trompowsky: 2...Ne4 3.Bf4 c5 4.d5 → Trompowsky: 2...Ne4 3.Bf4 c5 4.d5 Qb6 | 0.33 (3... c7c5) | +0.44 |

## Names

The names the apps show are short labels in the six UI languages, written
for MoveAPiece with the two collections as references; the table above lets
every one be compared with what the collections call the line.

- Where chess-openings has a name of its own for the variation, the label is
  that name, shortened to the variation's part.
- Where the label would not tell the line from its neighbours, or the name
  belongs to a line that differs from the one drilled, the label is the move
  or the parent variation with the move: "4…b6" in the Nimzo-Indian (the
  Fischer Variation proper goes on 5.Ne2 Ba6), "4.Be3" in the Pirc (the 150
  Attack has Nf3, the line drilled f3), "2.g3" in the English (the main line
  is a Reversed Dragon as well), "Classical Variation, 6…c5" in the King's
  Indian, the London lines.
- Where the two collections disagree, the apps use:

| Variation | chess-openings | Scid | In the apps |
|---|---|---|---|
| King's Indian, 7...Nc6 8.d5 Ne7 | Orthodox Variation, Aronin-Taimanov Defense | Mar del Plata | Mar del Plata Variation |
| King's Indian, 6.Be2 e5 7.O-O | Orthodox Variation | (by move) | Classical Variation |
| Caro-Kann, 4...Nd7 | Karpov Variation | Steinitz Variation | Karpov Variation |
| Slav, 4...a6 | Chebanenko Variation | Chameleon Variation | Chebanenko Variation |
| Scandinavian, 3...Qd6 | Gubinsky-Melts Defense | Schiller Defence | Gubinsky-Melts Defense (3...Qd6) |
| Vienna, 3.g3 | Mieses Variation | Smyslov Variation | Mieses Variation (3.g3) |
| King's Gambit, 3...d5 | Modern Defense | Scandinavian (Abbazia) Variation | Modern Defense (3...d5) |
| Benoni, 9...Re8 | Czerniak Defense | Main Line | Classical Variation, Czerniak Defense |

Neither collection has names in other languages than English. The German,
French, Spanish, Italian and Dutch names are translations made for
MoveAPiece; moves in a name are written with the English piece letters, as
in the apps' move list.

## Not covered

- The selection says nothing about how often a line is played. Among the
  lines of an opening the trainer picks by what the trainee knows, not by
  how common a line is.
- Beyond the checks above, the lines, their names and the translations have
  had no review by an opening expert or by native speakers.
- How often Maia leaves a variation is in MAIA_PROVENANCE.md ("Leaving a
  trainer line").
