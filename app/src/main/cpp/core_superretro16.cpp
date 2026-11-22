#include "libretro.h"

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstring>

namespace {

constexpr int kWidth = 320;
constexpr int kHeight = 240;
constexpr int kSampleRate = 44100;
constexpr int kSamplesPerFrame = kSampleRate / 60; // 735 stereo frames

retro_environment_t gEnv = nullptr;
retro_video_refresh_t gVideo = nullptr;
retro_audio_sample_t gAudio = nullptr;
retro_audio_sample_batch_t gAudioBatch = nullptr;
retro_input_poll_t gInputPoll = nullptr;
retro_input_state_t gInputState = nullptr;
uint8_t gSaveRam[64]{};

uint32_t gFramebuffer[kWidth * kHeight];
int16_t gAudioBuf[kSamplesPerFrame * 2];

struct Bullet {
    int32_t x, y, vx, vy;
    uint8_t active;
    uint8_t owner; // 0=P1, 1=P2, 2=Enemy
};

struct Enemy {
    int32_t x, y, vx, vy;
    uint8_t active;
    uint8_t kind;
    uint8_t hp;
    uint8_t hitFlash;
};

struct Particle {
    int32_t x, y, vx, vy;
    uint8_t life;
    uint32_t color;
};

struct Star {
    int32_t x, y;
    uint8_t speed;
};

// 100% POD deterministic GameState for savestates & Rollback Netplay
struct GameState {
    uint32_t frame;
    uint32_t rng;

    int32_t p1x, p1y;
    uint32_t p1Score;
    uint16_t p1Lives;
    uint16_t p1Invuln;
    uint16_t p1Cooldown;

    int32_t p2x, p2y;
    uint8_t p2Joined;
    uint32_t p2Score;
    uint16_t p2Lives;
    uint16_t p2Invuln;
    uint16_t p2Cooldown;

    uint16_t wave;
    uint16_t spawnTimer;
    uint8_t paused;
    uint8_t gameOver;

    // Active cheat flags (controlled via retro_cheat_set)
    uint8_t cheatLives99;
    uint8_t cheatGodShield;
    uint8_t cheatRapidFire;
    uint8_t cheatScore10x;
    uint8_t cheatSlowMo;

    // Deterministic audio oscillators
    uint32_t laserSoundFrames;
    uint32_t hitSoundFrames;
    uint32_t phaseLaser;
    uint32_t phaseBass;

