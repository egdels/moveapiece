# Copyright (C) 2026 Christian Kierdorf
# SPDX-License-Identifier: GPL-3.0-or-later
#
# The desktop app's NCNN library: NCNN (app/src/main/cpp/ncnn, the same sources the Android app
# builds) linked statically with the JNI bridge the Android app uses too
# (app/src/main/cpp/ncnn-bridge/ncnn_jni.cpp). Driven by desktop/ncnn.gradle.
#
# Without OpenMP: Maia runs on one thread, so there is nothing for it to do, not every desktop
# compiler brings it along, and its runtime does not survive being shut down and started again
# (see NcnnNet in :app).

cmake_minimum_required(VERSION 3.22)
project(moveapiece_ncnn CXX)

set(BRIDGE_DIR "${CMAKE_CURRENT_SOURCE_DIR}/../../../../../app/src/main/cpp/ncnn-bridge")
if(NOT DEFINED NCNN_SOURCE_DIR)
    set(NCNN_SOURCE_DIR "${CMAKE_CURRENT_SOURCE_DIR}/../../../../../app/src/main/cpp/ncnn")
endif()
if(NOT DEFINED JAVA_HOME_DIR)
    message(FATAL_ERROR "JAVA_HOME_DIR is not set; build through desktop/ncnn.gradle")
endif()

set(CMAKE_CXX_STANDARD 11)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
set(CMAKE_CXX_VISIBILITY_PRESET hidden)
set(CMAKE_VISIBILITY_INLINES_HIDDEN ON)

# The same reduced NCNN as on Android (CPU only, single precision, the layers of the bundled
# networks), then the differences of a desktop build.
include("${BRIDGE_DIR}/ncnn_config.cmake")
moveapiece_ncnn_set(NCNN_OPENMP OFF)
moveapiece_ncnn_set(NCNN_SIMPLEOMP OFF)
moveapiece_ncnn_set(NCNN_THREADS ON)
moveapiece_ncnn_set(NCNN_DISABLE_RTTI ON)
moveapiece_ncnn_set(NCNN_DISABLE_EXCEPTION ON)

add_subdirectory("${NCNN_SOURCE_DIR}" ncnn EXCLUDE_FROM_ALL)

add_library(moveapiece_ncnn SHARED "${BRIDGE_DIR}/ncnn_jni.cpp")
target_include_directories(moveapiece_ncnn PRIVATE "${JAVA_HOME_DIR}/include")
if(WIN32)
    target_include_directories(moveapiece_ncnn PRIVATE "${JAVA_HOME_DIR}/include/win32")
    # No "lib" in front of the name, so that System.mapLibraryName finds it, and nothing of the
    # compiler's own runtime left to look for at load time.
    set_target_properties(moveapiece_ncnn PROPERTIES PREFIX "")
    target_link_options(moveapiece_ncnn PRIVATE -static -static-libgcc -static-libstdc++)
elseif(APPLE)
    target_include_directories(moveapiece_ncnn PRIVATE "${JAVA_HOME_DIR}/include/darwin")
    target_link_options(moveapiece_ncnn PRIVATE -Wl,-dead_strip)
else()
    target_include_directories(moveapiece_ncnn PRIVATE "${JAVA_HOME_DIR}/include/linux")
    # The C++ runtime goes into the library, so that it does not depend on the one of the system
    # it is installed on.
    target_link_options(moveapiece_ncnn PRIVATE -static-libgcc -static-libstdc++ -Wl,--gc-sections
                                                -Wl,--exclude-libs,ALL)
endif()
target_compile_options(moveapiece_ncnn PRIVATE -fno-rtti -fno-exceptions -ffunction-sections -fdata-sections)
target_link_libraries(moveapiece_ncnn PRIVATE ncnn)
