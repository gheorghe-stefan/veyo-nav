cmake_minimum_required(VERSION 3.22.1)

project(veyo_native_core LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

add_library(
    veyo_native_core
    SHARED
    veyo_native_bridge.cpp
)

target_compile_options(veyo_native_core PRIVATE -Wall -Wextra)
target_link_options(veyo_native_core PRIVATE "-Wl,-z,max-page-size=16384")
