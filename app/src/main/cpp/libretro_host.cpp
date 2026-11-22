#include "libretro_host.h"

#include <android/log.h>
#include <algorithm>
#include <cmath>
#include <cstdarg>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <ctime>
#include <dlfcn.h>
#include <fstream>

#define LOG_TAG "SuperRetroHost"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

inline uint32_t packRgba(uint8_t r, uint8_t g, uint8_t b, uint8_t a = 0xFF) {
    return static_cast<uint32_t>(r) |
           (static_cast<uint32_t>(g) << 8) |
           (static_cast<uint32_t>(b) << 16) |
           (static_cast<uint32_t>(a) << 24);
}

inline uint32_t scalePixel(uint32_t rgba, float factor) {
    uint32_t r = static_cast<uint32_t>((rgba & 0xFFu) * factor);
    uint32_t g = static_cast<uint32_t>(((rgba >> 8) & 0xFFu) * factor);
    uint32_t b = static_cast<uint32_t>(((rgba >> 16) & 0xFFu) * factor);
    return (0xFFu << 24) | (b << 16) | (g << 8) | r;
}

inline uint32_t lerpRgba(uint32_t c00, uint32_t c10, uint32_t c01, uint32_t c11, float fx, float fy) {
    auto ch = [&](int shift) -> uint32_t {
        float v00 = static_cast<float>((c00 >> shift) & 0xFFu);
        float v10 = static_cast<float>((c10 >> shift) & 0xFFu);
        float v01 = static_cast<float>((c01 >> shift) & 0xFFu);
        float v11 = static_cast<float>((c11 >> shift) & 0xFFu);
        float top = v00 + (v10 - v00) * fx;
        float bot = v01 + (v11 - v01) * fx;
        int val = static_cast<int>(top + (bot - top) * fy + 0.5f);
        if (val < 0) val = 0;
        if (val > 255) val = 255;
        return static_cast<uint32_t>(val);
    };
    return ch(0) | (ch(8) << 8) | (ch(16) << 16) | (0xFFu << 24);
}

GLuint compileGlShader(GLenum type, const char *src) {
    GLuint shader = glCreateShader(type);
    if (!shader) return 0;
    glShaderSource(shader, 1, &src, nullptr);
    glCompileShader(shader);
    GLint ok = 0;
    glGetShaderiv(shader, GL_COMPILE_STATUS, &ok);
    if (!ok) {
        char logBuf[512];
        glGetShaderInfoLog(shader, sizeof(logBuf), nullptr, logBuf);
        LOGE("GLES shader error: %s", logBuf);
        glDeleteShader(shader);
        return 0;
    }
    return shader;
}

GLuint createBlitProgram() {
    static const char *kVertSrc = R"(#version 300 es
layout(location = 0) in vec2 aPos;
layout(location = 1) in vec2 aUv;
out vec2 vUv;
void main() {
    gl_Position = vec4(aPos, 0.0, 1.0);
    vUv = aUv;
}
)";
    static const char *kFragSrc = R"(#version 300 es
precision mediump float;
in vec2 vUv;
uniform sampler2D uTex;
uniform int uFilterMode;
uniform float uOutHeight;
out vec4 fragColor;
void main() {
    vec4 c = texture(uTex, vUv);
    if (uFilterMode == 2) {
        float row = floor(vUv.y * uOutHeight);
        if (mod(row, 2.0) >= 1.0) {
            c.rgb *= 0.72;
        }
    }
    fragColor = vec4(c.rgb, 1.0);
}
)";
    GLuint vs = compileGlShader(GL_VERTEX_SHADER, kVertSrc);
    GLuint fs = compileGlShader(GL_FRAGMENT_SHADER, kFragSrc);
    if (!vs || !fs) {
        if (vs) glDeleteShader(vs);
        if (fs) glDeleteShader(fs);
        return 0;
    }
    GLuint prog = glCreateProgram();
    glAttachShader(prog, vs);
    glAttachShader(prog, fs);
    glLinkProgram(prog);
    glDeleteShader(vs);
    glDeleteShader(fs);
    GLint linked = 0;
    glGetProgramiv(prog, GL_LINK_STATUS, &linked);
    if (!linked) {
        glDeleteProgram(prog);
        return 0;
    }
    return prog;
}

template <typename T>
bool resolveSym(void *handle, const char *name, T &outFn, std::string &err) {
    dlerror();
    void *sym = dlsym(handle, name);
    const char *dlErr = dlerror();
    if (!sym || dlErr != nullptr) {
        err = std::string("Símbolo faltante en core: ") + name + (dlErr ? std::string(" (") + dlErr + ")" : "");
        return false;
    }
    outFn = reinterpret_cast<T>(sym);
    return true;
}

bool rumbleSetState(unsigned, enum retro_rumble_effect, uint16_t) {
    return true;
}

retro_time_t perfGetTimeUsec() {
    struct timespec tv{};
    clock_gettime(CLOCK_MONOTONIC, &tv);
    return static_cast<retro_time_t>(tv.tv_sec) * 1000000LL +
           static_cast<retro_time_t>(tv.tv_nsec / 1000LL);
}

uint64_t perfGetCpuFeatures() {
    return 0;
}

retro_perf_tick_t perfGetCounter() {
    return static_cast<retro_perf_tick_t>(perfGetTimeUsec());
}

void perfRegister(struct retro_perf_counter *counter) {
    if (counter) counter->registered = true;
}

void perfStart(struct retro_perf_counter *) {}
void perfStop(struct retro_perf_counter *) {}
void perfLog() {}

std::string parseLegacyVarDefault(const char *raw) {
    if (!raw) return {};
    const char *semi = std::strchr(raw, ';');
    if (!semi) return {};
    const char *p = semi + 1;
    while (*p == ' ' || *p == '\t') ++p;
    const char *pipe = std::strchr(p, '|');
    return pipe ? std::string(p, pipe - p) : std::string(p);
}

void storeCoreOptionDefault(std::unordered_map<std::string, std::string> &vars,
                            const char *key,
                            const char *defaultVal,
                            const struct retro_core_option_value *values) {
    if (!key || !*key) return;
    const char *chosen = (defaultVal && *defaultVal) ? defaultVal
                         : (values && values[0].value && *values[0].value) ? values[0].value
                         : nullptr;
    if (chosen) {
        vars.emplace(key, chosen);
    }
}

const char *resolveMobileCoreOverride(const char *key) {
    if (!key) return nullptr;
    if (std::strcmp(key, "beetle_psx_hw_renderer") == 0) return "software";
    if (std::strcmp(key, "dolphin_renderer") == 0) return "Hardware";
    if (std::strcmp(key, "dolphin_dsp_hle") == 0) return "enabled";
    if (std::strcmp(key, "citra_graphics_api") == 0) return "OpenGL";
    if (std::strcmp(key, "mupen64plus-cpucore") == 0) return "dynamic_recompiler";
    if (std::strcmp(key, "mupen64plus-rdp-plugin") == 0) return "gliden64";
    if (std::strcmp(key, "pcsx_rearmed_drc") == 0) return "enabled";
    return nullptr;
}

#ifndef EGL_CONTEXT_MAJOR_VERSION_KHR
#define EGL_CONTEXT_MAJOR_VERSION_KHR 0x3098
#endif
#ifndef EGL_CONTEXT_MINOR_VERSION_KHR
#define EGL_CONTEXT_MINOR_VERSION_KHR 0x30FB
#endif

} // namespace

LibretroHost &LibretroHost::instance() {
    static LibretroHost sInstance;
    return sInstance;
}

LibretroHost::~LibretroHost() {
    unload();
    clearSurface();
}

void LibretroHost::unload() {
    std::lock_guard<std::mutex> lock(hostMutex_);
    unloadLocked();
}

void LibretroHost::unloadLocked() {
    destroyHwContextLocked();

    if (gameLoaded_ && fnUnloadGame_) {
        persistSaveRamLocked(true);
        fnUnloadGame_();
    }
    gameLoaded_ = false;
    if (coreInitialized_ && fnDeinit_) {
        fnDeinit_();
    }
    coreInitialized_ = false;

    if (dlHandle_) {
        // The Android Cemu libretro core currently aborts from one of its static
        // destructors during dlclose (destroyed pthread mutex). Retaining the
        // mapping until process exit is safe and mirrors frontends that keep
        // heavy cores resident. The OS releases it when the app process ends.
        const bool keepResident = currentCorePath_.find("cemu") != std::string::npos;
        if (!keepResident) {
            dlclose(dlHandle_);
        } else {
            LOGI("Core Cemu retenido en memoria para evitar fallo de dlclose");
        }
        dlHandle_ = nullptr;
    }

    fnSetEnv_ = nullptr;
    fnSetVideo_ = nullptr;
    fnSetAudio_ = nullptr;
    fnSetAudioBatch_ = nullptr;
    fnSetInputPoll_ = nullptr;
    fnSetInputState_ = nullptr;
    fnInit_ = nullptr;
    fnDeinit_ = nullptr;
    fnApiVersion_ = nullptr;
    fnGetSysInfo_ = nullptr;
    fnGetAvInfo_ = nullptr;
    fnSetControllerPort_ = nullptr;
    fnReset_ = nullptr;
    fnRun_ = nullptr;
    fnSerializeSize_ = nullptr;
    fnSerialize_ = nullptr;
    fnUnserialize_ = nullptr;
    fnCheatReset_ = nullptr;
    fnCheatSet_ = nullptr;
    fnLoadGame_ = nullptr;
    fnUnloadGame_ = nullptr;
    fnGetMemoryData_ = nullptr;
    fnGetMemorySize_ = nullptr;

    romData_.clear();
    rgbaFrame_.clear();
    frameWidth_ = 0;
    frameHeight_ = 0;
    supportNoGame_ = false;
    needFullpath_ = false;
    hwRenderEnabled_ = false;
    hwSharedContext_ = false;
    std::memset(&hwCallback_, 0, sizeof(hwCallback_));
    pixelFormat_ = RETRO_PIXEL_FORMAT_0RGB1555;
    coreName_.clear();
    coreVersion_.clear();
    validExtensions_.clear();
    currentCorePath_.clear();
    saveRamPath_.clear();
    saveRamHash_ = 0;
    saveRamFrameCounter_ = 0;

    {
        std::lock_guard<std::mutex> elock(envMutex_);
        coreVars_.clear();
        loggedUnhandledCmds_.clear();
    }
    {
        std::lock_guard<std::mutex> ilock(inputMutex_);
        pointerPressed_ = false;
        pointerX_ = 0;
        pointerY_ = 0;
        lastWinW_ = lastWinH_ = 0;
        lastDstX_ = lastDstY_ = lastDstW_ = lastDstH_ = 0;
    }

    {
        std::lock_guard<std::mutex> alock(audioMutex_);
        audioRing_.clear();
    }
}

