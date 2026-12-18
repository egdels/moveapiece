# Third-Party Notices

This project (MoveAPiece) is licensed under the GNU General Public License v3.0
(see `LICENSE`), as required by its use of Stockfish.

The apps show the components they contain, with copyright holders and full
license texts, under Licenses in their menu: that page is
`OPEN-SOURCE-LICENSES.md`. Update it together with this file whenever a
dependency is added, removed or changes its license.

## Source code dependencies

| Component | License | Source |
|---|---|---|
| Stockfish (`app/src/main/cpp/stockfish`, git submodule, pinned to tag `sf_19`, commit `edb0d9db6731067ec50ce619ff372b463bc4dd5d`) | GPLv3 | https://github.com/official-stockfish/Stockfish |
| chesslib, upstream master after 1.3.7 with the Chess960 castling fix and the commons-lang3 fix (upstream pull requests #143 and #144), bundled as source in `third_party/chesslib` until upstream releases them; changes in `third_party/chesslib/moveapiece-changes.diff` | Apache 2.0 | https://github.com/bhlangonijr/chesslib |
| Apache Commons Lang3 3.18.0 (transitive dependency of chesslib above, both `app` and `desktop`) | Apache 2.0 | https://github.com/apache/commons-lang |
| AndroidX (appcompat, constraintlayout) | Apache 2.0 | https://developer.android.com/jetpack/androidx |
| Material Components for Android | Apache 2.0 | https://github.com/material-components/material-components-android |
| CameraX 1.6.2 (`app`: camera-camera2, camera-lifecycle, camera-view and what they bring along - camera-core, camera-video, camera-camera2-pipe, featurecombinationquery, viewfinder-core 1.5.1; live camera picture for reading a position from a photo of the board) | Apache 2.0 | https://developer.android.com/jetpack/androidx/releases/camera |
| libyuv (compiled into `libimage_processing_util_jni.so` of CameraX's camera-core) | BSD 3-Clause | https://chromium.googlesource.com/libyuv/libyuv |
| AndroidX Media3 1.9.0 (media3-common, -container, -muxer; transitive dependency of CameraX's camera-video) | Apache 2.0 | https://github.com/androidx/media |
| Guava 33.3.1-android with failureaccess 1.0.2 (transitive dependency of CameraX; before, only its ListenableFuture came with AndroidX) | Apache 2.0 | https://github.com/google/guava |
| Dagger 2.59 (transitive dependency of CameraX's camera-camera2-pipe), with javax.inject 1 and jakarta.inject-api 2.0.1 | Apache 2.0 | https://github.com/google/dagger, https://github.com/javax-inject/javax-inject, https://github.com/eclipse-ee4j/injection-api |
| Annotations that come with Guava and CameraX: AutoValue annotations 1.6.3, JSR 305 3.0.2, J2ObjC annotations 3.0.0, Error Prone annotations 2.28.0 | Apache 2.0 | https://github.com/google/auto, https://github.com/findbugsproject/findbugs, https://github.com/google/j2objc, https://github.com/google/error-prone |
| Checker Framework qualifiers 3.43.0 (transitive dependency of Guava) | MIT | https://github.com/typetools/checker-framework |
| AtomicFU 0.28.0 (transitive dependency of CameraX, with kotlinx.coroutines 1.9.0) | Apache 2.0 | https://github.com/Kotlin/kotlinx-atomicfu |
| JavaFX (OpenJFX) 24.0.2 (`desktop` UI toolkit: javafx-controls/-graphics/-base/-media) | GPLv2 + Classpath Exception | https://github.com/openjdk/jfx |
| bluez-dbus 0.3.5 (`desktop`, Linux Pegasus BLE transport) | MIT | https://github.com/hypfvieh/bluez-dbus |
| dbus-java-core / dbus-java-transport-native-unixsocket 5.2.0 (`desktop`, transitive/direct deps of bluez-dbus above) | MIT | https://github.com/hypfvieh/dbus-java |
| SLF4J API 2.0.18 (`desktop`, transitive dependency of dbus-java-core above) | MIT | https://www.slf4j.org/ |
| jSerialComm 2.11.4 (`desktop`, serial ports for DGT e-Boards on USB or classic Bluetooth; small native library per OS inside the jar) | Apache 2.0 (dual-licensed with LGPL 3) | https://github.com/Fazecast/jSerialComm |
| ONNX Runtime (`desktop` only: runs the Maia neural network there - see below; `core` only compiles against its API, `compileOnly`, in `OnnxMaiaNetwork` and `OnnxPieceClassifier`, and `desktop` supplies the `onnxruntime` JVM artifact, 1.29.0 on Apple Silicon/Linux/Windows hosts and 1.16.3 when built on an Intel Mac (`ext.onnxruntimeVersion` in the root `build.gradle`; osx-x64 natives were dropped from 1.24.0 onward and 1.17.0+ requires macOS 13.3). The Android app does not contain it) | MIT | https://github.com/microsoft/onnxruntime |
| NCNN (`app` only: runs the Maia neural network and the piece recogniser there - see below; `app/src/main/cpp/ncnn`, git submodule, pinned to tag `20261020`, commit `7e36d25cb153092ba87a60530455c7376fedf452`; sources not modified) | BSD 3-Clause; contains math routines under the zlib License (`neon_mathfun.h`, `sse_mathfun.h`, `avx_mathfun.h`) | https://github.com/Tencent/ncnn |
| LLVM libc++ and OpenMP runtime of the Android NDK (linked statically into `libmoveapiece_ncnn.so`) | Apache 2.0 with LLVM Exceptions | https://llvm.org |

### NCNN (Android)

Built from source by `app/ncnn.gradle` for every ABI: CPU only, single
precision arithmetic only, reduced to the layers of the two bundled networks
(`app/src/main/cpp/ncnn-bridge/ncnn_config.cmake`), and linked statically into
`app/src/main/jniLibs/<ABI>/libmoveapiece_ncnn.so` together with the JNI bridge
`app/src/main/cpp/ncnn-bridge/ncnn_jni.cpp`, which `NcnnNet` (Java) talks to.
NCNN makes no network calls and contains no telemetry.

The Android app ran both networks on ONNX Runtime before
(`onnxruntime-android`), whose telemetry had to be stripped from the merged
manifest. That library is gone from the app; `app/src/main/AndroidManifest.xml`
still strips `INTERNET` and `ACCESS_NETWORK_STATE`, should any library ever
declare them.

### ONNX Runtime's bundled telemetry (desktop, disabled)

Microsoft's "1DS"/OneCollector telemetry system (`onnxruntime/core/platform/
posix/telemetry.cc` on macOS/Linux) is compiled into the shared native
`libonnxruntime` core of the JVM `onnxruntime` artifact:
`OrtEnvironment.getEnvironment()` starts it unconditionally, evidenced by a
`Failed to persist telemetry device ID` warning and a per-install UUID it
tries to write to disk on every run that loads a Maia model (see the
now-removed `:memory:.ses` `.gitignore` entry). MoveAPiece has no use for
this - it stays fully offline on every platform.
Two changes address this:

- `OnnxMaiaNetwork` and `OnnxPieceClassifier` (`:core`) call the
  official `OrtEnvironment.setTelemetry(false)` right after
  `OrtEnvironment.getEnvironment()` - the documented API for disabling
  telemetry *event collection/sending*. It doesn't suppress the device-ID
  bootstrap above (that already runs by the time this call executes).
- Desktop's jpackage entry point (`desktop/.../Launcher.java`, not
  `DesktopApp` - see its Javadoc) actually prevents the bootstrap: it
  re-execs itself once with the `ORT_DISABLE_TELEMETRY=1` environment
  variable set (a real OS env var the native library reads via `getenv()`
  before any Java code runs, so it can't be set from within the same
  process after the fact) before continuing into `DesktopApp.main()`.
  Verified against a real `jpackageAppImage` build: neither the warning nor
  the device-ID file appear, the app starts and plays normally, and the
  relaunch is invisible - it only affects the packaged app, not
  `:desktop:run` dev mode, which goes through `DesktopApp` directly.

## NNUE evaluation network

Originally obtained from the Stockfish project's own network distribution
(`tests.stockfishchess.org` / `data.stockfishchess.org`), pinned by filename
(which itself encodes the SHA-256 prefix) and verified against a full SHA-256
checksum recorded in `app/stockfish.gradle`. Committed in this repo under
`app/nnue-nets/` (xz-compressed) so the build needs no network
access — `app/stockfish.gradle` decompresses/verifies it from there,
falling back to the original download only if that copy is missing or fails
verification:

- `nn-1a298aa575a0.nnue`

This is a Stockfish project artifact and falls under the same GPLv3 terms.
The engine binary is built with `NNUE_EMBEDDING_OFF` so the network is not
duplicated into each of the three ABI binaries; instead it ships once as an APK
asset (`app/build/generated/nnueAssets`, populated by the `installNnueAssets`
Gradle task) and is extracted to app-private storage at first launch by
`NnueAssets.java`, then pointed to via the standard UCI `EvalFile` option.

## Piece recogniser (reading a position from a photo, Android)

`app/src/main/assets/vision/piece_recogniser.ncnn.param` and
`piece_recogniser.ncnn.bin`, run via NCNN (see above): says which piece stands
on a square in a photo of a DGT Pegasus - see `BoardPhotoFlow` (Android) and
`BoardPhotoRecognizer` (`core`). `training/piece_recogniser.fp16.onnx` is the
same network as an ONNX file, for the tests of `core` and the tools in
`training/`; it is in no app.

- Source: trained for MoveAPiece on our own photos and videos of the board and
  its pieces; pipeline in `training/`, everything that went into the file with
  checksums in `BOARD_VISION_PROVENANCE.md`.
- License: GPLv3, like the rest of the project.
- Start weights: the network was initialised from torchvision's
  MobileNetV3-Small weights `IMAGENET1K_V1`
  (https://github.com/pytorch/vision, BSD 3-Clause, Copyright (c) Soumith
  Chintala 2016), which were trained on ImageNet-1k. ImageNet's terms of
  access allow the database to be used only for non-commercial research and
  educational purposes; whether this affects the weights is not settled. See
  `BOARD_VISION_PROVENANCE.md`, "The start weights".

## Maia neural network (human-like opponent, desktop and Android)

The same weights in the format of each platform's library, as an
alternative, human-like opponent to Stockfish - see
`GameController#startMaiaGame` (desktop) and `MainActivity#loadMaiaEngine`
(Android). The rating to play at is an input of the model:

- `desktop/src/main/resources/de/schliweb/moveapiece/desktop/maia/maia3-5m.onnx`,
  run via ONNX Runtime
- `app/src/main/assets/maia/maia3-5m.ncnn.param` and `maia3-5m.ncnn.bin`, run
  via NCNN

- Source: the Maia-3 5M weights published by the University of Toronto
  CSSLab (https://github.com/CSSLab/maia3,
  https://huggingface.co/UofTCSSLab/Maia3-5M), converted to ONNX with
  `tools/maia3/export_onnx.py` and to NCNN with `tools/maia3/export_ncnn.py`
- License: AGPL-3.0 (the license of the `maia3` repository, which its model
  card names for code and weights). GPLv3 section 13 and AGPLv3 section 13
  allow combining the two; the model file stays under AGPL-3.0, and whoever
  runs a modified MoveAPiece for others over a network has to offer them the
  source.
- Full provenance (upstream revisions, SHA-256 of the original checkpoint and
  of the converted files, the model's interface, and how the conversion was
  verified against the PyTorch original): see `MAIA_PROVENANCE.md`

`desktop/src/test/resources/de/schliweb/moveapiece/desktop/maia3_golden.txt`
(test data only, not shipped) lists moves the PyTorch original picks; it is
written by the same script.

The Chess960 castling bonus (`MaiaMoveIndexer.CHESS960_CASTLE_BONUS`) was
calibrated on games from the Lichess database (https://database.lichess.org,
released under CC0), and the move sequence in `MaiaEngineChess960Test` comes
from one of those games. They were measured with `tools/maia960-eval/` (a
development tool only, not part of the shipped apps and in the build only with
`-Pmaia960eval`); its `reproduce.sh` downloads the data, none of which is in
the repository.

## Tactics puzzles

One file, copied by each app's build into its resources (desktop:
`de/schliweb/moveapiece/desktop/puzzles/puzzles.csv`) or assets (Android:
`puzzles.csv`):

- `puzzles/puzzles.csv`: 20,566 puzzles selected from the Lichess puzzle
  database (https://database.lichess.org/#puzzles) by
  `tools/puzzle-export/export_puzzles.py`
- License: CC0 (public domain dedication), as stated on the database page;
  no attribution is required, the source is named here and in the apps'
  help and licenses page all the same
- Full provenance (the dump used and its SHA-256, the selection rules, the
  file format and how every puzzle is checked): see `PUZZLE_PROVENANCE.md`

## Chess piece artwork (and app icon)

`app/src/main/res/drawable-nodpi/piece_*.png`, rasterized from the **cburnett**
SVG piece set bundled with Lichess's `lila` project:

- Source: https://github.com/lichess-org/lila/tree/master/public/piece/cburnett
- Original author: Colin M.L. Burnett
- License: GPL (see https://en.wikipedia.org/wiki/User:Cburnett/GFDL, the set
  is dual GPL/CC-BY-SA and is distributed under the GPL as part of `lila`)

Rasterized to 256x256 PNG via `rsvg-convert`; no other modifications made.

The app icon (`ic_launcher_foreground.png`, `mipmap/ic_launcher*.png`,
`fastlane/.../images/icon.png`) reuses this same `piece_wn.png` (white
knight) artwork, re-cropped and centered to fit Android's adaptive-icon
safe zone on the app's brand-green background — same source, same license,
no separate provenance.

## Sound effects

`app/src/main/res/raw/{move,capture,check}.mp3`, from the **sfx** sound set
bundled with Lichess's `lila` project:

- Source: https://github.com/lichess-org/lila/tree/master/public/sound/sfx
- Author: [Enigmahack](https://github.com/Enigmahack)
- License: AGPLv3+ (per `lila`'s own `COPYING.md`, table of per-directory
  exceptions to its default AGPLv3 code license)

Note: `lila`'s **default** sound set (`public/sound/standard`) is explicitly
listed in that same `COPYING.md` as a non-free, undocumented-license
exception ("The other sounds in public/sound") and was deliberately *not*
used here for that reason. `sfx` is one of the few sound directories `lila`
itself documents under a free license.

No modifications made beyond selecting three of the set's files.

## Pegasus board integration

`pegasus-core/` and `app/src/main/java/de/schliweb/pegasus/bluetooth/` are
copied verbatim from the user's own separate "pegasus" project (BLE
transport, DGT protocol parsing, occupancy-based move detection, LED
guidance for the physical DGT Pegasus chess board), not a third-party
dependency. License: GPLv3, same as MoveAPiece itself. Copied wholesale rather
than referenced as a git submodule so MoveAPiece's build and CI stay fully
reproducible from MoveAPiece's own git history alone; the source project's own
remote is a private, CI-unreachable NAS. `pegasus-core` is a plain
`java-library` module with zero runtime dependencies and includes that
project's own JUnit test suite (chess rules verified via perft, move
detection, protocol parsing).

### Protocol knowledge sources

The DGT/Pegasus wire protocol implementation in `pegasus-core`
(`PegasusCommands`, `PegasusUuids`, `PegasusFrameParser`,
`PegasusMessageType`, `FieldUpdate`, `BatteryStatus` and related classes) was
developed from protocol *knowledge* documented by two open-source projects —
BLE service/characteristic UUIDs, message framing, command bytes, and
message-type semantics. **No source code from either project was copied or
translated**; each fact was independently re-implemented in Java and, where
noted in the source Javadoc's `CONFIRMED_ON_HARDWARE` /
`CONFIRMED_BY_REFERENCE_IMPLEMENTATION` / `INFERRED` / `UNKNOWN` evidence
labels, separately verified against real Pegasus hardware:

- [DGTCentaurMods](https://github.com/DGTCentaurMods/DGTCentaurMods)
  (`DGTCentaurMods/opt/DGTCentaurMods/game/pegasus.py`, a Pegasus BLE
  emulation that interoperates with the official DGT app), GPL-3.0
- [picochess](https://github.com/ffalcinelli/picochess) (`dgt/board.py`,
  the classic DGT electronic-board serial protocol that the Pegasus BLE
  protocol extends), GPL-3.0

No binaries from either project are included in this repository or in the
built app; nothing beyond the protocol facts above was reused.

The support for a DGT3000 or DGT XL clock on a DGT e-Board (`DgtClock` in
`core`) was likewise written from protocol facts found in
[picochess](https://github.com/JohanSjoblom/picochess) (`dgt/board.py`,
`dgt/util.py`), GPL-3.0: the clock message and its command bytes, the
update modes that pass the clock's messages on, the layout of the clock's
answers, and the DGT XL's seven-segment codes. No source code was copied or
translated.

## Chessnut board integration

`chessnut-core/` and the `chessnut/` packages in `app/` and `desktop/` are
MoveAPiece's own code (GPLv3, same as the rest). The Chessnut BLE
protocol implementation (Air family: Air, Air+, Pro, Go) (`ChessnutUuids`, `ChessnutCommands`,
`ChessnutFrameParser`, `ChessnutBoardReport`, `ChessnutPieceCodes`,
`ChessnutDevice`) was written from publicly known facts about the board's
BLE interface — service/characteristic UUIDs, the enable-reports, LED, beep
and battery commands, the board-report layout and piece codes — as
circulated in community reverse-engineering notes and consistent with the
vendor's own published EasyLink SDK. **No source code from any such project
was copied or translated.** Every fact was then verified against a real
Chessnut Air with the capture tool in `tools/chessnut-sniffer/`
(`sniff.py`, a small Python script over the MIT-licensed
[bleak](https://github.com/hbldh/bleak) library — a development tool only,
not part of the build or of the shipped apps); the verified protocol is
written up in `tools/chessnut-sniffer/CHESSNUT_PROTOCOL.md`, and the unit
tests use frames recorded from the board. No vendor documentation under
NDA or confidentiality was used.