    Star stars[48];
    Bullet bullets[48];
    Enemy enemies[20];
    Particle particles[48];
};

GameState gState{};

inline uint32_t nextRng() {
    uint32_t x = gState.rng ? gState.rng : 0xA5F13917u;
    x ^= x << 13;
    x ^= x >> 17;
    x ^= x << 5;
    gState.rng = x;
    return x;
}

// Compact 5x7 uppercase bitmap glyphs for crisp HUD rendering
const uint8_t *glyphFor(char c) {
    static const uint8_t kSpace[7] = {0,0,0,0,0,0,0};
    static const uint8_t kColon[7] = {0x00,0x04,0x04,0x00,0x04,0x04,0x00};
    static const uint8_t kDash[7]  = {0x00,0x00,0x00,0x1F,0x00,0x00,0x00};
    static const uint8_t kSlash[7] = {0x01,0x02,0x04,0x04,0x08,0x10,0x00};
    static const uint8_t kDigits[10][7] = {
        {0x0E,0x11,0x13,0x15,0x19,0x11,0x0E}, // 0
        {0x04,0x0C,0x04,0x04,0x04,0x04,0x0E}, // 1
        {0x0E,0x11,0x01,0x06,0x08,0x10,0x1F}, // 2
        {0x1F,0x02,0x04,0x06,0x01,0x11,0x0E}, // 3
        {0x02,0x06,0x0A,0x12,0x1F,0x02,0x02}, // 4
        {0x1F,0x10,0x1E,0x01,0x01,0x11,0x0E}, // 5
        {0x06,0x08,0x10,0x1E,0x11,0x11,0x0E}, // 6
        {0x1F,0x01,0x02,0x04,0x08,0x08,0x08}, // 7
        {0x0E,0x11,0x11,0x0E,0x11,0x11,0x0E}, // 8
        {0x0E,0x11,0x11,0x0F,0x01,0x02,0x0C}  // 9
    };
    static const uint8_t kLetters[26][7] = {
        {0x0E,0x11,0x11,0x1F,0x11,0x11,0x11}, // A
        {0x1E,0x11,0x11,0x1E,0x11,0x11,0x1E}, // B
        {0x0E,0x11,0x10,0x10,0x10,0x11,0x0E}, // C
        {0x1E,0x11,0x11,0x11,0x11,0x11,0x1E}, // D
        {0x1F,0x10,0x10,0x1E,0x10,0x10,0x1F}, // E
        {0x1F,0x10,0x10,0x1E,0x10,0x10,0x10}, // F
        {0x0E,0x11,0x10,0x17,0x11,0x11,0x0F}, // G
        {0x11,0x11,0x11,0x1F,0x11,0x11,0x11}, // H
        {0x0E,0x04,0x04,0x04,0x04,0x04,0x0E}, // I
        {0x07,0x02,0x02,0x02,0x12,0x12,0x0C}, // J
        {0x11,0x12,0x14,0x18,0x14,0x12,0x11}, // K
        {0x10,0x10,0x10,0x10,0x10,0x10,0x1F}, // L
        {0x11,0x1B,0x15,0x15,0x11,0x11,0x11}, // M
        {0x11,0x19,0x15,0x13,0x11,0x11,0x11}, // N
        {0x0E,0x11,0x11,0x11,0x11,0x11,0x0E}, // O
        {0x1E,0x11,0x11,0x1E,0x10,0x10,0x10}, // P
        {0x0E,0x11,0x11,0x11,0x15,0x12,0x0D}, // Q
        {0x1E,0x11,0x11,0x1E,0x14,0x12,0x11}, // R
        {0x0F,0x10,0x10,0x0E,0x01,0x01,0x1E}, // S
        {0x1F,0x04,0x04,0x04,0x04,0x04,0x04}, // T
        {0x11,0x11,0x11,0x11,0x11,0x11,0x0E}, // U
        {0x11,0x11,0x11,0x11,0x11,0x0A,0x04}, // V
        {0x11,0x11,0x11,0x15,0x15,0x1B,0x11}, // W
        {0x11,0x11,0x0A,0x04,0x0A,0x11,0x11}, // X
        {0x11,0x11,0x0A,0x04,0x04,0x04,0x04}, // Y
        {0x1F,0x01,0x02,0x04,0x08,0x10,0x1F}  // Z
    };
    if (c >= '0' && c <= '9') return kDigits[c - '0'];
    if (c >= 'A' && c <= 'Z') return kLetters[c - 'A'];
    if (c >= 'a' && c <= 'z') return kLetters[c - 'a'];
    if (c == ':') return kColon;
    if (c == '-') return kDash;
    if (c == '/') return kSlash;
    return kSpace;
}

inline void putPx(int x, int y, uint32_t color) {
    if (x < 0 || x >= kWidth || y < 0 || y >= kHeight) return;
    gFramebuffer[y * kWidth + x] = color;
}

void drawRect(int x, int y, int w, int h, uint32_t color) {
    int x0 = std::max(0, x);
    int y0 = std::max(0, y);
    int x1 = std::min(kWidth, x + w);
    int y1 = std::min(kHeight, y + h);
    for (int py = y0; py < y1; ++py) {
        uint32_t *row = gFramebuffer + py * kWidth;
        for (int px = x0; px < x1; ++px) {
            row[px] = color;
        }
    }
}

void drawText(int x, int y, const char *txt, uint32_t color) {
    int cx = x;
    while (*txt) {
        const uint8_t *g = glyphFor(*txt);
        for (int row = 0; row < 7; ++row) {
            uint8_t bits = g[row];
            for (int col = 0; col < 5; ++col) {
                if (bits & (1u << (4 - col))) {
                    putPx(cx + col, y + row, color);
                }
            }
        }
        cx += 6;
        ++txt;
    }
}

void drawShip(int cx, int cy, uint32_t hull, uint32_t wing, bool shieldAura) {
    if (shieldAura) {
        for (int a = -12; a <= 12; ++a) {
            putPx(cx + a, cy - 11, 0xFFFACC15u);
            putPx(cx + a, cy + 11, 0xFFFACC15u);
            putPx(cx - 12, cy + a / 2, 0xFFFACC15u);
            putPx(cx + 12, cy + a / 2, 0xFFFACC15u);
        }
    }
    // Nose & cockpit
    drawRect(cx - 2, cy - 9, 4, 16, hull);
    drawRect(cx - 1, cy - 11, 2, 4, 0xFFFFFFFFu);
    drawRect(cx - 1, cy - 4, 2, 5, 0xFF38BDF8u);
    // Wings
    drawRect(cx - 8, cy - 1, 16, 5, wing);
    drawRect(cx - 10, cy + 2, 20, 4, hull);
    // Thruster flame
    if ((gState.frame & 2u) == 0u) {
        drawRect(cx - 2, cy + 7, 4, 4, 0xFFFB923Cu);
    } else {
        drawRect(cx - 1, cy + 7, 2, 3, 0xFFFDE047u);
    }
}

void spawnParticles(int x, int y, uint32_t color, int count) {
    for (int i = 0; i < count; ++i) {
        for (auto &pt : gState.particles) {
            if (pt.life == 0) {
                pt.x = x;
                pt.y = y;
                pt.vx = static_cast<int32_t>(nextRng() % 5) - 2;
                pt.vy = static_cast<int32_t>(nextRng() % 5) - 2;
                pt.life = 14 + static_cast<uint8_t>(nextRng() % 12);
                pt.color = color;
                break;
            }
        }
    }
}

void firePlayerBullet(int x, int y, int vx, int vy, uint8_t owner) {
    for (auto &b : gState.bullets) {
        if (!b.active) {
            b.active = 1;
            b.owner = owner;
            b.x = x;
            b.y = y;
            b.vx = vx;
            b.vy = vy;
            return;
        }
    }
}

void initGameState() {
    uint8_t cLives = gState.cheatLives99;
    uint8_t cGod = gState.cheatGodShield;
    uint8_t cRapid = gState.cheatRapidFire;
    uint8_t cScore = gState.cheatScore10x;
    uint8_t cSlow = gState.cheatSlowMo;

    std::memset(&gState, 0, sizeof(gState));
    gState.rng = 0x16B1A57Fu;
    gState.p1x = kWidth / 2;
    gState.p1y = kHeight - 34;
    gState.p1Lives = cLives ? 99 : 3;
    gState.p2x = kWidth / 2 + 44;
    gState.p2y = kHeight - 34;
    gState.p2Lives = cLives ? 99 : 3;
    gState.wave = 1;

    gState.cheatLives99 = cLives;
    gState.cheatGodShield = cGod;
    gState.cheatRapidFire = cRapid;
    gState.cheatScore10x = cScore;
    gState.cheatSlowMo = cSlow;

    for (int i = 0; i < 48; ++i) {
        gState.stars[i].x = static_cast<int32_t>(nextRng() % kWidth);
        gState.stars[i].y = static_cast<int32_t>(nextRng() % kHeight);
        gState.stars[i].speed = static_cast<uint8_t>(1 + (i % 3));
    }
}

uint32_t readPortMask(unsigned port) {
    if (!gInputState) return 0;
    uint32_t mask = 0;
    for (unsigned i = 0; i < 16; ++i) {
        if (gInputState(port, RETRO_DEVICE_JOYPAD, 0, i)) {
            mask |= (1u << i);
        }
    }
    return mask;
}

void stepPlayer(int port, uint32_t mask, int32_t &px, int32_t &py,
                uint16_t &cooldown, uint16_t &invuln, uint16_t &lives) {
    if (lives == 0) return;
    int speed = 3;
    if (mask & (1u << RETRO_DEVICE_ID_JOYPAD_LEFT)) px -= speed;
    if (mask & (1u << RETRO_DEVICE_ID_JOYPAD_RIGHT)) px += speed;
    if (mask & (1u << RETRO_DEVICE_ID_JOYPAD_UP)) py -= speed;
    if (mask & (1u << RETRO_DEVICE_ID_JOYPAD_DOWN)) py += speed;

    px = std::clamp(px, 14, kWidth - 14);
    py = std::clamp(py, 26, kHeight - 16);

    if (invuln > 0) --invuln;
    if (cooldown > 0) --cooldown;

    bool firePressed = (mask & ((1u << RETRO_DEVICE_ID_JOYPAD_B) |
                                (1u << RETRO_DEVICE_ID_JOYPAD_A) |
                                (1u << RETRO_DEVICE_ID_JOYPAD_Y))) != 0;
    if (firePressed && cooldown == 0) {
        uint8_t owner = static_cast<uint8_t>(port);
        firePlayerBullet(px, py - 12, 0, -6, owner);
        if (gState.cheatRapidFire) {
            firePlayerBullet(px - 6, py - 9, -1, -6, owner);
            firePlayerBullet(px + 6, py - 9, 1, -6, owner);
            cooldown = 5;
        } else {
            cooldown = 11;
        }
        gState.laserSoundFrames = 5;
    }
}

void synthesizeAudio() {
    for (int i = 0; i < kSamplesPerFrame; ++i) {
        int32_t mix = 0;

        // Subtle chiptune bass pulse
        gState.phaseBass += 140;
        int16_t bass = ((gState.phaseBass >> 16) & 1u) ? 550 : -550;
        mix += bass;

        // Laser pew
        if (gState.laserSoundFrames > 0) {
            gState.phaseLaser += 1100 + gState.laserSoundFrames * 220;
            mix += ((gState.phaseLaser >> 16) & 1u) ? 2400 : -2400;
        }

        // Explosion noise
        if (gState.hitSoundFrames > 0) {
            int16_t noise = static_cast<int16_t>((static_cast<int32_t>(nextRng() & 0xFFu) - 128) * 28);
            mix += noise;
        }

        int16_t clamped = static_cast<int16_t>(std::clamp(mix, -28000, 28000));
        gAudioBuf[i * 2] = clamped;
        gAudioBuf[i * 2 + 1] = clamped;
    }
    if (gState.laserSoundFrames > 0) --gState.laserSoundFrames;
    if (gState.hitSoundFrames > 0) --gState.hitSoundFrames;
}

} // namespace

