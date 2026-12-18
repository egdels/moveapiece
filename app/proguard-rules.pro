# R8 runs as a shrinker only. Obfuscation is off on purpose: the app stores
# enum names (Settings writes Side.name()) and resolves chesslib squares via
# Square.valueOf(), both of which break once constants are renamed. Keeping
# names also leaves stack traces readable without a mapping file.
-dontobfuscate

# :core's ONNX Runtime classes (OnnxMaiaNetwork, OnnxPieceClassifier) belong to the
# desktop app; here Maia and the piece recogniser run on NCNN and ONNX Runtime
# is not in the APK.
-dontwarn ai.onnxruntime.**

# No optimization, shrinking only. When optimizing, R8 moves static code into
# its record desugaring class com.android.tools.r8.RecordTag: unboxed enum
# methods (PieceType.fromLetter), string-concat outlines and more. Play's
# automatic protection (PairIP) renames that class back to java.lang.Record,
# which ART resolves to the platform class on API 34+, so every call to a
# moved method fails there; the 1.8.0 Play build crashed in
# ChessPosition.fromFen and Move.fromUci. Optimizing saves only ~0.3 MB.
-dontoptimize
