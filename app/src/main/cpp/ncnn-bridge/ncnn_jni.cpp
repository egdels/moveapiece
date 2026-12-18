/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

// JNI bridge between de.schliweb.moveapiece.ncnn.NcnnNet and NCNN.
//
// One native handle is one loaded network. A network is immutable after loading, so any number of
// threads may run it at the same time; each run gets its own extractor. Destroying a network while
// a run is in flight is the caller's bug, the Java side excludes it with a lock.

#include <android/asset_manager_jni.h>
#include <jni.h>

#include <string>
#include <vector>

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

void throwIllegalState(JNIEnv* env, const std::string& message) {
    jclass cls = env->FindClass("java/lang/IllegalStateException");
    if (cls) env->ThrowNew(cls, message.c_str());
}

}  // namespace

extern "C" {

JNIEXPORT jlong JNICALL Java_de_schliweb_moveapiece_ncnn_NcnnNet_nativeLoadAssets(
        JNIEnv* env, jclass, jobject assetManager, jstring paramPath, jstring binPath, jint threads) {
    AAssetManager* manager = AAssetManager_fromJava(env, assetManager);
    ScopedUtf param(env, paramPath);
    ScopedUtf bin(env, binPath);
    if (!manager || !param.chars || !bin.chars) return 0;
    ncnn::Net* net = new ncnn::Net();
    net->opt.num_threads = threads < 1 ? 1 : threads;
    net->opt.use_vulkan_compute = false;
    // Single precision from end to end. NCNN would otherwise switch to half precision on CPUs
    // that offer it, and then the same position gives other numbers on another phone.
    net->opt.use_fp16_packed = false;
    net->opt.use_fp16_storage = false;
    net->opt.use_fp16_arithmetic = false;
    net->opt.use_bf16_packed = false;
    net->opt.use_bf16_storage = false;
    net->opt.use_int8_packed = false;
    net->opt.use_int8_storage = false;
    net->opt.use_int8_arithmetic = false;
    net->opt.use_int8_inference = false;
    // Free intermediate results as soon as no later layer needs them.
    net->opt.lightmode = true;
    if (net->load_param(manager, param.chars) != 0 || net->load_model(manager, bin.chars) != 0) {
        delete net;
        return 0;
    }
    return reinterpret_cast<jlong>(net);
}

JNIEXPORT void JNICALL Java_de_schliweb_moveapiece_ncnn_NcnnNet_nativeDestroy(JNIEnv*, jclass, jlong handle) {
    delete reinterpret_cast<ncnn::Net*>(handle);
}

// Runs the network. Input i goes to the blob "in<i>"; `inputDims` holds three ints for each:
// channels, height, width, with 0 for a dimension the tensor does not have (a matrix is 0,h,w, a
// vector 0,0,w). Values come channel by channel, row by row. Returns one float[] per requested
// output, flattened the same way.
JNIEXPORT jobjectArray JNICALL Java_de_schliweb_moveapiece_ncnn_NcnnNet_nativeRun(
        JNIEnv* env, jclass, jlong handle, jobjectArray inputs, jintArray inputDims, jobjectArray outputNames) {
    ncnn::Net* net = reinterpret_cast<ncnn::Net*>(handle);
    const jsize inputCount = env->GetArrayLength(inputs);
    std::vector<jint> dims(static_cast<size_t>(inputCount) * 3);
    env->GetIntArrayRegion(inputDims, 0, inputCount * 3, dims.data());

    ncnn::Extractor extractor = net->create_extractor();
    for (jsize i = 0; i < inputCount; i++) {
        const int channels = dims[i * 3];
        const int height = dims[i * 3 + 1];
        const int width = dims[i * 3 + 2];
        jfloatArray values = static_cast<jfloatArray>(env->GetObjectArrayElement(inputs, i));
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
        env->DeleteLocalRef(values);
        const std::string name = "in" + std::to_string(i);
        if (extractor.input(name.c_str(), in) != 0) {
            throwIllegalState(env, "network has no input named " + name);
            return nullptr;
        }
    }

    const jsize outputCount = env->GetArrayLength(outputNames);
    jclass floatArrayClass = env->FindClass("[F");
    jobjectArray result = env->NewObjectArray(outputCount, floatArrayClass, nullptr);
    for (jsize i = 0; i < outputCount; i++) {
        jstring nameString = static_cast<jstring>(env->GetObjectArrayElement(outputNames, i));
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
