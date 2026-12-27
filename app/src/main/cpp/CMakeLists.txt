cmake_minimum_required(VERSION 3.22.1)
project(xakaai LANGUAGES C CXX)

include(FetchContent)
set(FETCHCONTENT_QUIET OFF)

# Pinned upstream revision so CI builds the same native runtime every time.
FetchContent_Declare(
    llama_cpp
    GIT_REPOSITORY https://github.com/ggml-org/llama.cpp.git
    GIT_TAG b4510
    GIT_SHALLOW TRUE
)

set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_CURL OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(GGML_RPC OFF CACHE BOOL "" FORCE)
set(GGML_VULKAN OFF CACHE BOOL "" FORCE)
set(GGML_CUDA OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)

FetchContent_MakeAvailable(llama_cpp)

add_library(xakaai SHARED native-lib.cpp)
target_include_directories(xakaai PRIVATE ${llama_cpp_SOURCE_DIR}/include)
target_link_libraries(xakaai PRIVATE llama)

find_library(log-lib log)
target_link_libraries(xakaai PRIVATE ${log-lib})
target_compile_features(xakaai PRIVATE cxx_std_17)