extern "C" {

RETRO_API unsigned retro_api_version(void) {
    return RETRO_API_VERSION;
}

RETRO_API void retro_set_environment(retro_environment_t cb) {
    gEnv = cb;
    bool noGame = true;
    if (gEnv) {
        gEnv(RETRO_ENVIRONMENT_SET_SUPPORT_NO_GAME, &noGame);
    }
}

RETRO_API void retro_set_video_refresh(retro_video_refresh_t cb) { gVideo = cb; }
RETRO_API void retro_set_audio_sample(retro_audio_sample_t cb) { gAudio = cb; }
RETRO_API void retro_set_audio_sample_batch(retro_audio_sample_batch_t cb) { gAudioBatch = cb; }
RETRO_API void retro_set_input_poll(retro_input_poll_t cb) { gInputPoll = cb; }
RETRO_API void retro_set_input_state(retro_input_state_t cb) { gInputState = cb; }

RETRO_API void retro_get_system_info(struct retro_system_info *info) {
    std::memset(info, 0, sizeof(*info));
    info->library_name = "SuperRetro16 Built-in Core";
    info->library_version = "1.0.0-MIT";
    info->valid_extensions = "sr16|sfc|smc";
    info->need_fullpath = false;
    info->block_extract = false;
}

RETRO_API void retro_get_system_av_info(struct retro_system_av_info *info) {
    std::memset(info, 0, sizeof(*info));
    info->geometry.base_width = kWidth;
    info->geometry.base_height = kHeight;
    info->geometry.max_width = kWidth;
    info->geometry.max_height = kHeight;
    info->geometry.aspect_ratio = 4.0f / 3.0f;
    info->timing.fps = 60.0;
    info->timing.sample_rate = static_cast<double>(kSampleRate);
}

RETRO_API void retro_set_controller_port_device(unsigned, unsigned) {}

RETRO_API void retro_init(void) {
    std::memset(gSaveRam, 0, sizeof(gSaveRam));
    initGameState();
}

RETRO_API void retro_deinit(void) {}

RETRO_API bool retro_load_game(const struct retro_game_info *) {
    if (gEnv) {
        enum retro_pixel_format fmt = RETRO_PIXEL_FORMAT_XRGB8888;
        gEnv(RETRO_ENVIRONMENT_SET_PIXEL_FORMAT, &fmt);
    }
    initGameState();
    return true;
}

RETRO_API void retro_unload_game(void) {}

RETRO_API void *retro_get_memory_data(unsigned id) {
    return id == RETRO_MEMORY_SAVE_RAM ? gSaveRam : nullptr;
}

RETRO_API size_t retro_get_memory_size(unsigned id) {
    return id == RETRO_MEMORY_SAVE_RAM ? sizeof(gSaveRam) : 0;
}

RETRO_API void retro_reset(void) {
    initGameState();
}

RETRO_API size_t retro_serialize_size(void) {
    return sizeof(GameState);
}

RETRO_API bool retro_serialize(void *data, size_t size) {
    if (!data || size < sizeof(GameState)) return false;
    std::memcpy(data, &gState, sizeof(GameState));
    return true;
}

RETRO_API bool retro_unserialize(const void *data, size_t size) {
    if (!data || size < sizeof(GameState)) return false;
    std::memcpy(&gState, data, sizeof(GameState));
    return true;
}

RETRO_API void retro_cheat_reset(void) {
    gState.cheatLives99 = 0;
    gState.cheatGodShield = 0;
    gState.cheatRapidFire = 0;
    gState.cheatScore10x = 0;
    gState.cheatSlowMo = 0;
}

RETRO_API void retro_cheat_set(unsigned, bool enabled, const char *code) {
    if (!enabled || !code) return;
    if (std::strstr(code, "SR16-LIVES-99")) {
        gState.cheatLives99 = 1;
        gState.p1Lives = 99;
        gState.p2Lives = 99;
    } else if (std::strstr(code, "SR16-SHIELD-GOD")) {
        gState.cheatGodShield = 1;
    } else if (std::strstr(code, "SR16-RAPID-FIRE")) {
        gState.cheatRapidFire = 1;
    } else if (std::strstr(code, "SR16-SCORE-10X")) {
        gState.cheatScore10x = 1;
    } else if (std::strstr(code, "SR16-SLOW-MO")) {
        gState.cheatSlowMo = 1;
    } else if (std::strstr(code, "SR16-SRAM-MARKER")) {
        gSaveRam[0] = 0x5A;
    }
}

RETRO_API void retro_run(void) {
    if (gInputPoll) gInputPoll();

    uint32_t p1Mask = readPortMask(0);
    uint32_t p2Mask = readPortMask(1);

    if (p2Mask != 0 && !gState.p2Joined) {
        gState.p2Joined = 1;
        gState.p2Lives = gState.cheatLives99 ? 99 : 3;
    }

    if (gState.gameOver && (p1Mask & (1u << RETRO_DEVICE_ID_JOYPAD_START))) {
        initGameState();
    }

    if (!gState.gameOver) {
        ++gState.frame;

        if (gState.cheatLives99) {
            if (gState.p1Lives < 99) gState.p1Lives = 99;
            if (gState.p2Joined && gState.p2Lives < 99) gState.p2Lives = 99;
        }

        // Scroll stars
        for (auto &s : gState.stars) {
            s.y += s.speed;
            if (s.y >= kHeight) {
                s.y = 0;
                s.x = static_cast<int32_t>(nextRng() % kWidth);
            }
        }

        stepPlayer(0, p1Mask, gState.p1x, gState.p1y, gState.p1Cooldown, gState.p1Invuln, gState.p1Lives);
        if (gState.p2Joined) {
            stepPlayer(1, p2Mask, gState.p2x, gState.p2y, gState.p2Cooldown, gState.p2Invuln, gState.p2Lives);
        }

        // Spawn enemy wave
        bool slowTick = !gState.cheatSlowMo || (gState.frame % 2 == 0);
        if (slowTick) {
            if (gState.spawnTimer == 0) {
                for (auto &e : gState.enemies) {
                    if (!e.active) {
                        e.active = 1;
                        e.kind = static_cast<uint8_t>(nextRng() % 3);
                        e.x = 24 + static_cast<int32_t>(nextRng() % (kWidth - 48));
                        e.y = -12;
                        e.vx = (e.kind == 1) ? ((nextRng() % 2) ? 1 : -1) : 0;
                        e.vy = (e.kind == 2) ? 1 : 2;
                        e.hp = (e.kind == 2) ? 3 : 1;
                        e.hitFlash = 0;
                        break;
                    }
                }
                gState.spawnTimer = static_cast<uint16_t>(std::max(14, 38 - static_cast<int>(gState.wave * 2)));
            } else {
                --gState.spawnTimer;
            }
        }

        // Update bullets
        for (auto &b : gState.bullets) {
            if (!b.active) continue;
            if (b.owner == 2 && !slowTick) continue;
            b.x += b.vx;
            b.y += b.vy;
            if (b.x < -8 || b.x > kWidth + 8 || b.y < -8 || b.y > kHeight + 8) {
                b.active = 0;
            }
        }

        // Update enemies & collisions
        for (auto &e : gState.enemies) {
            if (!e.active) continue;
            if (e.hitFlash > 0) --e.hitFlash;

            if (slowTick) {
                e.x += e.vx;
                e.y += e.vy;
                if (e.x < 16 || e.x > kWidth - 16) e.vx = -e.vx;
                if ((nextRng() % 110) == 0) {
                    firePlayerBullet(e.x, e.y + 8, 0, 3, 2);
                }
            }
            if (e.y > kHeight + 14) {
                e.active = 0;
                continue;
            }

            // Player bullets hitting enemy
            for (auto &b : gState.bullets) {
                if (!b.active || b.owner == 2) continue;
                if (std::abs(b.x - e.x) < 11 && std::abs(b.y - e.y) < 10) {
                    b.active = 0;
                    if (e.hp > 1) {
                        --e.hp;
                        e.hitFlash = 4;
                    } else {
                        e.active = 0;
                        uint32_t pts = (e.kind == 2 ? 300u : 100u) * (gState.cheatScore10x ? 10u : 1u);
                        if (b.owner == 0) gState.p1Score += pts;
                        else gState.p2Score += pts;
                        if ((gState.p1Score + gState.p2Score) / 1500 + 1 > gState.wave) {
                            ++gState.wave;
                        }
                        spawnParticles(e.x, e.y, 0xFFF97316u, 10);
                        gState.hitSoundFrames = 6;
                    }
                    break;
                }
            }
            if (!e.active) continue;

            // Enemy colliding with P1
            if (gState.p1Lives > 0 && std::abs(e.x - gState.p1x) < 13 && std::abs(e.y - gState.p1y) < 12) {
                e.active = 0;
                spawnParticles(e.x, e.y, 0xFF38BDF8u, 12);
                if (!gState.cheatGodShield && gState.p1Invuln == 0) {
                    if (!gState.cheatLives99 && gState.p1Lives > 0) --gState.p1Lives;
                    gState.p1Invuln = 75;
                    gState.hitSoundFrames = 9;
                }
            }
        }

        // Enemy bullets hitting P1 / P2
        for (auto &b : gState.bullets) {
            if (!b.active || b.owner != 2) continue;
            if (!gState.cheatGodShield && gState.p1Lives > 0 && gState.p1Invuln == 0 &&
                std::abs(b.x - gState.p1x) < 9 && std::abs(b.y - gState.p1y) < 9) {
                b.active = 0;
                if (!gState.cheatLives99) --gState.p1Lives;
                gState.p1Invuln = 75;
                spawnParticles(gState.p1x, gState.p1y, 0xFFEF4444u, 10);
                gState.hitSoundFrames = 8;
            }
            if (!gState.cheatGodShield && gState.p2Joined && gState.p2Lives > 0 && gState.p2Invuln == 0 &&
                std::abs(b.x - gState.p2x) < 9 && std::abs(b.y - gState.p2y) < 9) {
                b.active = 0;
                if (!gState.cheatLives99) --gState.p2Lives;
                gState.p2Invuln = 75;
                spawnParticles(gState.p2x, gState.p2y, 0xFFFACC15u, 10);
            }
        }

        if (gState.p1Lives == 0 && (!gState.p2Joined || gState.p2Lives == 0)) {
            gState.gameOver = 1;
        }

        // Update particles
        for (auto &pt : gState.particles) {
            if (pt.life == 0) continue;
            pt.x += pt.vx;
            pt.y += pt.vy;
            --pt.life;
        }
    }

    // --- Render Frame ---
    for (int y = 0; y < kHeight; ++y) {
        uint32_t b = static_cast<uint32_t>(18 + (y * 28) / kHeight);
        uint32_t bg = 0xFF0A0816u | (b << 0);
        std::fill_n(gFramebuffer + y * kWidth, kWidth, bg);
    }

    for (const auto &s : gState.stars) {
        uint32_t c = (s.speed == 3) ? 0xFFE2E8F0u : ((s.speed == 2) ? 0xFF94A3B8u : 0xFF475569u);
        putPx(s.x, s.y, c);
    }

    for (const auto &pt : gState.particles) {
        if (pt.life > 0) drawRect(pt.x - 1, pt.y - 1, 2, 2, pt.color);
    }

    for (const auto &b : gState.bullets) {
        if (!b.active) continue;
        uint32_t col = (b.owner == 2) ? 0xFFFB7185u : ((b.owner == 1) ? 0xFFFDE047u : 0xFF38BDF8u);
        drawRect(b.x - 1, b.y - 4, 3, 7, col);
    }

    for (const auto &e : gState.enemies) {
        if (!e.active) continue;
        uint32_t body = e.hitFlash ? 0xFFFFFFFFu
            : (e.kind == 2 ? 0xFFA855F7u : (e.kind == 1 ? 0xFFEC4899u : 0xFFEF4444u));
        drawRect(e.x - 8, e.y - 5, 16, 10, body);
        drawRect(e.x - 4, e.y - 7, 8, 14, body);
        drawRect(e.x - 3, e.y - 2, 6, 4, 0xFFFEF08Au);
    }

    if (gState.p1Lives > 0 && ((gState.p1Invuln / 4) % 2 == 0)) {
        drawShip(gState.p1x, gState.p1y, 0xFF38BDF8u, 0xFF818CF8u, gState.cheatGodShield != 0);
    }
    if (gState.p2Joined && gState.p2Lives > 0 && ((gState.p2Invuln / 4) % 2 == 0)) {
        drawShip(gState.p2x, gState.p2y, 0xFFFACC15u, 0xFFFB923Cu, gState.cheatGodShield != 0);
    }

    // HUD top bar
    drawRect(0, 0, kWidth, 20, 0xFF131126u);
    drawRect(0, 19, kWidth, 1, 0xFF7C3AEDu);

    char hudLeft[48];
    std::snprintf(hudLeft, sizeof(hudLeft), "P1:%06u L:%u", gState.p1Score, gState.p1Lives);
    drawText(6, 6, hudLeft, 0xFF38BDF8u);

    char hudMid[24];
    std::snprintf(hudMid, sizeof(hudMid), "W:%u", gState.wave);
    drawText(142, 6, hudMid, 0xFFE2E8F0u);

    if (gState.p2Joined) {
        char hudP2[32];
        std::snprintf(hudP2, sizeof(hudP2), "P2:%05u L:%u", gState.p2Score, gState.p2Lives);
        drawText(208, 6, hudP2, 0xFFFACC15u);
    } else {
        drawText(198, 6, "STAR BLASTER 16", 0xFFC084FCu);
    }

    if (gState.cheatLives99 || gState.cheatGodShield || gState.cheatRapidFire ||
        gState.cheatScore10x || gState.cheatSlowMo) {
        drawRect(0, kHeight - 13, kWidth, 13, 0xFF1E1B4Bu);
        char cBuf[64] = "CHEATS:";
        if (gState.cheatGodShield) std::strcat(cBuf, " GOD");
        if (gState.cheatRapidFire) std::strcat(cBuf, " RAPID");
        if (gState.cheatLives99) std::strcat(cBuf, " 99UP");
        if (gState.cheatScore10x) std::strcat(cBuf, " 10X");
        if (gState.cheatSlowMo) std::strcat(cBuf, " SLOW");
        drawText(6, kHeight - 10, cBuf, 0xFF4ADE80u);
    }

    if (gState.gameOver) {
        drawRect(68, 92, 184, 52, 0xFF0F172Au);
        drawRect(68, 92, 184, 2, 0xFFEF4444u);
        drawText(118, 104, "GAME OVER", 0xFFEF4444u);
        drawText(90, 122, "PRESS START TO RETRY", 0xFFE2E8F0u);
    }

    if (gVideo) {
        gVideo(gFramebuffer, kWidth, kHeight, kWidth * sizeof(uint32_t));
    }

    synthesizeAudio();
    if (gAudioBatch) {
        gAudioBatch(gAudioBuf, kSamplesPerFrame);
    }
}

} // extern "C"
