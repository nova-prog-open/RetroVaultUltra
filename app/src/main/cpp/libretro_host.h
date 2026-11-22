#ifndef SUPERRETRO_LIBRETRO_HOST_H
#define SUPERRETRO_LIBRETRO_HOST_H

#include "libretro.h"

#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <android/native_window.h>
#include <cstdint>
#include <deque>
#include <mutex>
#include <string>
#include <unordered_map>
#include <unordered_set>
#include <vector>

struct PortInputState {
    uint32_t buttons = 0;
    int16_t lx = 0;
    int16_t ly = 0;
    int16_t rx = 0;
    int16_t ry = 0;
};

struct CoreMetaInfo {
    bool coreLoaded = false;
    bool gameLoaded = false;
    std::string coreName;
    std::string coreVersion;
    std::string validExtensions;
    double fps = 60.0;
    double sampleRate = 44100.0;
    unsigned baseWidth = 320;
    unsigned baseHeight = 240;
    size_t serializeSize = 0;
    std::string lastError;
};

class LibretroHost {
public:
    static LibretroHost &instance();

    bool loadCore(const std::string &soPath,
                  const std::string &systemDir,
                  const std::string &saveDir,
                  void *javaVm,
                  std::string &outError);
    bool loadGame(const std::string &romPath,
                  const std::string &systemDir,
                  const std::string &saveDir,
                  std::string &outError);
    void unload();

    void setSurface(ANativeWindow *window);
    void clearSurface();

    void setVideoFilter(int filterMode);
    void setAspectMode(int aspectMode);

    void setInput(int port, uint32_t buttonMask, int16_t lx, int16_t ly, int16_t rx, int16_t ry);
    void setPointer(bool pressed, float normX, float normY);
    bool stepFrame();
    void resetCore();

    size_t drainAudio(int16_t *dst, size_t maxSamples);
    std::vector<uint8_t> serializeState();
    bool unserializeState(const uint8_t *data, size_t len);

    void resetCheats();
    void setCheat(unsigned index, bool enabled, const std::string &code);

    CoreMetaInfo getMeta();
    std::string getLastCoreMessage();

private:
    LibretroHost() = default;
    ~LibretroHost();

    void unloadLocked();
    void loadSaveRamLocked();
    void persistSaveRamLocked(bool force);
    void blitFrameToSurfaceLocked();

    // Hardware EGL / GLES3 helpers (invoked from emu/unload thread)
    void ensureHwContextReadyLocked();
    void ensureHwFboSizeLocked(unsigned targetW, unsigned targetH);
    void blitHwFrameLocked(unsigned width, unsigned height, bool fromSoftwareBuffer);
    void destroyHwContextLocked();

    static uintptr_t cbHwGetFramebuffer();
    static retro_proc_address_t cbHwGetProcAddress(const char *sym);

    // Libretro callbacks
    static bool cbEnvironment(unsigned cmd, void *data);
    static void cbVideoRefresh(const void *data, unsigned width, unsigned height, size_t pitch);
    static void cbAudioSample(int16_t left, int16_t right);
    static size_t cbAudioSampleBatch(const int16_t *data, size_t frames);
    static void cbInputPoll();
    static int16_t cbInputState(unsigned port, unsigned device, unsigned index, unsigned id);
    static void cbCoreLog(enum retro_log_level level, const char *fmt, ...);

    bool handleEnvironment(unsigned cmd, void *data);
    void handleVideoRefresh(const void *data, unsigned width, unsigned height, size_t pitch);
    void handleAudioBatch(const int16_t *data, size_t frames);
    int16_t handleInputState(unsigned port, unsigned device, unsigned index, unsigned id);
    void recordCoreMessage(const std::string &msg);

    std::mutex hostMutex_;
    std::mutex envMutex_;
    std::mutex inputMutex_;
    std::mutex audioMutex_;
    std::mutex surfaceMutex_;

    void *dlHandle_ = nullptr;
    ANativeWindow *window_ = nullptr;

