cmake_minimum_required(VERSION 3.22.1)
project(nasaki_graphics_probe LANGUAGES CXX)

add_library(nasaki_graphics_probe SHARED graphics_probe.cpp)
target_compile_features(nasaki_graphics_probe PRIVATE cxx_std_17)

find_library(vulkan-lib vulkan REQUIRED)
find_library(log-lib log REQUIRED)

target_link_libraries(nasaki_graphics_probe PRIVATE ${vulkan-lib} ${log-lib})