bool LibretroHost::loadCore(const std::string &soPath,
                            const std::string &systemDir,
                            const std::string &saveDir,
                            void *javaVm,
                            std::string &outError) {
    std::lock_guard<std::mutex> lock(hostMutex_);
    unloadLocked();
    {
        std::lock_guard<std::mutex> elock(envMutex_);
        lastCoreMessage_.clear();
    }

    systemDir_ = systemDir;
    saveDir_ = saveDir;

    // Keep fallback configuration and memory-card data in the app sandbox.
    setenv("HOME", saveDir_.c_str(), 1);
    setenv("XDG_DATA_HOME", saveDir_.c_str(), 1);
    setenv("XDG_CONFIG_HOME", saveDir_.c_str(), 1);
    if (soPath.find("play_libretro") != std::string::npos) {
        // Play!'s Android retro_init unconditionally feeds this variable back
        // into Framework::PathUtils::SetFilesDirPath.
        const int envResult = setenv("EXTERNAL_STORAGE", saveDir_.c_str(), 1);
        LOGI("Play! EXTERNAL_STORAGE=%s (setenv=%d)",
             getenv("EXTERNAL_STORAGE"), envResult);
    }

    dlerror();
    dlHandle_ = dlopen(soPath.c_str(), RTLD_NOW);
    if (!dlHandle_) {
        const char *err = dlerror();
        lastError_ = std::string("No se pudo abrir core (") + soPath + "): " + (err ? err : "dlopen error");
        if (lastError_.find("Permission denied") != std::string::npos ||
            lastError_.find("not accessible") != std::string::npos) {
            lastError_ += " [Android 10+ W^X requiere core en nativeLibraryDir o Core-Pack APK]";
        }
        outError = lastError_;
        LOGE("%s", lastError_.c_str());
        return false;
    }
    currentCorePath_ = soPath;

    // Play!'s Android Framework keeps its files/cache directories in native
    // statics. In the standalone app JNI initializes these values, but a
    // generic Libretro frontend must do it explicitly before retro_init.
    // The setters are optional so this remains harmless for every other core.
    using PathSetter = void (*)(const char *);
    auto setFilesDir = reinterpret_cast<PathSetter>(
        dlsym(dlHandle_, "_ZN9Framework9PathUtils15SetFilesDirPathEPKc"));
    auto setCacheDir = reinterpret_cast<PathSetter>(
        dlsym(dlHandle_, "_ZN9Framework9PathUtils15SetCacheDirPathEPKc"));
    if (setFilesDir) setFilesDir(saveDir_.c_str());
    if (setCacheDir) setCacheDir(saveDir_.c_str());

    // Play! also starts a native PS2VM thread which attaches to the process
    // Java VM. Its standalone JNI_OnLoad normally supplies this pointer; a
    // Libretro frontend has to initialize the optional Framework hook.
    using JavaVmSetter = void (*)(void *);
    auto setJavaVm = reinterpret_cast<JavaVmSetter>(
        dlsym(dlHandle_, "_ZN9Framework7CJavaVM9SetJavaVMEP7_JavaVM"));
    if (setJavaVm && javaVm) setJavaVm(javaVm);

    std::string symErr;
    bool ok =
        resolveSym(dlHandle_, "retro_set_environment", fnSetEnv_, symErr) &&
        resolveSym(dlHandle_, "retro_set_video_refresh", fnSetVideo_, symErr) &&
        resolveSym(dlHandle_, "retro_set_audio_sample", fnSetAudio_, symErr) &&
        resolveSym(dlHandle_, "retro_set_audio_sample_batch", fnSetAudioBatch_, symErr) &&
        resolveSym(dlHandle_, "retro_set_input_poll", fnSetInputPoll_, symErr) &&
        resolveSym(dlHandle_, "retro_set_input_state", fnSetInputState_, symErr) &&
        resolveSym(dlHandle_, "retro_init", fnInit_, symErr) &&
        resolveSym(dlHandle_, "retro_deinit", fnDeinit_, symErr) &&
        resolveSym(dlHandle_, "retro_api_version", fnApiVersion_, symErr) &&
        resolveSym(dlHandle_, "retro_get_system_info", fnGetSysInfo_, symErr) &&
        resolveSym(dlHandle_, "retro_get_system_av_info", fnGetAvInfo_, symErr) &&
        resolveSym(dlHandle_, "retro_reset", fnReset_, symErr) &&
        resolveSym(dlHandle_, "retro_run", fnRun_, symErr) &&
        resolveSym(dlHandle_, "retro_load_game", fnLoadGame_, symErr) &&
        resolveSym(dlHandle_, "retro_unload_game", fnUnloadGame_, symErr);

    // Optional / expected symbols
    fnSetControllerPort_ = reinterpret_cast<PFN_retro_set_controller_port_device>(
        dlsym(dlHandle_, "retro_set_controller_port_device"));
    fnSerializeSize_ = reinterpret_cast<PFN_retro_serialize_size>(dlsym(dlHandle_, "retro_serialize_size"));
    fnSerialize_ = reinterpret_cast<PFN_retro_serialize>(dlsym(dlHandle_, "retro_serialize"));
    fnUnserialize_ = reinterpret_cast<PFN_retro_unserialize>(dlsym(dlHandle_, "retro_unserialize"));
    fnCheatReset_ = reinterpret_cast<PFN_retro_cheat_reset>(dlsym(dlHandle_, "retro_cheat_reset"));
    fnCheatSet_ = reinterpret_cast<PFN_retro_cheat_set>(dlsym(dlHandle_, "retro_cheat_set"));
    fnGetMemoryData_ = reinterpret_cast<PFN_retro_get_memory_data>(
        dlsym(dlHandle_, "retro_get_memory_data"));
    fnGetMemorySize_ = reinterpret_cast<PFN_retro_get_memory_size>(
        dlsym(dlHandle_, "retro_get_memory_size"));

    if (!ok) {
        lastError_ = symErr;
        outError = symErr;
        unloadLocked();
        return false;
    }

    struct retro_system_info sysInfo{};
    fnGetSysInfo_(&sysInfo);
    coreName_ = sysInfo.library_name ? sysInfo.library_name : "Unknown Core";
    coreVersion_ = sysInfo.library_version ? sysInfo.library_version : "1.0";
    validExtensions_ = sysInfo.valid_extensions ? sysInfo.valid_extensions : "";
    needFullpath_ = sysInfo.need_fullpath;

    fnSetEnv_(&LibretroHost::cbEnvironment);
    fnSetVideo_(&LibretroHost::cbVideoRefresh);
    fnSetAudio_(&LibretroHost::cbAudioSample);
    fnSetAudioBatch_(&LibretroHost::cbAudioSampleBatch);
    fnSetInputPoll_(&LibretroHost::cbInputPoll);
    fnSetInputState_(&LibretroHost::cbInputState);

    fnInit_();
    coreInitialized_ = true;
    lastError_.clear();
    LOGI("Core cargado: %s v%s", coreName_.c_str(), coreVersion_.c_str());
    return true;
}

