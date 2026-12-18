# Copyright (C) 2026 Christian Kierdorf
# SPDX-License-Identifier: GPL-3.0-or-later

# libmoveapiece_ncnn.so: the reduced NCNN (statically linked) plus the JNI bridge the app talks to.
# Built by app/ncnn.gradle, one library per ABI.

cmake_minimum_required(VERSION 3.22)
project(moveapiece_ncnn CXX)

if(NOT DEFINED NCNN_SOURCE_DIR)
    set(NCNN_SOURCE_DIR "${CMAKE_CURRENT_SOURCE_DIR}/../ncnn")
endif()
include("${CMAKE_CURRENT_SOURCE_DIR}/ncnn_config.cmake")
add_subdirectory("${NCNN_SOURCE_DIR}" ncnn EXCLUDE_FROM_ALL)

add_library(moveapiece_ncnn SHARED ncnn_jni.cpp)
target_compile_options(moveapiece_ncnn PRIVATE -fno-rtti -fno-exceptions -fvisibility=hidden
                                               -ffunction-sections -fdata-sections)
target_link_libraries(moveapiece_ncnn PRIVATE ncnn android log)
target_link_options(moveapiece_ncnn PRIVATE -Wl,--gc-sections -Wl,--exclude-libs,ALL
                                            -Wl,--build-id=none -Wl,-z,max-page-size=16384)
