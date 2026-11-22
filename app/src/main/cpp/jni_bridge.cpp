#include "libretro_host.h"

#include <android/native_window_jni.h>
#include <jni.h>
#include <string>
#include <vector>

namespace {

std::string jstringToStd(JNIEnv *env, jstring s) {
    if (!s) return {};
    const char *chars = env->GetStringUTFChars(s, nullptr);
    if (!chars) return {};
    std::string res(chars);
    env->ReleaseStringUTFChars(s, chars);
    return res;
}

} // namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeLoadCore(
    JNIEnv *env, jobject, jstring soPath, jstring systemDir, jstring saveDir) {
    std::string err;
    JavaVM *javaVm = nullptr;
    env->GetJavaVM(&javaVm);
    bool ok = LibretroHost::instance().loadCore(
        jstringToStd(env, soPath),
        jstringToStd(env, systemDir),
        jstringToStd(env, saveDir),
        javaVm,
        err
    );
    return env->NewStringUTF(ok ? "" : err.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeLoadGame(
    JNIEnv *env, jobject, jstring romPath, jstring systemDir, jstring saveDir) {
    std::string err;
    bool ok = LibretroHost::instance().loadGame(
        jstringToStd(env, romPath),
        jstringToStd(env, systemDir),
        jstringToStd(env, saveDir),
        err
    );
    return env->NewStringUTF(ok ? "" : err.c_str());
}

JNIEXPORT void JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeUnload(JNIEnv *, jobject) {
    LibretroHost::instance().unload();
}

JNIEXPORT void JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeSetSurface(
    JNIEnv *env, jobject, jobject surface) {
    if (!surface) {
        LibretroHost::instance().clearSurface();
        return;
    }
    ANativeWindow *win = ANativeWindow_fromSurface(env, surface);
    LibretroHost::instance().setSurface(win);
    if (win) {
        ANativeWindow_release(win);
    }
}

JNIEXPORT void JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeClearSurface(JNIEnv *, jobject) {
    LibretroHost::instance().clearSurface();
}

JNIEXPORT void JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeSetVideoFilter(
    JNIEnv *, jobject, jint filterMode) {
    LibretroHost::instance().setVideoFilter(filterMode);
}

JNIEXPORT void JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeSetAspectMode(
    JNIEnv *, jobject, jint aspectMode) {
    LibretroHost::instance().setAspectMode(aspectMode);
}

JNIEXPORT void JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeSetInput(
    JNIEnv *, jobject, jint port, jint buttonMask, jint lx, jint ly, jint rx, jint ry) {
    LibretroHost::instance().setInput(
        port,
        static_cast<uint32_t>(buttonMask),
        static_cast<int16_t>(lx),
        static_cast<int16_t>(ly),
        static_cast<int16_t>(rx),
        static_cast<int16_t>(ry)
    );
}

JNIEXPORT void JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeSetPointer(
    JNIEnv *, jobject, jboolean pressed, jfloat normX, jfloat normY) {
    LibretroHost::instance().setPointer(pressed == JNI_TRUE, normX, normY);
}

JNIEXPORT jboolean JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeStepFrame(JNIEnv *, jobject) {
    return LibretroHost::instance().stepFrame() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeDrainAudio(
    JNIEnv *env, jobject, jshortArray outPcm, jint maxSamples) {
    if (!outPcm || maxSamples <= 0) return 0;
    std::vector<int16_t> temp(static_cast<size_t>(maxSamples));
    size_t readCount = LibretroHost::instance().drainAudio(temp.data(), temp.size());
    if (readCount > 0) {
        env->SetShortArrayRegion(outPcm, 0, static_cast<jsize>(readCount), temp.data());
    }
    return static_cast<jint>(readCount);
}

JNIEXPORT jbyteArray JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeSerializeState(JNIEnv *env, jobject) {
    std::vector<uint8_t> data = LibretroHost::instance().serializeState();
    if (data.empty()) return nullptr;
    jbyteArray arr = env->NewByteArray(static_cast<jsize>(data.size()));
    env->SetByteArrayRegion(arr, 0, static_cast<jsize>(data.size()),
                            reinterpret_cast<const jbyte *>(data.data()));
    return arr;
}

JNIEXPORT jboolean JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeUnserializeState(
    JNIEnv *env, jobject, jbyteArray stateBytes) {
    if (!stateBytes) return JNI_FALSE;
    jsize len = env->GetArrayLength(stateBytes);
    if (len <= 0) return JNI_FALSE;
    std::vector<uint8_t> buf(static_cast<size_t>(len));
    env->GetByteArrayRegion(stateBytes, 0, len, reinterpret_cast<jbyte *>(buf.data()));
    return LibretroHost::instance().unserializeState(buf.data(), buf.size()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeApplyCheats(
    JNIEnv *env, jobject, jobjectArray cheatCodes) {
    LibretroHost::instance().resetCheats();
    if (!cheatCodes) return;
    jsize count = env->GetArrayLength(cheatCodes);
    for (jsize i = 0; i < count; ++i) {
        auto jStr = reinterpret_cast<jstring>(env->GetObjectArrayElement(cheatCodes, i));
        std::string code = jstringToStd(env, jStr);
        if (jStr) env->DeleteLocalRef(jStr);
        if (!code.empty()) {
            LibretroHost::instance().setCheat(static_cast<unsigned>(i), true, code);
        }
    }
}

JNIEXPORT void JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeResetCore(JNIEnv *, jobject) {
    LibretroHost::instance().resetCore();
}

JNIEXPORT jstring JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeGetCoreMeta(JNIEnv *env, jobject) {
    CoreMetaInfo meta = LibretroHost::instance().getMeta();
    std::string summary = meta.coreName + "|" + meta.coreVersion + "|" +
        std::to_string(meta.baseWidth) + "x" + std::to_string(meta.baseHeight) + "|" +
        std::to_string(static_cast<int>(meta.fps)) + "|" +
        std::to_string(static_cast<int>(meta.sampleRate)) + "|" +
        std::to_string(meta.serializeSize);
    return env->NewStringUTF(summary.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_superretro_ultra_engine_LibretroNativeBridge_nativeGetLastCoreMessage(JNIEnv *env, jobject) {
    std::string msg = LibretroHost::instance().getLastCoreMessage();
    return env->NewStringUTF(msg.c_str());
}

} // extern "C"
