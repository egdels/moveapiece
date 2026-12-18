# Maia model provenance

Both apps run the Maia-3 5M network as an NCNN model: `maia3-5m.ncnn.param`
with `maia3-5m.ncnn.bin` in `app/src/main/assets/maia/`, which the desktop
build copies into its own resources. `tools/maia960-eval/maia3-5m.onnx` is the
same network as an ONNX file; the apps ran it on ONNX Runtime before, and the
measurements of that tool still do. This file records where the network comes
from and how the conversions were verified.

## Upstream source

- Project: <https://github.com/CSSLab/maia3> (Maia-3, the successor of the
  lc0-based Maia 1 networks MoveAPiece shipped up to 1.5.2)
- Code revision used for loading and as the reference implementation:
  `1e13597c42d4858b7cfd7cfdae01e297263364b2`
- Weights: <https://huggingface.co/UofTCSSLab/Maia3-5M>, revision
  `b6559de2398d7140b985f28fd2c19fb5e47ddabe`, file `maia3-5m.pt`
  (20,968,049 bytes, SHA-256
  `ba14208b2992d85502f5fb501934abf6aaaeb355e9f3fdf90e326911f562524f`)
- License: AGPL-3.0 (`LICENSE` of the `maia3` repository; the model card
  refers to the repository for the license of code and weights)
- Paper: Monroe et al., "Chessformer: A Unified Architecture for Chess
  Modeling", ICLR 2026, <https://arxiv.org/abs/2605.19091>

## Model

An encoder-only transformer with one token per square (5,230,084 parameters,
8 blocks, width 256, 8 heads, 8 positions of history). Configuration
`maia3-5m` in the reference implementation's `model_registry.py`.

## Conversion

### ONNX (the measuring tool, formerly both apps)

- Tool: `tools/maia3/export_onnx.py` in this repository, run with Python 3.11
  and the package versions in `tools/maia3/requirements.txt` (PyTorch 2.14.1,
  legacy TorchScript exporter, opset 17)
- Command:
  `python export_onnx.py --maia3-repo <maia3 checkout> --out maia3-5m.onnx --golden maia3_golden.txt`
- One change to the graph: PyTorch's ONNX exporter cannot export
  `torch.nn.RMSNorm`, so the script replaces the 16 `RMSNorm` modules by the
  same arithmetic written out (`x * rsqrt(mean(x², last dim) + eps) * weight`).
  The weights are untouched.
- Only the policy and the win/draw/loss output are exported; the model's
  third output (a thinking-time estimate) is not used.
- Result: `maia3-5m.onnx`, 20,990,437 bytes, SHA-256
  `f72550295eaaf66d8d8c94c5554cf5c3742dfd07f153d758b0d7baf0206ec589`.
  Two runs on the same machine (macOS, Apple Silicon) produced the same
  bytes; other platforms or package versions were not tried.

### NCNN (both apps)

- Tool: `tools/maia3/export_ncnn.py` in this repository, from the same
  checkpoint and with the same Python environment as above; the converter
  `pnnx` and the `ncnn` Python package are pinned in
  `tools/maia3/requirements.txt` to the release of the NCNN the app builds
  (`app/src/main/cpp/ncnn`).
- Command:
  `python export_ncnn.py --maia3-repo <maia3 checkout> --out maia3-5m`
- NCNN cannot run the network as the reference implementation writes it: its
  converter leaves operations behind that NCNN has no layer for. The script
  therefore writes the network out again from the same weights, in operations
  NCNN has, with the interface below unchanged:
  - the attention is spelled out (three projections, the bias matrix added
    before the softmax) instead of `torch.nn.MultiheadAttention` with a mask;
  - the bias matrix comes from one matrix product with the shared weight
    instead of an einsum;
  - the two rating embeddings are folded into the first projection, which is
    linear in them;
  - the 256 promotion slots are cut out of the move matrix in one piece
    instead of being picked one by one;
  - `torch.nn.RMSNorm` is written out as for ONNX.
  The weights are untouched apart from that folding, and are stored and
  computed in single precision.
- Result: `maia3-5m.ncnn.param`, 25,278 bytes, SHA-256
  `2dcd96322453876f2e0661938637f055b10263fee02af953b4666fc18f194f40`, and
  `maia3-5m.ncnn.bin`, 20,460,904 bytes, SHA-256
  `ed8b736b170a4f9222f2c8ff04b8f166d28b7b8634d93e9182ff6ac14c50c390`.
  Two runs on the same machine (macOS, Apple Silicon) produced the same
  bytes; other platforms or package versions were not tried.