    // Resolved libretro functions
    PFN_retro_set_environment fnSetEnv_ = nullptr;
    PFN_retro_set_video_refresh fnSetVideo_ = nullptr;
    PFN_retro_set_audio_sample fnSetAudio_ = nullptr;
    PFN_retro_set_audio_sample_batch fnSetAudioBatch_ = nullptr;
    PFN_retro_set_input_poll fnSetInputPoll_ = nullptr;
    PFN_retro_set_input_state fnSetInputState_ = nullptr;
    PFN_retro_init fnInit_ = nullptr;
    PFN_retro_deinit fnDeinit_ = nullptr;
    PFN_retro_api_version fnApiVersion_ = nullptr;
    PFN_retro_get_system_info fnGetSysInfo_ = nullptr;
    PFN_retro_get_system_av_info fnGetAvInfo_ = nullptr;
    PFN_retro_set_controller_port_device fnSetControllerPort_ = nullptr;
    PFN_retro_reset fnReset_ = nullptr;
    PFN_retro_run fnRun_ = nullptr;
    PFN_retro_serialize_size fnSerializeSize_ = nullptr;
    PFN_retro_serialize fnSerialize_ = nullptr;
    PFN_retro_unserialize fnUnserialize_ = nullptr;
    PFN_retro_cheat_reset fnCheatReset_ = nullptr;
    PFN_retro_cheat_set fnCheatSet_ = nullptr;
    PFN_retro_load_game fnLoadGame_ = nullptr;
    PFN_retro_unload_game fnUnloadGame_ = nullptr;
    PFN_retro_get_memory_data fnGetMemoryData_ = nullptr;
    PFN_retro_get_memory_size fnGetMemorySize_ = nullptr;

    bool coreInitialized_ = false;
    bool gameLoaded_ = false;
    bool supportNoGame_ = false;
    bool needFullpath_ = false;
    enum retro_pixel_format pixelFormat_ = RETRO_PIXEL_FORMAT_0RGB1555;

    std::string systemDir_;
    std::string saveDir_;
    std::string currentCorePath_;
    std::string coreName_;
    std::string coreVersion_;
    std::string validExtensions_;
    std::string lastError_;
    std::string saveRamPath_;
    uint64_t saveRamHash_ = 0;
    unsigned saveRamFrameCounter_ = 0;

    double fps_ = 60.0;
    double sampleRate_ = 44100.0;
    unsigned baseWidth_ = 320;
    unsigned baseHeight_ = 240;
    unsigned maxWidth_ = 640;
    unsigned maxHeight_ = 480;
    float aspectRatio_ = 4.0f / 3.0f;

    int videoFilterMode_ = 0; // 0=SHARP, 1=BILINEAR, 2=CRT_SCANLINES, 3=LCD_GRID
    int aspectMode_ = 0;      // 0=FIT, 1=STRETCH, 2=INTEGER

    // Hardware Render (EGL / GLES3)
    bool hwRenderEnabled_ = false;
    bool hwSharedContext_ = false;
    struct retro_hw_render_callback hwCallback_{};
    EGLDisplay eglDisplay_ = EGL_NO_DISPLAY;
    EGLConfig eglConfig_ = nullptr;
    EGLContext eglContext_ = EGL_NO_CONTEXT;
    EGLSurface eglSurface_ = EGL_NO_SURFACE;
    uint64_t surfaceGeneration_ = 0;
    uint64_t activeHwSurfaceGen_ = 0;
    bool hwContextInitialized_ = false;
    GLuint hwFbo_ = 0;
    GLuint hwFboTex_ = 0;
    GLuint hwDepthStencil_ = 0;
    GLuint hwSwTex_ = 0;
    unsigned hwFboW_ = 0;
    unsigned hwFboH_ = 0;
    GLuint hwBlitProgram_ = 0;
    GLuint hwVao_ = 0;
    GLuint hwVbo_ = 0;

    std::unordered_map<std::string, std::string> coreVars_;
    std::unordered_set<unsigned> loggedUnhandledCmds_;
    std::string lastCoreMessage_;

    std::vector<uint8_t> romData_;
    std::vector<uint32_t> rgbaFrame_;
    unsigned frameWidth_ = 0;
    unsigned frameHeight_ = 0;

    PortInputState ports_[4]{};
    bool pointerPressed_ = false;
    int16_t pointerX_ = 0;
    int16_t pointerY_ = 0;
    int lastWinW_ = 0;
    int lastWinH_ = 0;
    int lastDstX_ = 0;
    int lastDstY_ = 0;
    int lastDstW_ = 0;
    int lastDstH_ = 0;
    std::deque<int16_t> audioRing_;
    static constexpr size_t kMaxAudioSamples = 65536;
};

#endif