bool LibretroHost::loadGame(const std::string &romPath,
                            const std::string &systemDir,
                            const std::string &saveDir,
                            std::string &outError) {
    std::lock_guard<std::mutex> lock(hostMutex_);
    if (!coreInitialized_ || !fnLoadGame_) {
        outError = "Ningún core inicializado";
        lastError_ = outError;
        return false;
    }

    if (gameLoaded_ && fnUnloadGame_) {
        persistSaveRamLocked(true);
        fnUnloadGame_();
        gameLoaded_ = false;
    }

    systemDir_ = systemDir;
    saveDir_ = saveDir;
    saveRamPath_ = saveDir_.empty() ? std::string() : saveDir_ + "/save.srm";
    saveRamHash_ = 0;
    saveRamFrameCounter_ = 0;
    romData_.clear();

    bool isBuiltin = romPath.empty() || romPath.rfind("builtin://", 0) == 0;
    struct retro_game_info gameInfo{};

    if (isBuiltin && supportNoGame_) {
        gameInfo.path = romPath.empty() ? nullptr : romPath.c_str();
        gameInfo.data = nullptr;
        gameInfo.size = 0;
        gameLoaded_ = fnLoadGame_(romPath.empty() ? nullptr : &gameInfo);
    } else {
        if (!needFullpath_ && !isBuiltin) {
            std::ifstream file(romPath, std::ios::binary | std::ios::ate);
            if (!file.is_open()) {
                outError = "No se pudo abrir la ROM: " + romPath;
                lastError_ = outError;
                return false;
            }
            auto fileSize = file.tellg();
            if (fileSize <= 0) {
                outError = "Archivo ROM vacío: " + romPath;
                lastError_ = outError;
                return false;
            }
            romData_.resize(static_cast<size_t>(fileSize));
            file.seekg(0, std::ios::beg);
            file.read(reinterpret_cast<char *>(romData_.data()), fileSize);
            gameInfo.data = romData_.data();
            gameInfo.size = romData_.size();
        }
        gameInfo.path = romPath.c_str();
        gameLoaded_ = fnLoadGame_(&gameInfo);
    }

    if (!gameLoaded_) {
        outError = "El core rechazó cargar el contenido: " + romPath;
        lastError_ = outError;
        return false;
    }

    loadSaveRamLocked();

    struct retro_system_av_info avInfo{};
    fnGetAvInfo_(&avInfo);
    if (avInfo.timing.fps > 1.0) fps_ = avInfo.timing.fps;
    if (avInfo.timing.sample_rate > 1000.0) sampleRate_ = avInfo.timing.sample_rate;
    if (avInfo.geometry.base_width > 0) baseWidth_ = avInfo.geometry.base_width;
    if (avInfo.geometry.base_height > 0) baseHeight_ = avInfo.geometry.base_height;
    maxWidth_ = avInfo.geometry.max_width > 0 ? avInfo.geometry.max_width : std::max(baseWidth_, 640u);
    maxHeight_ = avInfo.geometry.max_height > 0 ? avInfo.geometry.max_height : std::max(baseHeight_, 480u);
    if (avInfo.geometry.aspect_ratio > 0.1f) {
        aspectRatio_ = avInfo.geometry.aspect_ratio;
    } else if (baseHeight_ > 0) {
        aspectRatio_ = static_cast<float>(baseWidth_) / static_cast<float>(baseHeight_);
    }

    if (fnSetControllerPort_) {
        fnSetControllerPort_(0, RETRO_DEVICE_JOYPAD);
        fnSetControllerPort_(1, RETRO_DEVICE_JOYPAD);
    }

    lastError_.clear();
    LOGI("Juego cargado (%ux%u @ %.2f Hz, audio %.0f Hz)", baseWidth_, baseHeight_, fps_, sampleRate_);
    return true;
}

void LibretroHost::setSurface(ANativeWindow *window) {
    std::lock_guard<std::mutex> lock(surfaceMutex_);
    if (window_ == window) return;
    if (window_) {
        ANativeWindow_release(window_);
        window_ = nullptr;
    }
    if (window) {
        ANativeWindow_acquire(window);
        ANativeWindow_setBuffersGeometry(window, 0, 0, WINDOW_FORMAT_RGBA_8888);
        window_ = window;
    }
    ++surfaceGeneration_;
}

void LibretroHost::clearSurface() {
    std::lock_guard<std::mutex> lock(surfaceMutex_);
    if (window_) {
        ANativeWindow_release(window_);
        window_ = nullptr;
    }
    ++surfaceGeneration_;
}

void LibretroHost::setVideoFilter(int filterMode) {
    videoFilterMode_ = filterMode;
}

void LibretroHost::setAspectMode(int aspectMode) {
    aspectMode_ = aspectMode;
}

void LibretroHost::setInput(int port, uint32_t buttonMask, int16_t lx, int16_t ly, int16_t rx, int16_t ry) {
    if (port < 0 || port >= 4) return;
    std::lock_guard<std::mutex> lock(inputMutex_);
    ports_[port].buttons = buttonMask;
    ports_[port].lx = lx;
    ports_[port].ly = ly;
    ports_[port].rx = rx;
    ports_[port].ry = ry;
}

void LibretroHost::setPointer(bool pressed, float normX, float normY) {
    std::lock_guard<std::mutex> lock(inputMutex_);
    if (!pressed || lastWinW_ <= 0 || lastWinH_ <= 0 || lastDstW_ <= 0 || lastDstH_ <= 0) {
        pointerPressed_ = false;
        return;
    }
    const float px = normX * static_cast<float>(lastWinW_);
    const float py = normY * static_cast<float>(lastWinH_);
    if (px < static_cast<float>(lastDstX_) || px > static_cast<float>(lastDstX_ + lastDstW_) ||
        py < static_cast<float>(lastDstY_) || py > static_cast<float>(lastDstY_ + lastDstH_)) {
        pointerPressed_ = false;
        return;
    }
    const float rx = ((px - static_cast<float>(lastDstX_)) / static_cast<float>(lastDstW_)) * 2.0f - 1.0f;
    const float ry = ((py - static_cast<float>(lastDstY_)) / static_cast<float>(lastDstH_)) * 2.0f - 1.0f;
    pointerX_ = static_cast<int16_t>(std::clamp(static_cast<int>(std::lround(rx * 32767.0f)), -32767, 32767));
    pointerY_ = static_cast<int16_t>(std::clamp(static_cast<int>(std::lround(ry * 32767.0f)), -32767, 32767));
    pointerPressed_ = true;
}

bool LibretroHost::stepFrame() {
    std::lock_guard<std::mutex> lock(hostMutex_);
    if (!gameLoaded_ || !fnRun_) return false;
    if (hwRenderEnabled_) {
        ensureHwContextReadyLocked();
        if (!hwContextInitialized_ || hwFbo_ == 0) {
            return true;
        }
        glBindFramebuffer(GL_FRAMEBUFFER, hwFbo_);
        glViewport(0, 0, static_cast<GLsizei>(hwFboW_), static_cast<GLsizei>(hwFboH_));
    }
    fnRun_();
    if (++saveRamFrameCounter_ >= 300) {
        saveRamFrameCounter_ = 0;
        persistSaveRamLocked(false);
    }
    return true;
}

void LibretroHost::loadSaveRamLocked() {
    if (saveRamPath_.empty() || !fnGetMemoryData_ || !fnGetMemorySize_) return;
    void *memory = fnGetMemoryData_(RETRO_MEMORY_SAVE_RAM);
    const size_t memorySize = fnGetMemorySize_(RETRO_MEMORY_SAVE_RAM);
    if (!memory || memorySize == 0) return;

    std::ifstream input(saveRamPath_, std::ios::binary | std::ios::ate);
    if (input.is_open()) {
        const auto fileSize = input.tellg();
        if (fileSize > 0) {
            input.seekg(0, std::ios::beg);
            const size_t bytes = std::min(memorySize, static_cast<size_t>(fileSize));
            input.read(reinterpret_cast<char *>(memory), static_cast<std::streamsize>(bytes));
            LOGI("SRAM restaurada: %zu bytes desde %s", bytes, saveRamPath_.c_str());
        }
    }

    const auto *data = reinterpret_cast<const uint8_t *>(memory);
    uint64_t hash = 1469598103934665603ULL;
    for (size_t i = 0; i < memorySize; ++i) {
        hash ^= data[i];
        hash *= 1099511628211ULL;
    }
    saveRamHash_ = hash;
}

void LibretroHost::persistSaveRamLocked(bool force) {
    if (saveRamPath_.empty() || !fnGetMemoryData_ || !fnGetMemorySize_) return;
    const void *memory = fnGetMemoryData_(RETRO_MEMORY_SAVE_RAM);
    const size_t memorySize = fnGetMemorySize_(RETRO_MEMORY_SAVE_RAM);
    if (!memory || memorySize == 0) return;

    const auto *data = reinterpret_cast<const uint8_t *>(memory);
    uint64_t hash = 1469598103934665603ULL;
    for (size_t i = 0; i < memorySize; ++i) {
        hash ^= data[i];
        hash *= 1099511628211ULL;
    }
    if (!force && hash == saveRamHash_) return;

    const std::string tempPath = saveRamPath_ + ".tmp";
    {
        std::ofstream output(tempPath, std::ios::binary | std::ios::trunc);
        if (!output.is_open()) {
            LOGE("No se pudo abrir SRAM temporal: %s", tempPath.c_str());
            return;
        }
        output.write(reinterpret_cast<const char *>(memory), static_cast<std::streamsize>(memorySize));
        output.flush();
        if (!output.good()) {
            output.close();
            std::remove(tempPath.c_str());
            LOGE("No se pudo escribir SRAM: %s", tempPath.c_str());
            return;
        }
    }
    if (std::rename(tempPath.c_str(), saveRamPath_.c_str()) != 0) {
        std::remove(tempPath.c_str());
        LOGE("No se pudo reemplazar SRAM: %s", saveRamPath_.c_str());
        return;
    }
    saveRamHash_ = hash;
    LOGI("SRAM guardada: %zu bytes en %s", memorySize, saveRamPath_.c_str());
}