- NCNN names the inputs `in0`, `in1`, `in2` and the outputs `out0`, `out1`,
  in the order below, and has no batch dimension.

Interface:

```
Input:  tokens    [1, 64, 97]  float32
Input:  self_elo  [1]          float32
Input:  oppo_elo  [1]          float32
Output: policy    [1, 4352]    float32
Output: wdl       [1, 3]       float32   (logits: loss, draw, win)
```

- `tokens`: one row per square (a1 = 0 … h8 = 63). 8 history steps of 12
  channels each, oldest first, the current position last: own pawn, knight,
  bishop, rook, queen, king, then the opponent's. Each position is taken from
  its own side to move's point of view (Black to move: board flipped top to
  bottom, colours swapped). A history shorter than 8 is filled up at the front
  with its oldest position. The last channel is a clock value the reference
  engine sets to 0.
- `self_elo` / `oppo_elo`: ratings of the side to move and of the opponent,
  0–5000. MoveAPiece passes the chosen rating for both, like the reference
  engine's `Elo` option.
- `policy`: `from * 64 + to` for the 4096 square pairs, then 256 promotion
  slots (`a7a8q, a7a8r, a7a8b, a7a8n, a7b8q, …`), from the side to move's
  point of view. Castling is the plain king move.

These rules are implemented in `core` (`MaiaPositionEncoder`,
`MaiaMoveIndexer`, `MaiaEngine`), following `dataset.py`, `utils.py` and
`uci.py` of the reference implementation.

## Verification

`export_onnx.py` runs every test position through the PyTorch original and
through the exported file and stops if they differ. Over 131 positions at five
ratings each (800, 1100, 1500, 1900, 2400) the largest difference between any
two logits was 2.6e-05.

The same run writes
`desktop/src/test/resources/de/schliweb/moveapiece/desktop/maia3_golden.txt`:
the PyTorch model's top move wherever it leads the runner-up by at least five
percentage points, 529 cases. `MaiaEngineGoldenTest` plays each of them through
`MaiaEngine` and the NCNN model, on the NCNN library the desktop build makes
for its host, and expects the same move; `GoldenCheck` in
`tools/maia960-eval` does the same for an ONNX file. The positions are
eleven hand-picked lines (openings, castling, a repeated position, promotions
that are and are not the best move, an en passant capture on offer) and
positions from twelve random move sequences.

`export_ncnn.py` compares twice: the rewritten network with the original in
PyTorch, and the NCNN model, run by NCNN, with the original again - on the
same 131 positions at the same five ratings, in half of the cases with a
different rating for the opponent. The largest difference between any two
logits was 2.0e-05 and 2.5e-05, and the script stops above 1e-3 or if NCNN
prefers another move anywhere.

`MaiaNcnnGoldenTest` (an instrumented test of the Android app) plays the 529
cases of `maia3_golden.txt` through `MaiaEngine` and the NCNN model as the app
ships it, and expects the same move with the same probability to three
places. It passed on an emulator (arm64).

`MaiaEngineSmokeTest` checks the starting position (e2e4, 64 % at 1500);
`MaiaMoveIndexerTest` and `MaiaPositionEncoderTest` cover the move slots and
the input layout without the model.

## Chess960

