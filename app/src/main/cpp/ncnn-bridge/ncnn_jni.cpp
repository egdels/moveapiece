/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

// JNI bridge between de.schliweb.moveapiece.ncnn.NcnnNet and NCNN, for the Android app (which has
// that class in :app and loads models from its assets) and for the desktop app (which has a class
// of the same name in :desktop and loads models from memory; built by desktop/ncnn.gradle).
//
// One native handle is one loaded network. A network is immutable after loading; each run gets
// its own extractor. Destroying a network while a run is in flight is the caller's bug, the Java
// side excludes it.

#ifdef __ANDROID__
#include <android/asset_manager_jni.h>
#endif
#include <jni.h>

#include <cstring>
#include <string>
#include <vector>

#include "allocator.h"
#include "datareader.h"
#include "net.h"

namespace {

struct ScopedUtf {
    JNIEnv* env;
    jstring string;
    const char* chars;
    ScopedUtf(JNIEnv* e, jstring s) : env(e), string(s), chars(s ? e->GetStringUTFChars(s, nullptr) : nullptr) {}
    ~ScopedUtf() {
        if (chars) env->ReleaseStringUTFChars(string, chars);
    }
};

// A network and, where it was loaded from memory, the weights it points into.
struct Loaded {
    ncnn::Net net;
    void* weights = nullptr;
    ~Loaded() {
        net.clear();
        if (weights) ncnn::fastFree(weights);
    }
};

void configure(ncnn::Net& net, int threads) {
    net.opt.num_threads = threads < 1 ? 1 : threads;
    net.opt.use_vulkan_compute = false;
    // Single precision from end to end. NCNN would otherwise switch to half precision on CPUs
    // that offer it, and then the same position gives other numbers on another device.
    net.opt.use_fp16_packed = false;
    net.opt.use_fp16_storage = false;
    net.opt.use_fp16_arithmetic = false;
    net.opt.use_bf16_packed = false;
    net.opt.use_bf16_storage = false;
    net.opt.use_int8_packed = false;
    net.opt.use_int8_storage = false;
    net.opt.use_int8_arithmetic = false;
    net.opt.use_int8_inference = false;
    // Free intermediate results as soon as no later layer needs them.
    net.opt.lightmode = true;
}

void throwIllegalState(JNIEnv* env, const std::string& message) {
    jclass cls = env->FindClass("java/lang/IllegalStateException");
    if (cls) env->ThrowNew(cls, message.c_str());
}

}  // namespace

