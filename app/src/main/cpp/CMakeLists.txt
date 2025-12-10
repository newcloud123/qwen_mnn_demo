cmake_minimum_required(VERSION 3.10.2)

project("mnndeepseek")

set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS} -std=c++14 -fexceptions -frtti -O2")

set(MNN_ROOT_DIR ${CMAKE_SOURCE_DIR}/../mnn)

# 其实上就是将 native-lib.cpp 打包成 libmnndeepseek.so
add_library(mnndeepseek SHARED
        native-lib.cpp)

find_library(log-lib log)
find_library(android-lib android)


# 可以使用MNN中的头文件 ｜ 来调用 MNN的代码
include_directories(${MNN_ROOT_DIR}/include)

add_library(libMNN SHARED IMPORTED)
set_target_properties(libMNN PROPERTIES
        IMPORTED_LOCATION ${MNN_ROOT_DIR}/libs/arm64-v8a/libMNN.so)

add_library(libMNN_CL SHARED IMPORTED)
set_target_properties(libMNN_CL PROPERTIES
        IMPORTED_LOCATION ${MNN_ROOT_DIR}/libs/arm64-v8a/libMNN_CL.so)

add_library(libMNN_Express SHARED IMPORTED)
set_target_properties(libMNN_Express PROPERTIES
        IMPORTED_LOCATION ${MNN_ROOT_DIR}/libs/arm64-v8a/libMNN_Express.so)

add_library(libllm SHARED IMPORTED)
set_target_properties(libllm PROPERTIES
        IMPORTED_LOCATION ${MNN_ROOT_DIR}/libs/arm64-v8a/libllm.so)

target_link_libraries(mnndeepseek
        libllm
        libMNN_Express
        libMNN_CL
        libMNN
        libMNN_Vulkan   # <-- 新加的
        libMNNOpenCV
        ${log-lib}
        ${android-lib})
add_library(libMNN_Vulkan SHARED IMPORTED)
set_target_properties(libMNN_Vulkan PROPERTIES
        IMPORTED_LOCATION ${MNN_ROOT_DIR}/libs/arm64-v8a/libMNN_Vulkan.so)
add_library(libMNNOpenCV SHARED IMPORTED)
set_target_properties(libMNNOpenCV PROPERTIES
        IMPORTED_LOCATION ${MNN_ROOT_DIR}/libs/arm64-v8a/libMNNOpenCV.so)
