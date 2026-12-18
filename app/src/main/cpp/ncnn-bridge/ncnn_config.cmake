# Copyright (C) 2026 Christian Kierdorf
# SPDX-License-Identifier: GPL-3.0-or-later

# Build configuration of the bundled NCNN: CPU only, and only the layers the shipped models use.
# Include this file before add_subdirectory(<ncnn>).
#
# NCNN_SOURCE_DIR must point to the NCNN checkout.

function(moveapiece_ncnn_set name value)
    set(${name} ${value} CACHE BOOL "" FORCE)
endfunction()

moveapiece_ncnn_set(NCNN_SHARED_LIB OFF)
moveapiece_ncnn_set(NCNN_INSTALL_SDK OFF)
moveapiece_ncnn_set(NCNN_BUILD_TOOLS OFF)
moveapiece_ncnn_set(NCNN_BUILD_EXAMPLES OFF)
moveapiece_ncnn_set(NCNN_BUILD_BENCHMARK OFF)
moveapiece_ncnn_set(NCNN_BUILD_TESTS OFF)
moveapiece_ncnn_set(NCNN_PYTHON OFF)
moveapiece_ncnn_set(NCNN_C_API OFF)
moveapiece_ncnn_set(NCNN_VULKAN OFF)
moveapiece_ncnn_set(NCNN_BENCHMARK OFF)

# The app hands over float tensors and never asks NCNN to touch pixels.
moveapiece_ncnn_set(NCNN_PIXEL OFF)
moveapiece_ncnn_set(NCNN_PIXEL_ROTATE OFF)
moveapiece_ncnn_set(NCNN_PIXEL_AFFINE OFF)
moveapiece_ncnn_set(NCNN_PIXEL_DRAWING OFF)
moveapiece_ncnn_set(NCNN_SIMPLEOCV OFF)

# The networks compute in single precision throughout, so that the same position and the same
# photo give the same answer on every phone. The reduced-precision code paths are left out, which
# also keeps the library small. (Weights stored in half precision are still read: they are widened
# when a model is loaded.)
moveapiece_ncnn_set(NCNN_INT8 OFF)
moveapiece_ncnn_set(NCNN_BF16 OFF)
moveapiece_ncnn_set(NCNN_WEIGHT_QUANT OFF)
moveapiece_ncnn_set(NCNN_ARM82 OFF)
moveapiece_ncnn_set(NCNN_ARM82DOT OFF)
moveapiece_ncnn_set(NCNN_ARM82FP16FML OFF)
moveapiece_ncnn_set(NCNN_ARM84BF16 OFF)
moveapiece_ncnn_set(NCNN_ARM84I8MM OFF)
moveapiece_ncnn_set(NCNN_ARM86SVE OFF)
moveapiece_ncnn_set(NCNN_ARM86SVE2 OFF)
moveapiece_ncnn_set(NCNN_ARM86SVEBF16 OFF)
moveapiece_ncnn_set(NCNN_ARM86SVEI8MM OFF)
moveapiece_ncnn_set(NCNN_ARM86SVEF32MM OFF)

# x86_64 only runs on emulators: keep the common instruction sets, drop the rare and large ones.
moveapiece_ncnn_set(NCNN_AVX512 OFF)
moveapiece_ncnn_set(NCNN_AVXVNNI OFF)
moveapiece_ncnn_set(NCNN_AVXVNNIINT8 OFF)
moveapiece_ncnn_set(NCNN_AVXVNNIINT16 OFF)
moveapiece_ncnn_set(NCNN_AVXNECONVERT OFF)
moveapiece_ncnn_set(NCNN_XOP OFF)
moveapiece_ncnn_set(NCNN_FMA4 OFF)

# Layers of the shipped models (see app/src/main/assets/**/*.ncnn.param) ...
set(MOVEAPIECE_NCNN_MODEL_LAYERS
    Input BinaryOp Clip Concat Convolution ConvolutionDepthWise Crop Eltwise ExpandDims GELU Gemm
    HardSigmoid HardSwish InnerProduct LayerNorm MatMul MemoryData Permute Pooling Reduction
    Reshape RMSNorm Softmax Split)
# ... and the layers NCNN creates on its own behalf for them: borders, layout changes, fused
# activations.
set(MOVEAPIECE_NCNN_HELPER_LAYERS Padding Packing Cast Flatten ReLU)

# Every other layer NCNN knows is switched off. The list is read from NCNN itself, so a newer NCNN
# with more layers stays reduced without touching this file.
file(STRINGS "${NCNN_SOURCE_DIR}/src/CMakeLists.txt" _ncnn_layer_lines REGEX "^ncnn_add_layer\\(")
set(_kept "")
foreach(_line IN LISTS _ncnn_layer_lines)
    string(REGEX REPLACE "^ncnn_add_layer\\(([A-Za-z0-9_]+).*" "\\1" _layer "${_line}")
    string(TOLOWER "${_layer}" _lower)
    if(_layer IN_LIST MOVEAPIECE_NCNN_MODEL_LAYERS OR _layer IN_LIST MOVEAPIECE_NCNN_HELPER_LAYERS)
        moveapiece_ncnn_set(WITH_LAYER_${_lower} ON)
        list(APPEND _kept ${_layer})
    else()
        moveapiece_ncnn_set(WITH_LAYER_${_lower} OFF)
    endif()
endforeach()
foreach(_layer IN LISTS MOVEAPIECE_NCNN_MODEL_LAYERS MOVEAPIECE_NCNN_HELPER_LAYERS)
    if(NOT _layer IN_LIST _kept)
        message(FATAL_ERROR "NCNN has no layer named ${_layer}; check ncnn_config.cmake")
    endif()
endforeach()