Maia-3 was trained on standard games only. MoveAPiece still offers it as a
Chess960 opponent, based on this measurement (2026-10-18): move-matching
accuracy (the network's top legal move against the move actually played) on
500 rated Lichess games each from August 2026, blitz and slower, with both
players' ratings as input.

| Plies | Standard | Chess960 |
|---|---|---|
| 0-9 | 49.9 % | 31.1 % |
| 10-29 | 52.4 % | 45.1 % |
| 30+ | 56.5 % | 54.8 % |
| All | 54.4 % | 48.3 % |

Castling is the weak spot. The network only knows castling as the king's
move to the g- or c-file. `MaiaMoveIndexer.indexOf(Board, Move)` therefore
scores a Chess960 castle (the king onto its own rook) by that slot, or by the
rook's move when the king already stands on its castling square. With it,
the network's top move is the castle in 19.9 % of the positions where the
player castled (top 3: 34.8 %); scored by the king-onto-rook slot it was
2.8 %.

Even so, Maia castled far less often than human players, so
`MaiaMoveIndexer.logitOf` adds `CHESS960_CASTLE_BONUS` (1.0) to a Chess960
castle's logit. The value was calibrated on 1000 rated Chess960 games
(Lichess, August 2026, blitz and slower) and checked on 1000 further games:

| Bonus | Accuracy | Castle top when the player castled | Maia's castles / players' castles |
|---|---|---|---|
| 0 | 50.97 % | 17.2 % | 448 / 1220 |
| 1 | 51.03 % | 34.7 % | 1205 / 1220 |

(held-out games, counted over positions where castling was legal). Scoring
the castle by the standard castling slot (e1g1/e1c1) instead was worse (11 %
castle hits). In play against Stockfish, Maia now castles in 35–39 % of its
Chess960 games instead of 17–19 %, at unchanged strength. **The bonus belongs
to this mapping and to `maia3-5m.onnx`: it has to be measured again whenever
either changes.** Harness, data and numbers: `tools/maia960-eval/REPORT.md`.

Where the castle and the king's plain step to its castling square share a
slot (king next to that square, e.g. king b1, rook a1, castling square c1),
the step gets no bonus, so the castle always ranks first. Human players
castled in 286 of the 291 such positions in which they played one of the two.

Strength: against Stockfish at fixed strength, Maia plays about 200 Elo
(Stockfish's scale) weaker in Chess960 than in standard chess at every
rating, with the order of the ratings kept. The castling bonus does not
change that. Move-matching accuracy from ply 20 on is close to standard chess
(54.9 % against 56.4 %), so the gap lies in the opening.

Known limitation: the network itself still cannot tell the castle and the
plain king step on a shared slot apart. Only training on Chess960 games
would fix this and the weaker opening play. That is not
done: the `maia3` repository has inference code only, no training code, so
data preparation and training would have to be written from scratch, though
the data exists (about 29.8 million rated Chess960 games in the Lichess
database). A fine-tuned network would be a derivative under AGPL-3.0 and
need its own provenance record.

## Opening sampling

The highest-scoring legal move alone opens every standard game the same way
(Maia against Maia: two lines in 100 games). In a standard game started with
New Game from the start position, Maia therefore samples its first two own
moves from the network's own distribution (temperature 1.0) and plays its
top move from then on (`MaiaOpeningSampling`). Never in Chess960, in a game
continued from the Opening Trainer, from a position taken from the board or
from an import.

Measured in `tools/maia960-eval/REPORT.md` ("Study: more variety in Maia's
standard openings") against 11 settings and 1000 Lichess games per rating
band: White's first move is as distributed as in human games of the same
rating (total variation distance 0.08–0.09, argmax 0.39–0.41), 24 opening
families instead of two, 0.06 % of the sampled moves lose more than 200 cp,
and the strength against Stockfish shifts by −18 Elo (95 % CI −57 to +20).

## Leaving a trainer line

In the Opening Trainer the book side plays a fixed line. With "Opponent may
leave the line (Maia)" it asks Maia before each of its moves, at the rating
last chosen for Maia. Left to itself Maia would hardly ever play a line of
the trainer: over the 20 lines and both colours it follows one to the end in
1.1 % of the games at rating 1500 when it draws from its own distribution,
and its top move alone stays in 2 of the 40 cases. Most of the time it has
left before the opening is on the board (1.d4 has 24 % at 1500, 1...c5 15 %).

So the choice is narrowed in two ways:

- Every line names its **defining moves** (`OpeningLine.definingPlies`, e.g.
  1.d4 d5 2.c4 e6 for the Queen's Gambit Declined). These are always played.
- After them Maia draws from the network's own distribution over the line's
  move, counted three times, and every other move with a probability of at
  least 10 % (`MaiaLineDeviation`). A rarer move is never played, so a
  deviation is always something players of that rating commonly do there.

A move other than the line's ends the drill; from then on Maia plays its top
move, as in any game taken over from the trainer.

Share of games in which the line is played to its end, over the 20 lines and
both colours (computed from the policy, nothing is drawn):

| Rating | Maia's own distribution | Rule above: mean | lowest | highest |
|---|---|---|---|---|
| 800 | 0.2 % | 33 % | 0 % | 96 % |
| 1100 | 0.6 % | 38 % | 1 % | 100 % |
| 1500 | 1.1 % | 46 % | 4 % | 100 % |
| 1900 | 2.0 % | 53 % | 7 % | 100 % |
| 2400 | 3.7 % | 61 % | 15 % | 100 % |

The spread between lines is wide: where the line's moves are the ones
players of that rating play anyway (the Open Sicilian after 4.Nxd4), Maia
stays in it; where they are rare at that level (the Slav's 4...dxc4 with
5 % at 1500) it almost always leaves. The numbers per line, the weight of
three and the 10 % bar: `tools/maia960-eval/REPORT.md` ("Study: Maia leaving
a trainer line"), reproduced by `LineDeviationReport`. The numbers are for
the 20 main lines. With "Play variations" as well, a line is played to its
end less often - 21 %, 25 %, 32 %, 44 % and 62 % at the five ratings, as the
mean over openings and colours with each of an opening's lines equally
likely - because the variations are longer and several of their moves are
rare at these levels. Letting Maia choose among the variations instead of
ending the drill was measured as an alternative: it does not keep the drills
going more often and nearly removes the rarer variations (REPORT.md, "Study:
Maia and the trainer's variations", reproduced by
`VariationDeviationReport`). The app leaves the choice of the variation to
the trainer - a line the trainee does not know yet three times as often as
one that is solid - and lets Maia leave it after its defining moves. **Both constants and
the defining moves belong to `maia3-5m.onnx` and to the 20 lines: they have
to be measured again whenever either changes.**

## Judging mistakes

After a game analysis the network's probabilities are added up over the good
moves in each position where a mistake was played (`MistakeInsight`): those of
the engine's three best moves that are within half a pawn of the best. The
rating is Maia's own in a game against it, otherwise 1500. From 60 % the
mistake is called avoidable, below 20 % hard to see. Never in Chess960.

Checked on 6395 positions from rated Lichess games of players rated 1000 to
2200, 10 minutes and slower, with the rating taken to be 1500 and three lines,
as in the apps: 84 % of the players found a good move in the first group and
17 % in the second. The further a player is from 1500, the less it fits: in the
first group it was 75 % at 1000 and 94 % at 2200, in the second 9 % and 37 %.
That is why the report names the rating.

"Hard to see" is only said if hardly anyone plays another sound move either (one
that loses less than a pawn and a half), and not at all if all three lines are
sound and there may be more. Without that rule 26 of 72 such verdicts were wrong
in a deeper search, with it 1 of 35.

**Both limits belong to `maia3-5m.onnx`: they have to be measured again whenever
it changes.**

## Thinking time

In a game with a clock Maia waits before it moves (`MaiaThinkingTime`). The
network knows nothing of clocks, but people think longer where it is less sure
of their move: over 3257 moves of 94 players from rated Lichess games (rated
1000 to 2200, most of them 10 minutes) the rank correlation between its top
probability and the time used is -0.32.

The usual time for a move is 2 seconds where the network is sure and up to 10
where it is not, for a game of 10 minutes; in a shorter game less in proportion,
in a longer one not more. The first seven moves are faster (in a game set up
from a position without all 32 pieces none are), and a random factor
(log-normal, 0.7) spreads the times. Scaled to 10 minutes, quartiles in seconds:

| Top probability | Players | Maia |
|---|---|---|
| 20 - 40 % | 4 / 8 / 16 | 5 / 8 / 11 |
| 40 - 60 % | 3 / 6 / 13 | 4 / 6 / 9 |
| 60 - 80 % | 2 / 5 / 9 | 3 / 4 / 7 |
| 80 - 100 % | 1 / 3 / 5 | 2 / 3 / 4 |

People's very long thoughts are left out on purpose: no wait is longer than 15
seconds, nor than a twentieth of the time Maia has left.

## Not covered

- Apart from the first two moves above and the book side of a trainer line,
  the model plays the reference presets' way: the highest-scoring legal
  move. The opening sampling, the Chess960 castling bonus and the choice in
  a trainer line are MoveAPiece's own additions.
- How strong or how human-like the moves are with which Maia leaves a line
  was not measured beyond their probability of at least 10 %; the opening
  study above found 0.06 % of freely drawn first moves losing more than
  200 cp.
- The desktop app's NCNN library was run on an Apple Silicon Mac; on Intel
  Macs, Linux and Windows only CI builds and exercises it.
- No automated Android instrumented test for the Maia UI.
- The Android app's NCNN library was run on an arm64 emulator; its 32-bit ARM
  and x86_64 builds were built but not run.
