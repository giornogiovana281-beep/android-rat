cmake_minimum_required(VERSION 3.22.1)
project("rat")

add_library(rat SHARED native-lib.cpp)
find_library(log-lib log)
target_link_libraries(rat ${log-lib})
