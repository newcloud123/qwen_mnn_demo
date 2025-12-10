#include <jni.h>                // 定义这个代码 可以用Java调用到C
#include <string>
#include <memory>               // unique_ptr 智能指针，自动释放对象
#include <android/log.h>
#include <chrono>               // 时间工具箱
#include <thread>
#include <sstream>
#include <fstream>

// MNN头文件
// 一般来说 include的文件在 /MNN-master/include 文件夹中
// 但是 llm.hpp 是在 transformer/llm/engine/include/llm/llm.hpp
#include "MNN/llm.hpp"


// 定义 longcat 中打印的项目名称 ｜ 函数
#define LOG_TAG "Qwen3JNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// 全局LLM实例
static std::unique_ptr<MNN::Transformer::Llm> g_llm = nullptr;

// 多线程 ｜ 同时读写时候的锁
static std::atomic<bool> g_model_loaded{false};


// 告诉 C++ 编译器：下面所有 JNI 函数按 C 风格导出，否则函数名会被 C++ 编译器“粉碎”，Java 端找不到
#ifdef __cplusplus
extern "C" {
#endif

JNIEXPORT jboolean JNICALL
Java_com_example_mnndeepseek_MainActivity_loadQwenModel(
        JNIEnv* env,                // 操作 Java 对象的“万能扳手” 本质上可以认为为运行时候的上下文
        jobject thiz,    // 对应 Java 侧的 this 引用 其实传的就是 MainActivity 对象
        jstring model_dir) {

    const char* dir_path = env->GetStringUTFChars(model_dir, nullptr);
    std::string model_path = std::string(dir_path) + "/llm.mnn";

    LOGI("=== 开始加载Qwen3模型 ===");
    LOGI("模型目录: %s", dir_path);

    try {
        // 检查模型文件
        FILE* file = fopen(model_path.c_str(), "rb");
        if (!file) {
            LOGE("模型文件不存在: %s", model_path.c_str());
            env->ReleaseStringUTFChars(model_dir, dir_path);
            return JNI_FALSE;
        }
        fclose(file);

        // 创建LLM实例
        LOGI("创建LLM实例...");
        // 可以理解为 读取模型结构 初始化模型结构
        g_llm.reset(MNN::Transformer::Llm::createLLM(model_path.c_str()));

        if (!g_llm) {
            LOGE("LLM实例创建失败");
            env->ReleaseStringUTFChars(model_dir, dir_path);
            return JNI_FALSE;
        }

        LOGI("✅ LLM实例创建成功");

        // 加载模型
        LOGI("开始加载模型...");
        g_llm->load();

        g_model_loaded = true;
        LOGI("✅ 模型加载成功");

        env->ReleaseStringUTFChars(model_dir, dir_path);
        return JNI_TRUE;

    } catch (const std::exception& e) {
        LOGE("加载模型异常: %s", e.what());
        env->ReleaseStringUTFChars(model_dir, dir_path);
        return JNI_FALSE;
    }
}

JNIEXPORT jstring JNICALL
Java_com_example_mnndeepseek_MainActivity_generateResponse(
        JNIEnv* env,
        jobject thiz,
        jstring input_text) {

    if (!g_model_loaded || !g_llm) {
        LOGE("模型未加载");
        return env->NewStringUTF("错误：模型未加载");
    }

    const char* input = env->GetStringUTFChars(input_text, nullptr);

    LOGI("收到输入: %s", input);

    try {
        std::stringstream response_stream;
        // 直接调用 response 方法来生成文本
        g_llm->response(input, &response_stream, "<eop>");

        std::string response = response_stream.str();
        LOGI("响应生成完成");

        env->ReleaseStringUTFChars(input_text, input);

        // 输出模型内容
        return env->NewStringUTF(response.c_str());

    } catch (const std::exception& e) {
        LOGE("生成响应异常: %s", e.what());
        env->ReleaseStringUTFChars(input_text, input);
        return env->NewStringUTF("错误：生成响应失败");
    }
}

JNIEXPORT void JNICALL
Java_com_example_mnndeepseek_MainActivity_cleanupModel(
        JNIEnv* env,
        jobject thiz) {

    LOGI("清理资源...");

    if (g_llm) {
        g_llm.reset();
    }

    g_model_loaded = false;
    LOGI("✅ 资源清理完成");
}

JNIEXPORT jstring JNICALL
Java_com_example_mnndeepseek_MainActivity_testJNI(
        JNIEnv* env,
        jobject thiz) {

    return env->NewStringUTF("JNI连接正常");
}

#ifdef __cplusplus
}
#endif