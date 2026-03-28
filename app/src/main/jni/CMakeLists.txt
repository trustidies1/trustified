cmake_minimum_required(VERSION 3.22.1)
project("rvk_native_bridge" CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(rvk_native_bridge SHARED
    rvk_native_bridge.cpp
    process_manager.cpp
    memory_manager.cpp
)

find_library(log-lib log)

target_link_libraries(rvk_native_bridge
    ${log-lib}
)
