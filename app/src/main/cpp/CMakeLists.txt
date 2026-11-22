cmake_minimum_required(VERSION 3.22.1)
project(superretro_ultra LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(superretro_host SHARED
    libretro_host.cpp
    jni_bridge.cpp
)

target_link_libraries(superretro_host
    android
    log
    dl
    EGL
    GLESv3
)

add_library(core_superretro16 SHARED
    core_superretro16.cpp
)