void LibretroHost::resetCore() {
    std::lock_guard<std::mutex> lock(hostMutex_);
    if (gameLoaded_ && fnReset_) {
        fnReset_();
    }
}

size_t LibretroHost::drainAudio(int16_t *dst, size_t maxSamples) {
    std::lock_guard<std::mutex> lock(audioMutex_);
    size_t count = std::min(maxSamples, audioRing_.size());
    for (size_t i = 0; i < count; ++i) {
        dst[i] = audioRing_.front();
        audioRing_.pop_front();
    }
    return count;
}

std::vector<uint8_t> LibretroHost::serializeState() {
    std::lock_guard<std::mutex> lock(hostMutex_);
    if (!gameLoaded_ || !fnSerializeSize_ || !fnSerialize_) return {};
    size_t size = fnSerializeSize_();
    if (size == 0) return {};
    std::vector<uint8_t> out(size);
    if (!fnSerialize_(out.data(), size)) return {};
    return out;
}

bool LibretroHost::unserializeState(const uint8_t *data, size_t len) {
    std::lock_guard<std::mutex> lock(hostMutex_);
    if (!gameLoaded_ || !fnUnserialize_ || !data || len == 0) return false;
    return fnUnserialize_(data, len);
}

void LibretroHost::resetCheats() {
    std::lock_guard<std::mutex> lock(hostMutex_);
    if (gameLoaded_ && fnCheatReset_) {
        fnCheatReset_();
    }
}

void LibretroHost::setCheat(unsigned index, bool enabled, const std::string &code) {
    std::lock_guard<std::mutex> lock(hostMutex_);
    if (gameLoaded_ && fnCheatSet_) {
        fnCheatSet_(index, enabled, code.c_str());
    }
}

CoreMetaInfo LibretroHost::getMeta() {
    std::lock_guard<std::mutex> lock(hostMutex_);
    CoreMetaInfo meta;
    meta.coreLoaded = coreInitialized_;
    meta.gameLoaded = gameLoaded_;
    meta.coreName = coreName_;
    meta.coreVersion = coreVersion_;
    meta.validExtensions = validExtensions_;
    meta.fps = fps_;
    meta.sampleRate = sampleRate_;
    meta.baseWidth = baseWidth_;
    meta.baseHeight = baseHeight_;
    meta.serializeSize = (gameLoaded_ && fnSerializeSize_) ? fnSerializeSize_() : 0;
    meta.lastError = lastError_;
    return meta;
}

std::string LibretroHost::getLastCoreMessage() {
    std::lock_guard<std::mutex> lock(envMutex_);
    return lastCoreMessage_;
}

void LibretroHost::recordCoreMessage(const std::string &msg) {
    if (msg.empty()) return;
    std::string trimmed = msg;
    while (!trimmed.empty() && (trimmed.back() == '\n' || trimmed.back() == '\r')) {
        trimmed.pop_back();
    }
    if (trimmed.empty()) return;
    std::lock_guard<std::mutex> lock(envMutex_);
    lastCoreMessage_ = trimmed;
}

// --- Static Callbacks ---

bool LibretroHost::cbEnvironment(unsigned cmd, void *data) {
    return LibretroHost::instance().handleEnvironment(cmd, data);
}

void LibretroHost::cbVideoRefresh(const void *data, unsigned width, unsigned height, size_t pitch) {
    LibretroHost::instance().handleVideoRefresh(data, width, height, pitch);
}

void LibretroHost::cbAudioSample(int16_t left, int16_t right) {
    int16_t pair[2] = {left, right};
    LibretroHost::instance().handleAudioBatch(pair, 1);
}

size_t LibretroHost::cbAudioSampleBatch(const int16_t *data, size_t frames) {
    LibretroHost::instance().handleAudioBatch(data, frames);
    return frames;
}

void LibretroHost::cbInputPoll() {
    // Inputs are pushed asynchronously from UI / Netplay via setInput().
}

int16_t LibretroHost::cbInputState(unsigned port, unsigned device, unsigned index, unsigned id) {
    return LibretroHost::instance().handleInputState(port, device, index, id);
}

void LibretroHost::cbCoreLog(enum retro_log_level level, const char *fmt, ...) {
    char buf[1024];
    va_list args;
    va_start(args, fmt);
    std::vsnprintf(buf, sizeof(buf), fmt, args);
    va_end(args);
    int androidLevel = ANDROID_LOG_INFO;
    if (level == RETRO_LOG_DEBUG) androidLevel = ANDROID_LOG_DEBUG;
    else if (level == RETRO_LOG_WARN) androidLevel = ANDROID_LOG_WARN;
    else if (level == RETRO_LOG_ERROR) androidLevel = ANDROID_LOG_ERROR;
    __android_log_write(androidLevel, "LibretroCore", buf);
    if (level == RETRO_LOG_ERROR) {
        LibretroHost::instance().recordCoreMessage(buf);
    }
}

