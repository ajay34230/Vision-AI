# Host (desktop JVM) build of the image engine for tests/HostImageTest.java. Not used by the Android build.
cmake_minimum_required(VERSION 3.22)
project(host_vision_sd C CXX)
get_filename_component(ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../.." ABSOLUTE)
add_subdirectory("${ROOT}/imagegen/src/main/cpp" vision-sd)
