cmake_minimum_required(VERSION 3.22.1)
project(commonime LANGUAGES CXX)
add_library(commonime SHARED
    core/KanaKanjiConverter.cpp core/ConversionSession.cpp
    core/CandidateLearning.cpp core/RomajiComposer.cpp
    core/TransformerReranker.cpp bridge.cpp)
target_compile_features(commonime PRIVATE cxx_std_20)
target_compile_options(commonime PRIVATE -O2 -Wall -Wextra)
target_link_options(commonime PRIVATE -Wl,-z,max-page-size=16384)
target_link_libraries(commonime android log)