bool LibretroHost::handleEnvironment(unsigned cmd, void *data) {
    switch (cmd) {
        case RETRO_ENVIRONMENT_GET_CAN_DUPE:
            if (data) *reinterpret_cast<bool *>(data) = true;
            return true;
        case RETRO_ENVIRONMENT_GET_OVERSCAN:
            if (data) *reinterpret_cast<bool *>(data) = false;
            return true;
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:
            if (data) {
                auto fmt = *reinterpret_cast<enum retro_pixel_format *>(data);
                if (fmt == RETRO_PIXEL_FORMAT_0RGB1555 ||
                    fmt == RETRO_PIXEL_FORMAT_XRGB8888 ||
                    fmt == RETRO_PIXEL_FORMAT_RGB565) {
                    pixelFormat_ = fmt;
                    return true;
                }
            }
            return false;
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
        case RETRO_ENVIRONMENT_GET_CORE_ASSETS_DIRECTORY:
            if (data) {
                *reinterpret_cast<const char **>(data) = systemDir_.c_str();
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
            if (data) {
                *reinterpret_cast<const char **>(data) = saveDir_.c_str();
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_LIBRETRO_PATH:
            if (data) {
                *reinterpret_cast<const char **>(data) = currentCorePath_.c_str();
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_USERNAME:
            if (data) {
                *reinterpret_cast<const char **>(data) = "SuperRetro";
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_LANGUAGE:
            if (data) {
                *reinterpret_cast<unsigned *>(data) = RETRO_LANGUAGE_SPANISH;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_SUPPORT_NO_GAME:
            if (data) supportNoGame_ = *reinterpret_cast<const bool *>(data);
            return true;
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
            if (data) {
                reinterpret_cast<struct retro_log_callback *>(data)->log = &LibretroHost::cbCoreLog;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_PERF_INTERFACE:
            if (data) {
                auto *cb = reinterpret_cast<struct retro_perf_callback *>(data);
                cb->get_time_usec = &perfGetTimeUsec;
                cb->get_cpu_features = &perfGetCpuFeatures;
                cb->get_perf_counter = &perfGetCounter;
                cb->perf_register = &perfRegister;
                cb->perf_start = &perfStart;
                cb->perf_stop = &perfStop;
                cb->perf_log = &perfLog;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_RUMBLE_INTERFACE:
            if (data) {
                reinterpret_cast<struct retro_rumble_interface *>(data)->set_rumble_state = &rumbleSetState;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_INPUT_DEVICE_CAPABILITIES:
            if (data) {
                *reinterpret_cast<uint64_t *>(data) =
                    (1ULL << RETRO_DEVICE_JOYPAD) |
                    (1ULL << RETRO_DEVICE_ANALOG) |
                    (1ULL << RETRO_DEVICE_POINTER);
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_INPUT_MAX_USERS:
            if (data) {
                *reinterpret_cast<unsigned *>(data) = 4;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_GEOMETRY:
            if (data) {
                const auto *geom = reinterpret_cast<const struct retro_game_geometry *>(data);
                if (geom->base_width > 0) baseWidth_ = geom->base_width;
                if (geom->base_height > 0) baseHeight_ = geom->base_height;
                if (geom->aspect_ratio > 0.1f) aspectRatio_ = geom->aspect_ratio;
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_VARIABLES:
            if (data) {
                const auto *vars = reinterpret_cast<const struct retro_variable *>(data);
                std::lock_guard<std::mutex> elock(envMutex_);
                for (size_t i = 0; vars[i].key != nullptr; ++i) {
                    std::string defVal = parseLegacyVarDefault(vars[i].value);
                    if (!defVal.empty()) {
                        coreVars_.emplace(vars[i].key, defVal);
                    }
                }
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS:
            if (data) {
                const auto *defs = reinterpret_cast<const struct retro_core_option_definition *>(data);
                std::lock_guard<std::mutex> elock(envMutex_);
                for (size_t i = 0; defs[i].key != nullptr; ++i) {
                    storeCoreOptionDefault(coreVars_, defs[i].key, defs[i].default_value, defs[i].values);
                }
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_INTL:
            if (data) {
                const auto *intl = reinterpret_cast<const struct retro_core_options_intl *>(data);
                if (intl->us) {
                    std::lock_guard<std::mutex> elock(envMutex_);
                    for (size_t i = 0; intl->us[i].key != nullptr; ++i) {
                        storeCoreOptionDefault(coreVars_, intl->us[i].key, intl->us[i].default_value, intl->us[i].values);
                    }
                }
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2:
            if (data) {
                const auto *v2 = reinterpret_cast<const struct retro_core_options_v2 *>(data);
                if (v2->definitions) {
                    std::lock_guard<std::mutex> elock(envMutex_);
                    for (size_t i = 0; v2->definitions[i].key != nullptr; ++i) {
                        storeCoreOptionDefault(
                            coreVars_,
                            v2->definitions[i].key,
                            v2->definitions[i].default_value,
                            v2->definitions[i].values
                        );
                    }
                }
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2_INTL:
            if (data) {
                const auto *intl = reinterpret_cast<const struct retro_core_options_v2_intl *>(data);
                if (intl->us && intl->us->definitions) {
                    std::lock_guard<std::mutex> elock(envMutex_);
                    for (size_t i = 0; intl->us->definitions[i].key != nullptr; ++i) {
                        storeCoreOptionDefault(
                            coreVars_,
                            intl->us->definitions[i].key,
                            intl->us->definitions[i].default_value,
                            intl->us->definitions[i].values
                        );
                    }
                }
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_DISPLAY:
            return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE:
            if (data) {
                auto *var = reinterpret_cast<struct retro_variable *>(data);
                if (var->key) {
                    if (const char *forced = resolveMobileCoreOverride(var->key)) {
                        var->value = forced;
                        return true;
                    }
                    std::lock_guard<std::mutex> elock(envMutex_);
                    auto it = coreVars_.find(var->key);
                    if (it != coreVars_.end()) {
                        var->value = it->second.c_str();
                        return true;
                    }
                }
                var->value = nullptr;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:
            if (data) *reinterpret_cast<bool *>(data) = false;
            return true;
        case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO:
            if (data) {
                const auto *av = reinterpret_cast<const struct retro_system_av_info *>(data);
                if (av->timing.fps > 1.0) fps_ = av->timing.fps;
                if (av->timing.sample_rate > 1000.0) sampleRate_ = av->timing.sample_rate;
                if (av->geometry.base_width > 0) baseWidth_ = av->geometry.base_width;
                if (av->geometry.base_height > 0) baseHeight_ = av->geometry.base_height;
                if (av->geometry.aspect_ratio > 0.1f) {
                    aspectRatio_ = av->geometry.aspect_ratio;
                } else if (baseHeight_ > 0) {
                    aspectRatio_ = static_cast<float>(baseWidth_) / static_cast<float>(baseHeight_);
                }
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_AUDIO_VIDEO_ENABLE:
        case 47:
            if (data) *reinterpret_cast<int *>(data) = 3;
            return true;
        case RETRO_ENVIRONMENT_GET_FASTFORWARDING:
            if (data) *reinterpret_cast<bool *>(data) = false;
            return true;
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:
        case 51:
            return true;
        case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION:
            if (data) *reinterpret_cast<unsigned *>(data) = 2;
            return true;
        case RETRO_ENVIRONMENT_GET_MESSAGE_INTERFACE_VERSION:
            if (data) *reinterpret_cast<unsigned *>(data) = 1;
            return true;
        case RETRO_ENVIRONMENT_SET_MESSAGE:
            if (data) {
                const auto *msg = reinterpret_cast<const struct retro_message *>(data);
                if (msg->msg && *msg->msg) {
                    LOGI("CoreMsg: %s", msg->msg);
                    recordCoreMessage(msg->msg);
                }
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_SET_MESSAGE_EXT:
            if (data) {
                const auto *msg = reinterpret_cast<const struct retro_message_ext *>(data);
                if (msg->msg && *msg->msg) {
                    LOGI("CoreMsgExt: %s", msg->msg);
                    recordCoreMessage(msg->msg);
                }
                return true;
            }
            return false;
        case RETRO_ENVIRONMENT_GET_PREFERRED_HW_RENDER:
            if (data) *reinterpret_cast<unsigned *>(data) = RETRO_HW_CONTEXT_OPENGLES3;
            return true;
        case RETRO_ENVIRONMENT_SET_HW_SHARED_CONTEXT:
            hwSharedContext_ = true;
            return true;
        case RETRO_ENVIRONMENT_SET_HW_RENDER:
            if (data) {
                auto *cb = reinterpret_cast<struct retro_hw_render_callback *>(data);
                if (cb->context_type == RETRO_HW_CONTEXT_OPENGLES2 ||
                    cb->context_type == RETRO_HW_CONTEXT_OPENGLES3 ||
                    cb->context_type == RETRO_HW_CONTEXT_OPENGLES_VERSION) {
                    cb->get_current_framebuffer = &LibretroHost::cbHwGetFramebuffer;
                    cb->get_proc_address = &LibretroHost::cbHwGetProcAddress;
                    hwCallback_ = *cb;
                    hwRenderEnabled_ = true;
                    LOGI("Core solicitó HW Render GLES (tipo=%d ver=%u.%u)",
                         static_cast<int>(cb->context_type), cb->version_major, cb->version_minor);
                    return true;
                } else {
                    LOGW("Core solicitó HW Render NO GLES (tipo=%d)", static_cast<int>(cb->context_type));
                }
            }
            return false;
        case RETRO_ENVIRONMENT_GET_JIT_CAPABLE:
            if (data) *reinterpret_cast<bool *>(data) = true;
            return true;
        case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
        case RETRO_ENVIRONMENT_SET_PERFORMANCE_LEVEL:
        case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO:
        case RETRO_ENVIRONMENT_SET_MEMORY_MAPS:
        case 36:
        case RETRO_ENVIRONMENT_SET_SERIALIZATION_QUIRKS:
        case RETRO_ENVIRONMENT_SET_SUPPORT_ACHIEVEMENTS:
        case 42:
            return true;
        default: {
            std::lock_guard<std::mutex> elock(envMutex_);
            if (loggedUnhandledCmds_.insert(cmd).second) {
                LOGI("Unhandled env cmd=%u (0x%x)", cmd, cmd);
            }
            return false;
        }
    }
}

void LibretroHost::handleVideoRefresh(const void *data, unsigned width, unsigned height, size_t pitch) {
    if (hwRenderEnabled_) {
        if (data == RETRO_HW_FRAME_BUFFER_VALID) {
            if (width > 0 && height > 0) {
                frameWidth_ = width;
                frameHeight_ = height;
                blitHwFrameLocked(width, height, false);
                if (width > hwFboW_ || height > hwFboH_) {
                    ensureHwFboSizeLocked(std::max(width, hwFboW_), std::max(height, hwFboH_));
                    glBindFramebuffer(GL_FRAMEBUFFER, hwFbo_);
                }
            }
            return;
        }
        if (!data || width == 0 || height == 0) {
            if (frameWidth_ > 0 && frameHeight_ > 0) {
                blitHwFrameLocked(frameWidth_, frameHeight_, false);
            }
            return;
        }
        // Fallback when HW-capable core sends CPU buffer (e.g. menu/bios)
        frameWidth_ = width;
        frameHeight_ = height;
        rgbaFrame_.resize(static_cast<size_t>(width) * static_cast<size_t>(height));
        const auto *srcBytes = reinterpret_cast<const uint8_t *>(data);
        if (pixelFormat_ == RETRO_PIXEL_FORMAT_XRGB8888) {
            for (unsigned y = 0; y < height; ++y) {
                const auto *row = reinterpret_cast<const uint32_t *>(srcBytes + y * pitch);
                uint32_t *dst = rgbaFrame_.data() + y * width;
                for (unsigned x = 0; x < width; ++x) {
                    uint32_t px = row[x];
                    dst[x] = packRgba((px >> 16) & 0xFFu, (px >> 8) & 0xFFu, px & 0xFFu);
                }
            }
        } else if (pixelFormat_ == RETRO_PIXEL_FORMAT_RGB565) {
            for (unsigned y = 0; y < height; ++y) {
                const auto *row = reinterpret_cast<const uint16_t *>(srcBytes + y * pitch);
                uint32_t *dst = rgbaFrame_.data() + y * width;
                for (unsigned x = 0; x < width; ++x) {
                    uint16_t px = row[x];
                    dst[x] = packRgba(((px >> 11) & 0x1Fu) * 255u / 31u,
                                      ((px >> 5) & 0x3Fu) * 255u / 63u,
                                      (px & 0x1Fu) * 255u / 31u);
                }
            }
        } else {
            for (unsigned y = 0; y < height; ++y) {
                const auto *row = reinterpret_cast<const uint16_t *>(srcBytes + y * pitch);
                uint32_t *dst = rgbaFrame_.data() + y * width;
                for (unsigned x = 0; x < width; ++x) {
                    uint16_t px = row[x];
                    dst[x] = packRgba(((px >> 10) & 0x1Fu) * 255u / 31u,
                                      ((px >> 5) & 0x1Fu) * 255u / 31u,
                                      (px & 0x1Fu) * 255u / 31u);
                }
            }
        }
        blitHwFrameLocked(width, height, true);
        return;
    }

    if (!data || width == 0 || height == 0) {
        // Frame dupe: re-blit previous frame if surface needs refresh
        blitFrameToSurfaceLocked();
        return;
    }

    frameWidth_ = width;
    frameHeight_ = height;
    rgbaFrame_.resize(static_cast<size_t>(width) * static_cast<size_t>(height));

    const auto *srcBytes = reinterpret_cast<const uint8_t *>(data);
    if (pixelFormat_ == RETRO_PIXEL_FORMAT_XRGB8888) {
        for (unsigned y = 0; y < height; ++y) {
            const auto *row = reinterpret_cast<const uint32_t *>(srcBytes + y * pitch);
            uint32_t *dst = rgbaFrame_.data() + y * width;
            for (unsigned x = 0; x < width; ++x) {
                uint32_t px = row[x];
                uint8_t r = static_cast<uint8_t>((px >> 16) & 0xFFu);
                uint8_t g = static_cast<uint8_t>((px >> 8) & 0xFFu);
                uint8_t b = static_cast<uint8_t>(px & 0xFFu);
                dst[x] = packRgba(r, g, b);
            }
        }
    } else if (pixelFormat_ == RETRO_PIXEL_FORMAT_RGB565) {
        for (unsigned y = 0; y < height; ++y) {
            const auto *row = reinterpret_cast<const uint16_t *>(srcBytes + y * pitch);
            uint32_t *dst = rgbaFrame_.data() + y * width;
            for (unsigned x = 0; x < width; ++x) {
                uint16_t px = row[x];
                uint8_t r = static_cast<uint8_t>(((px >> 11) & 0x1Fu) * 255u / 31u);
                uint8_t g = static_cast<uint8_t>(((px >> 5) & 0x3Fu) * 255u / 63u);
                uint8_t b = static_cast<uint8_t>((px & 0x1Fu) * 255u / 31u);
                dst[x] = packRgba(r, g, b);
            }
        }
    } else { // 0RGB1555
        for (unsigned y = 0; y < height; ++y) {
            const auto *row = reinterpret_cast<const uint16_t *>(srcBytes + y * pitch);
            uint32_t *dst = rgbaFrame_.data() + y * width;
            for (unsigned x = 0; x < width; ++x) {
                uint16_t px = row[x];
                uint8_t r = static_cast<uint8_t>(((px >> 10) & 0x1Fu) * 255u / 31u);
                uint8_t g = static_cast<uint8_t>(((px >> 5) & 0x1Fu) * 255u / 31u);
                uint8_t b = static_cast<uint8_t>((px & 0x1Fu) * 255u / 31u);
                dst[x] = packRgba(r, g, b);
            }
        }
    }

    blitFrameToSurfaceLocked();
}

void LibretroHost::blitFrameToSurfaceLocked() {
    std::lock_guard<std::mutex> lock(surfaceMutex_);
    if (!window_ || rgbaFrame_.empty() || frameWidth_ == 0 || frameHeight_ == 0) return;

    ANativeWindow_Buffer buf{};
    if (ANativeWindow_lock(window_, &buf, nullptr) != 0) return;

    const int winW = buf.width;
    const int winH = buf.height;
    if (winW <= 0 || winH <= 0 || !buf.bits) {
        ANativeWindow_unlockAndPost(window_);
        return;
    }

    const uint32_t bgColor = packRgba(8, 7, 14);
    int dstX = 0, dstY = 0, dstW = winW, dstH = winH;

    if (aspectMode_ == 0) { // FIT_DAR
        float dar = aspectRatio_ > 0.1f ? aspectRatio_ : (static_cast<float>(frameWidth_) / frameHeight_);
        float winAspect = static_cast<float>(winW) / static_cast<float>(winH);
        if (winAspect > dar) {
            dstH = winH;
            dstW = std::max(1, static_cast<int>(winH * dar));
            dstX = (winW - dstW) / 2;
        } else {
            dstW = winW;
            dstH = std::max(1, static_cast<int>(winW / dar));
            dstY = (winH - dstH) / 2;
        }
    } else if (aspectMode_ == 2) { // INTEGER
        int scaleX = std::max(1, winW / static_cast<int>(frameWidth_));
        int scaleY = std::max(1, winH / static_cast<int>(frameHeight_));
        int scale = std::min(scaleX, scaleY);
        dstW = static_cast<int>(frameWidth_) * scale;
        dstH = static_cast<int>(frameHeight_) * scale;
        dstX = (winW - dstW) / 2;
        dstY = (winH - dstH) / 2;
    }

    auto *outBase = reinterpret_cast<uint32_t *>(buf.bits);
    const int stride = buf.stride;

    // Fill background margins
    for (int y = 0; y < winH; ++y) {
        if (y < dstY || y >= dstY + dstH) {
            std::fill_n(outBase + y * stride, winW, bgColor);
        } else {
            if (dstX > 0) std::fill_n(outBase + y * stride, dstX, bgColor);
            int rightStart = dstX + dstW;
            if (rightStart < winW) std::fill_n(outBase + y * stride + rightStart, winW - rightStart, bgColor);
        }
    }

    const int filter = videoFilterMode_;
    const int srcW = static_cast<int>(frameWidth_);
    const int srcH = static_cast<int>(frameHeight_);

    if (filter == 1) { // BILINEAR
        for (int y = 0; y < dstH; ++y) {
            float gy = (static_cast<float>(y) + 0.5f) * srcH / dstH - 0.5f;
            int y0 = std::clamp(static_cast<int>(std::floor(gy)), 0, srcH - 1);
            int y1 = std::min(y0 + 1, srcH - 1);
            float fy = std::clamp(gy - y0, 0.0f, 1.0f);
            uint32_t *outRow = outBase + (dstY + y) * stride + dstX;
            const uint32_t *r0 = rgbaFrame_.data() + y0 * srcW;
            const uint32_t *r1 = rgbaFrame_.data() + y1 * srcW;

            for (int x = 0; x < dstW; ++x) {
                float gx = (static_cast<float>(x) + 0.5f) * srcW / dstW - 0.5f;
                int x0 = std::clamp(static_cast<int>(std::floor(gx)), 0, srcW - 1);
                int x1 = std::min(x0 + 1, srcW - 1);
                float fx = std::clamp(gx - x0, 0.0f, 1.0f);
                outRow[x] = lerpRgba(r0[x0], r0[x1], r1[x0], r1[x1], fx, fy);
            }
        }
    } else {
        std::vector<int> xMap(dstW);
        for (int x = 0; x < dstW; ++x) {
            xMap[x] = std::min(srcW - 1, (x * srcW) / dstW);
        }

        for (int y = 0; y < dstH; ++y) {
            int sy = std::min(srcH - 1, (y * srcH) / dstH);
            const uint32_t *srcRow = rgbaFrame_.data() + sy * srcW;
            uint32_t *outRow = outBase + (dstY + y) * stride + dstX;

            if (filter == 2 && (y % 2 == 1)) { // CRT scanlines
                for (int x = 0; x < dstW; ++x) {
                    outRow[x] = scalePixel(srcRow[xMap[x]], 0.68f);
                }
            } else if (filter == 3) { // LCD grid
                bool rowGrid = (y % 3 == 2);
                for (int x = 0; x < dstW; ++x) {
                    uint32_t px = srcRow[xMap[x]];
                    if (rowGrid || (x % 3 == 2)) {
                        outRow[x] = scalePixel(px, 0.80f);
                    } else {
                        outRow[x] = px;
                    }
                }
            } else {
                for (int x = 0; x < dstW; ++x) {
                    outRow[x] = srcRow[xMap[x]];
                }
            }
        }
    }

    ANativeWindow_unlockAndPost(window_);

    {
        std::lock_guard<std::mutex> ilock(inputMutex_);
        lastWinW_ = winW;
        lastWinH_ = winH;
        lastDstX_ = dstX;
        lastDstY_ = dstY;
        lastDstW_ = dstW;
        lastDstH_ = dstH;
    }
}

void LibretroHost::handleAudioBatch(const int16_t *data, size_t frames) {
    if (!data || frames == 0) return;
    std::lock_guard<std::mutex> lock(audioMutex_);
    size_t samples = frames * 2;
    for (size_t i = 0; i < samples; ++i) {
        if (audioRing_.size() >= kMaxAudioSamples) {
            audioRing_.pop_front();
        }
        audioRing_.push_back(data[i]);
    }
}

int16_t LibretroHost::handleInputState(unsigned port, unsigned device, unsigned index, unsigned id) {
    if (port >= 4) return 0;
    std::lock_guard<std::mutex> lock(inputMutex_);
    const PortInputState &p = ports_[port];
    if (device == RETRO_DEVICE_JOYPAD) {
        if (id == RETRO_DEVICE_ID_JOYPAD_MASK) {
            return static_cast<int16_t>(p.buttons & 0xFFFFu);
        }
        if (id >= 16) return 0;
        return (p.buttons & (1u << id)) ? 1 : 0;
    }
    if (device == RETRO_DEVICE_ANALOG) {
        if (index == RETRO_DEVICE_INDEX_ANALOG_LEFT) {
            return (id == RETRO_DEVICE_ID_ANALOG_X) ? p.lx : p.ly;
        }
        if (index == RETRO_DEVICE_INDEX_ANALOG_RIGHT) {
            return (id == RETRO_DEVICE_ID_ANALOG_X) ? p.rx : p.ry;
        }
    }
    if (device == RETRO_DEVICE_POINTER) {
        if (index > 0) return 0;
        switch (id) {
            case RETRO_DEVICE_ID_POINTER_X:
                return pointerPressed_ ? pointerX_ : 0;
            case RETRO_DEVICE_ID_POINTER_Y:
                return pointerPressed_ ? pointerY_ : 0;
            case RETRO_DEVICE_ID_POINTER_PRESSED:
            case RETRO_DEVICE_ID_POINTER_COUNT:
                return pointerPressed_ ? 1 : 0;
            default:
                return 0;
        }
    }
    return 0;
}

// --- Hardware Render (EGL / GLES3) ---

uintptr_t LibretroHost::cbHwGetFramebuffer() {
    return static_cast<uintptr_t>(LibretroHost::instance().hwFbo_);
}

retro_proc_address_t LibretroHost::cbHwGetProcAddress(const char *sym) {
    if (!sym) return nullptr;
    auto fn = reinterpret_cast<retro_proc_address_t>(eglGetProcAddress(sym));
    if (!fn) {
        fn = reinterpret_cast<retro_proc_address_t>(dlsym(RTLD_DEFAULT, sym));
    }
    return fn;
}

void LibretroHost::ensureHwContextReadyLocked() {
    ANativeWindow *winCopy = nullptr;
    uint64_t gen = 0;
    {
        std::lock_guard<std::mutex> slock(surfaceMutex_);
        gen = surfaceGeneration_;
        if (window_) {
            ANativeWindow_acquire(window_);
            winCopy = window_;
        }
    }

    if (!winCopy) {
        if (eglDisplay_ != EGL_NO_DISPLAY && eglSurface_ != EGL_NO_SURFACE) {
            eglMakeCurrent(eglDisplay_, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
            eglDestroySurface(eglDisplay_, eglSurface_);
            eglSurface_ = EGL_NO_SURFACE;
        }
        return;
    }

    if (eglDisplay_ == EGL_NO_DISPLAY) {
        eglDisplay_ = eglGetDisplay(EGL_DEFAULT_DISPLAY);
        if (eglDisplay_ == EGL_NO_DISPLAY || !eglInitialize(eglDisplay_, nullptr, nullptr)) {
            LOGE("No se pudo inicializar EGLDisplay");
            ANativeWindow_release(winCopy);
            return;
        }

        const EGLint depthBits = hwCallback_.depth ? 16 : 0;
        const EGLint stencilBits = hwCallback_.stencil ? 8 : 0;
        const EGLint attribs3[] = {
            EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
            EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
            EGL_RED_SIZE, 8,
            EGL_GREEN_SIZE, 8,
            EGL_BLUE_SIZE, 8,
            EGL_ALPHA_SIZE, 8,
            EGL_DEPTH_SIZE, depthBits,
            EGL_STENCIL_SIZE, stencilBits,
            EGL_NONE
        };
        EGLint numConfigs = 0;
        if (!eglChooseConfig(eglDisplay_, attribs3, &eglConfig_, 1, &numConfigs) || numConfigs == 0) {
            const EGLint attribs2[] = {
                EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT,
                EGL_SURFACE_TYPE, EGL_WINDOW_BIT,
                EGL_RED_SIZE, 8,
                EGL_GREEN_SIZE, 8,
                EGL_BLUE_SIZE, 8,
                EGL_ALPHA_SIZE, 8,
                EGL_NONE
            };
            eglChooseConfig(eglDisplay_, attribs2, &eglConfig_, 1, &numConfigs);
        }
        if (numConfigs == 0) {
            LOGE("No se encontró EGLConfig compatible");
            ANativeWindow_release(winCopy);
            return;
        }

        if (hwCallback_.version_major >= 3) {
            const EGLint ctxAttribsKhr[] = {
                EGL_CONTEXT_MAJOR_VERSION_KHR, static_cast<EGLint>(hwCallback_.version_major),
                EGL_CONTEXT_MINOR_VERSION_KHR, static_cast<EGLint>(hwCallback_.version_minor),
                EGL_NONE
            };
            eglContext_ = eglCreateContext(eglDisplay_, eglConfig_, EGL_NO_CONTEXT, ctxAttribsKhr);
        }
        if (eglContext_ == EGL_NO_CONTEXT) {
            const EGLint ctxAttribs3[] = {EGL_CONTEXT_CLIENT_VERSION, 3, EGL_NONE};
            eglContext_ = eglCreateContext(eglDisplay_, eglConfig_, EGL_NO_CONTEXT, ctxAttribs3);
        }
        if (eglContext_ == EGL_NO_CONTEXT) {
            const EGLint ctxAttribs2[] = {EGL_CONTEXT_CLIENT_VERSION, 2, EGL_NONE};
            eglContext_ = eglCreateContext(eglDisplay_, eglConfig_, EGL_NO_CONTEXT, ctxAttribs2);
        }
        if (eglContext_ == EGL_NO_CONTEXT) {
            LOGE("No se pudo crear EGLContext");
            ANativeWindow_release(winCopy);
            return;
        }
    }

    if (eglSurface_ == EGL_NO_SURFACE || activeHwSurfaceGen_ != gen) {
        if (eglSurface_ != EGL_NO_SURFACE) {
            eglMakeCurrent(eglDisplay_, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
            eglDestroySurface(eglDisplay_, eglSurface_);
            eglSurface_ = EGL_NO_SURFACE;
        }
        eglSurface_ = eglCreateWindowSurface(eglDisplay_, eglConfig_, winCopy, nullptr);
        activeHwSurfaceGen_ = gen;
    }

    ANativeWindow_release(winCopy);

    if (eglSurface_ == EGL_NO_SURFACE) {
        LOGE("No se pudo crear EGLSurface");
        return;
    }

    if (!eglMakeCurrent(eglDisplay_, eglSurface_, eglSurface_, eglContext_)) {
        LOGE("eglMakeCurrent falló: 0x%x", eglGetError());
        return;
    }
    eglSwapInterval(eglDisplay_, 1);

    if (!hwContextInitialized_) {
        hwBlitProgram_ = createBlitProgram();
        glGenVertexArrays(1, &hwVao_);
        glGenBuffers(1, &hwVbo_);

        const unsigned initW = std::clamp(std::max(baseWidth_, maxWidth_), 640u, 1920u);
        const unsigned initH = std::clamp(std::max(baseHeight_, maxHeight_), 480u, 1440u);
        ensureHwFboSizeLocked(initW, initH);

        hwContextInitialized_ = true;
        if (hwCallback_.context_reset) {
            LOGI("Invocando context_reset() de HW Render (%ux%u FBO=%u)", hwFboW_, hwFboH_, hwFbo_);
            hwCallback_.context_reset();
        }
    }
}

void LibretroHost::ensureHwFboSizeLocked(unsigned targetW, unsigned targetH) {
    if (targetW == 0 || targetH == 0) return;
    if (hwFbo_ != 0 && targetW == hwFboW_ && targetH == hwFboH_) return;

    if (hwDepthStencil_) {
        glDeleteRenderbuffers(1, &hwDepthStencil_);
        hwDepthStencil_ = 0;
    }
    if (hwFboTex_) {
        glDeleteTextures(1, &hwFboTex_);
        hwFboTex_ = 0;
    }
    if (hwFbo_) {
        glDeleteFramebuffers(1, &hwFbo_);
        hwFbo_ = 0;
    }

    hwFboW_ = targetW;
    hwFboH_ = targetH;

    glGenFramebuffers(1, &hwFbo_);
    glBindFramebuffer(GL_FRAMEBUFFER, hwFbo_);

    glGenTextures(1, &hwFboTex_);
    glBindTexture(GL_TEXTURE_2D, hwFboTex_);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, static_cast<GLsizei>(hwFboW_), static_cast<GLsizei>(hwFboH_),
                 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, hwFboTex_, 0);

    if (hwCallback_.depth || hwCallback_.stencil) {
        glGenRenderbuffers(1, &hwDepthStencil_);
        glBindRenderbuffer(GL_RENDERBUFFER, hwDepthStencil_);
        glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH24_STENCIL8,
                              static_cast<GLsizei>(hwFboW_), static_cast<GLsizei>(hwFboH_));
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_STENCIL_ATTACHMENT, GL_RENDERBUFFER, hwDepthStencil_);
    }

    GLenum status = glCheckFramebufferStatus(GL_FRAMEBUFFER);
    if (status != GL_FRAMEBUFFER_COMPLETE) {
        LOGE("FBO HW incompleto: 0x%x", status);
    }
    glBindFramebuffer(GL_FRAMEBUFFER, 0);
}

void LibretroHost::blitHwFrameLocked(unsigned width, unsigned height, bool fromSoftwareBuffer) {
    if (eglDisplay_ == EGL_NO_DISPLAY || eglSurface_ == EGL_NO_SURFACE ||
        eglContext_ == EGL_NO_CONTEXT || !hwBlitProgram_) {
        return;
    }

    EGLint winW = 0, winH = 0;
    eglQuerySurface(eglDisplay_, eglSurface_, EGL_WIDTH, &winW);
    eglQuerySurface(eglDisplay_, eglSurface_, EGL_HEIGHT, &winH);
    if (winW <= 0 || winH <= 0) return;

    GLint prevFbo = 0;
    GLint prevProg = 0;
    GLint prevVao = 0;
    GLint prevArrayBuf = 0;
    GLint prevActiveTex = GL_TEXTURE0;
    GLint prevTex2d = 0;
    GLint prevViewport[4] = {0, 0, 0, 0};
    GLboolean prevColorMask[4] = {GL_TRUE, GL_TRUE, GL_TRUE, GL_TRUE};
    glGetIntegerv(GL_FRAMEBUFFER_BINDING, &prevFbo);
    glGetIntegerv(GL_CURRENT_PROGRAM, &prevProg);
    glGetIntegerv(GL_VERTEX_ARRAY_BINDING, &prevVao);
    glGetIntegerv(GL_ARRAY_BUFFER_BINDING, &prevArrayBuf);
    glGetIntegerv(GL_ACTIVE_TEXTURE, &prevActiveTex);
    glActiveTexture(GL_TEXTURE0);
    glGetIntegerv(GL_TEXTURE_BINDING_2D, &prevTex2d);
    glGetIntegerv(GL_VIEWPORT, prevViewport);
    glGetBooleanv(GL_COLOR_WRITEMASK, prevColorMask);
    const GLboolean prevScissor = glIsEnabled(GL_SCISSOR_TEST);
    const GLboolean prevDepth = glIsEnabled(GL_DEPTH_TEST);
    const GLboolean prevStencil = glIsEnabled(GL_STENCIL_TEST);
    const GLboolean prevCull = glIsEnabled(GL_CULL_FACE);
    const GLboolean prevBlend = glIsEnabled(GL_BLEND);

    glBindFramebuffer(GL_FRAMEBUFFER, 0);
    glDisable(GL_SCISSOR_TEST);
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_STENCIL_TEST);
    glDisable(GL_CULL_FACE);
    glDisable(GL_BLEND);
    glColorMask(GL_TRUE, GL_TRUE, GL_TRUE, GL_TRUE);

    glViewport(0, 0, winW, winH);
    glClearColor(8.0f / 255.0f, 7.0f / 255.0f, 14.0f / 255.0f, 1.0f);
    glClear(GL_COLOR_BUFFER_BIT);

    int dstX = 0, dstY = 0, dstW = winW, dstH = winH;
    if (aspectMode_ == 0) {
        float dar = aspectRatio_ > 0.1f ? aspectRatio_ : (static_cast<float>(width) / height);
        float winAspect = static_cast<float>(winW) / static_cast<float>(winH);
        if (winAspect > dar) {
            dstH = winH;
            dstW = std::max(1, static_cast<int>(winH * dar));
            dstX = (winW - dstW) / 2;
        } else {
            dstW = winW;
            dstH = std::max(1, static_cast<int>(winW / dar));
            dstY = (winH - dstH) / 2;
        }
    } else if (aspectMode_ == 2) {
        int scaleX = std::max(1, winW / static_cast<int>(width));
        int scaleY = std::max(1, winH / static_cast<int>(height));
        int scale = std::min(scaleX, scaleY);
        dstW = static_cast<int>(width) * scale;
        dstH = static_cast<int>(height) * scale;
        dstX = (winW - dstW) / 2;
        dstY = (winH - dstH) / 2;
    }

    glViewport(dstX, dstY, dstW, dstH);

    GLuint texToDraw = hwFboTex_;
    float uMax = (hwFboW_ > 0) ? std::min(1.0f, static_cast<float>(width) / hwFboW_) : 1.0f;
    float vMax = (hwFboH_ > 0) ? std::min(1.0f, static_cast<float>(height) / hwFboH_) : 1.0f;
    float vBottom = hwCallback_.bottom_left_origin ? 0.0f : vMax;
    float vTop = hwCallback_.bottom_left_origin ? vMax : 0.0f;

    if (fromSoftwareBuffer && !rgbaFrame_.empty()) {
        if (!hwSwTex_) glGenTextures(1, &hwSwTex_);
        texToDraw = hwSwTex_;
        glBindTexture(GL_TEXTURE_2D, hwSwTex_);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, static_cast<GLsizei>(width), static_cast<GLsizei>(height),
                     0, GL_RGBA, GL_UNSIGNED_BYTE, rgbaFrame_.data());
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, videoFilterMode_ == 0 ? GL_NEAREST : GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, videoFilterMode_ == 0 ? GL_NEAREST : GL_LINEAR);
        uMax = 1.0f;
        vBottom = 1.0f;
        vTop = 0.0f;
    } else {
        glBindTexture(GL_TEXTURE_2D, texToDraw);
        GLint texFilter = (videoFilterMode_ == 0) ? GL_NEAREST : GL_LINEAR;
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, texFilter);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, texFilter);
    }

    const float verts[] = {
        -1.0f, -1.0f, 0.0f, vBottom,
         1.0f, -1.0f, uMax, vBottom,
        -1.0f,  1.0f, 0.0f, vTop,
         1.0f,  1.0f, uMax, vTop
    };

    glUseProgram(hwBlitProgram_);
    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, texToDraw);
    glUniform1i(glGetUniformLocation(hwBlitProgram_, "uTex"), 0);
    glUniform1i(glGetUniformLocation(hwBlitProgram_, "uFilterMode"), videoFilterMode_);
    glUniform1f(glGetUniformLocation(hwBlitProgram_, "uOutHeight"), static_cast<float>(dstH));

    glBindVertexArray(hwVao_);
    glBindBuffer(GL_ARRAY_BUFFER, hwVbo_);
    glBufferData(GL_ARRAY_BUFFER, sizeof(verts), verts, GL_STREAM_DRAW);
    glEnableVertexAttribArray(0);
    glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), reinterpret_cast<const void *>(0));
    glEnableVertexAttribArray(1);
    glVertexAttribPointer(1, 2, GL_FLOAT, GL_FALSE, 4 * sizeof(float), reinterpret_cast<const void *>(2 * sizeof(float)));

    glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);

    eglSwapBuffers(eglDisplay_, eglSurface_);

    glBindVertexArray(static_cast<GLuint>(prevVao));
    glBindBuffer(GL_ARRAY_BUFFER, static_cast<GLuint>(prevArrayBuf));
    glActiveTexture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, static_cast<GLuint>(prevTex2d));
    glActiveTexture(static_cast<GLenum>(prevActiveTex));
    glUseProgram(static_cast<GLuint>(prevProg));
    glBindFramebuffer(GL_FRAMEBUFFER, static_cast<GLuint>(prevFbo));
    glViewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3]);
    glColorMask(prevColorMask[0], prevColorMask[1], prevColorMask[2], prevColorMask[3]);
    if (prevScissor) glEnable(GL_SCISSOR_TEST); else glDisable(GL_SCISSOR_TEST);
    if (prevDepth) glEnable(GL_DEPTH_TEST); else glDisable(GL_DEPTH_TEST);
    if (prevStencil) glEnable(GL_STENCIL_TEST); else glDisable(GL_STENCIL_TEST);
    if (prevCull) glEnable(GL_CULL_FACE); else glDisable(GL_CULL_FACE);
    if (prevBlend) glEnable(GL_BLEND); else glDisable(GL_BLEND);

    {
        std::lock_guard<std::mutex> ilock(inputMutex_);
        lastWinW_ = winW;
        lastWinH_ = winH;
        lastDstX_ = dstX;
        lastDstY_ = dstY;
        lastDstW_ = dstW;
        lastDstH_ = dstH;
    }
}

void LibretroHost::destroyHwContextLocked() {
    if (eglDisplay_ != EGL_NO_DISPLAY) {
        if (eglContext_ != EGL_NO_CONTEXT) {
            if (eglSurface_ != EGL_NO_SURFACE) {
                eglMakeCurrent(eglDisplay_, eglSurface_, eglSurface_, eglContext_);
            } else {
                eglMakeCurrent(eglDisplay_, EGL_NO_SURFACE, EGL_NO_SURFACE, eglContext_);
            }
            if (hwContextInitialized_ && hwCallback_.context_destroy) {
                hwCallback_.context_destroy();
            }
            if (hwDepthStencil_) { glDeleteRenderbuffers(1, &hwDepthStencil_); hwDepthStencil_ = 0; }
            if (hwFboTex_) { glDeleteTextures(1, &hwFboTex_); hwFboTex_ = 0; }
            if (hwSwTex_) { glDeleteTextures(1, &hwSwTex_); hwSwTex_ = 0; }
            if (hwFbo_) { glDeleteFramebuffers(1, &hwFbo_); hwFbo_ = 0; }
            if (hwVbo_) { glDeleteBuffers(1, &hwVbo_); hwVbo_ = 0; }
            if (hwVao_) { glDeleteVertexArrays(1, &hwVao_); hwVao_ = 0; }
            if (hwBlitProgram_) { glDeleteProgram(hwBlitProgram_); hwBlitProgram_ = 0; }

            eglMakeCurrent(eglDisplay_, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
            eglDestroyContext(eglDisplay_, eglContext_);
            eglContext_ = EGL_NO_CONTEXT;
        }
        if (eglSurface_ != EGL_NO_SURFACE) {
            eglDestroySurface(eglDisplay_, eglSurface_);
            eglSurface_ = EGL_NO_SURFACE;
        }
        eglTerminate(eglDisplay_);
        eglDisplay_ = EGL_NO_DISPLAY;
    }
    eglConfig_ = nullptr;
    hwContextInitialized_ = false;
    hwFboW_ = 0;
    hwFboH_ = 0;
    activeHwSurfaceGen_ = 0;
}