extern "C" {

#ifdef __ANDROID__

JNIEXPORT jlong JNICALL Java_de_schliweb_moveapiece_ncnn_NcnnNet_nativeLoadAssets(
        JNIEnv* env, jclass, jobject assetManager, jstring paramPath, jstring binPath, jint threads) {
    AAssetManager* manager = AAssetManager_fromJava(env, assetManager);
    ScopedUtf param(env, paramPath);
    ScopedUtf bin(env, binPath);
    if (!manager || !param.chars || !bin.chars) return 0;
    Loaded* loaded = new Loaded();
    configure(loaded->net, threads);
    if (loaded->net.load_param(manager, param.chars) != 0 || loaded->net.load_model(manager, bin.chars) != 0) {
        delete loaded;
        return 0;
    }
    return reinterpret_cast<jlong>(loaded);
}

#else

// Loads a network from the contents of its two files. The weights are copied once, into memory
// the network then points into for as long as it lives.
JNIEXPORT jlong JNICALL Java_de_schliweb_moveapiece_ncnn_NcnnNet_nativeLoadMemory(
        JNIEnv* env, jclass, jbyteArray param, jbyteArray bin, jint threads) {
    if (!param || !bin) return 0;
    const jsize paramSize = env->GetArrayLength(param);
    const jsize binSize = env->GetArrayLength(bin);
    std::string text(static_cast<size_t>(paramSize), '\0');
    env->GetByteArrayRegion(param, 0, paramSize, reinterpret_cast<jbyte*>(&text[0]));

    Loaded* loaded = new Loaded();
    configure(loaded->net, threads);
    loaded->weights = ncnn::fastMalloc(static_cast<size_t>(binSize));
    if (!loaded->weights) {
        delete loaded;
        return 0;
    }
    env->GetByteArrayRegion(bin, 0, binSize, static_cast<jbyte*>(loaded->weights));
    const unsigned char* start = static_cast<const unsigned char*>(loaded->weights);
    const unsigned char* at = start;
    // Bounded: weights shorter than the description asks for end the loading, they are not read
    // past their end.
    ncnn::DataReaderFromMemory reader(at, static_cast<size_t>(binSize));
    // A model whose layers do not use up the weights exactly is not the one the description is for.
    if (loaded->net.load_param_mem(text.c_str()) != 0 || loaded->net.load_model(reader) != 0 ||
        at - start != binSize) {
        delete loaded;
        return 0;
    }
    return reinterpret_cast<jlong>(loaded);
}

#endif

JNIEXPORT void JNICALL Java_de_schliweb_moveapiece_ncnn_NcnnNet_nativeDestroy(JNIEnv*, jclass, jlong handle) {
    delete reinterpret_cast<Loaded*>(handle);
}

// Runs the network. Input i goes to the blob "in<i>"; `inputDims` holds three ints for each:
// channels, height, width, with 0 for a dimension the tensor does not have (a matrix is 0,h,w, a
// vector 0,0,w). Values come channel by channel, row by row. Returns one float[] per requested
// output, flattened the same way.
JNIEXPORT jobjectArray JNICALL Java_de_schliweb_moveapiece_ncnn_NcnnNet_nativeRun(
        JNIEnv* env, jclass, jlong handle, jobjectArray inputs, jintArray inputDims, jobjectArray outputNames) {
    if (handle == 0 || !inputs || !inputDims || !outputNames) {
        throwIllegalState(env, "no network or nothing to run it on");
        return nullptr;
    }
    ncnn::Net* net = &reinterpret_cast<Loaded*>(handle)->net;
    const jsize inputCount = env->GetArrayLength(inputs);
    if (env->GetArrayLength(inputDims) < inputCount * 3) {
        throwIllegalState(env, "three dimensions are needed for each network input");
        return nullptr;
    }
    std::vector<jint> dims(static_cast<size_t>(inputCount) * 3);
    env->GetIntArrayRegion(inputDims, 0, inputCount * 3, dims.data());

    ncnn::Extractor extractor = net->create_extractor();
    for (jsize i = 0; i < inputCount; i++) {
        const int channels = dims[i * 3];
        const int height = dims[i * 3 + 1];
        const int width = dims[i * 3 + 2];
        jfloatArray values = static_cast<jfloatArray>(env->GetObjectArrayElement(inputs, i));
        if (!values) {
            throwIllegalState(env, "a network input is missing");
            return nullptr;
        }
        ncnn::Mat in;
        if (channels > 0) {
            in.create(width, height, channels);
        } else if (height > 0) {
            in.create(width, height);
        } else {
            in.create(width);
        }
        if (in.empty()) {
            throwIllegalState(env, "out of memory for the network input");
            return nullptr;
        }
        if (channels > 0) {
            // Channels are padded to a multiple of the alignment: copy them one by one.
            const jsize plane = static_cast<jsize>(height) * width;
            for (int c = 0; c < channels; c++) {
                env->GetFloatArrayRegion(values, c * plane, plane, in.channel(c));
            }
        } else {
            const jsize count = height > 0 ? static_cast<jsize>(height) * width : width;
            env->GetFloatArrayRegion(values, 0, count, static_cast<float*>(in));
        }
        if (env->ExceptionCheck()) {
            return nullptr;  // fewer values than the dimensions ask for
        }
        env->DeleteLocalRef(values);
        const std::string name = "in" + std::to_string(i);
        if (extractor.input(name.c_str(), in) != 0) {
            throwIllegalState(env, "network has no input named " + name);
            return nullptr;
        }
    }

    const jsize outputCount = env->GetArrayLength(outputNames);
    jclass floatArrayClass = env->FindClass("[F");
    if (!floatArrayClass) return nullptr;  // an error is pending
    jobjectArray result = env->NewObjectArray(outputCount, floatArrayClass, nullptr);
    if (!result) return nullptr;  // OutOfMemoryError is pending
    for (jsize i = 0; i < outputCount; i++) {
        jstring nameString = static_cast<jstring>(env->GetObjectArrayElement(outputNames, i));
        if (!nameString) {
            throwIllegalState(env, "a network output has no name");
            return nullptr;
        }
        ncnn::Mat out;
        {
            ScopedUtf name(env, nameString);
            if (extractor.extract(name.chars, out) != 0 || out.empty()) {
                throwIllegalState(env, std::string("network produced no output named ") + name.chars);
                return nullptr;
            }
        }
        env->DeleteLocalRef(nameString);

        jfloatArray values;
        if (out.dims >= 3) {
            const jsize plane = static_cast<jsize>(out.h) * out.d * out.w;
            values = env->NewFloatArray(out.c * plane);
            if (!values) return nullptr;  // OutOfMemoryError is pending
            for (int c = 0; c < out.c; c++) {
                env->SetFloatArrayRegion(values, c * plane, plane, out.channel(c));
            }
        } else {
            const jsize count = out.dims == 2 ? static_cast<jsize>(out.h) * out.w : out.w;
            values = env->NewFloatArray(count);
            if (!values) return nullptr;  // OutOfMemoryError is pending
            env->SetFloatArrayRegion(values, 0, count, static_cast<const float*>(out));
        }
        env->SetObjectArrayElement(result, i, values);
        env->DeleteLocalRef(values);
    }
    return result;
}

}  // extern "C"
