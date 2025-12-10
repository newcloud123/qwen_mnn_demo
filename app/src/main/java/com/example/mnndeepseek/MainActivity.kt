package com.example.mnndeepseek

import android.os.Bundle                                    // 保存/恢复 Activity 状态 的“快递袋”
import android.util.Log                                     // 输出 logcat 日志 的官方工具类
import android.widget.*                                     // 所有基础 UI 控件 都在这包下
import androidx.appcompat.app.AppCompatActivity             // Kotlin 协程 全套 API
import kotlinx.coroutines.*
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvResponse: TextView
    private lateinit var etInput: EditText
    private lateinit var btnLoadModel: Button
    private lateinit var btnSend: Button
    private lateinit var btnClear: Button
    private lateinit var btnCleanup: Button

    private var modelLoaded = false

    // 读取由 native-lib.cpp 构建的 so 库
    companion object {
        init {
            System.loadLibrary("mnndeepseek")
        }
    }

    private external fun testJNI(): String
    private external fun loadQwenModel(modelDir: String): Boolean
    private external fun generateResponse(input: String): String
    private external fun cleanupModel()

    // 把界面画出来 → 绑控件 → 挂事件 → 自检 JNI
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 把 res/layout/activity_main.xml 解析成 View 树并塞进窗口；后面才能 findViewById 拿到控件
        setContentView(R.layout.activity_main)

        initViews()
        setupClickListeners()
        testJNIConnection()
    }

    private fun initViews() {
        tvStatus = findViewById(R.id.tv_status)
        tvResponse = findViewById(R.id.tv_response)
        etInput = findViewById(R.id.et_input)
        btnLoadModel = findViewById(R.id.btn_load_model)
        btnSend = findViewById(R.id.btn_send)
        btnClear = findViewById(R.id.btn_clear)
        btnCleanup = findViewById(R.id.btn_cleanup)

        tvStatus.text = "准备初始化模型..."
        etInput.setText("你好，请介绍一下你自己")
        btnLoadModel.isEnabled = true
        btnSend.isEnabled = false
    }

    private fun setupClickListeners() {
        btnLoadModel.setOnClickListener {
            loadModel()
        }

        btnSend.setOnClickListener {
            generateResponse()
        }

        btnClear.setOnClickListener {
            tvResponse.text = ""
            etInput.setText("")
        }

        btnClear.setOnClickListener {
            cleanupModelResources()
        }
    }

    private fun testJNIConnection() {
        try {
            val result = testJNI()
            tvStatus.text = "JNI测试: $result"
            Log.d("MainActivity", result)
        } catch (e: Exception) {
            tvStatus.text = "JNI测试失败: ${e.message}"
            Log.e("MainActivity", "JNI测试失败", e)
        }
    }

    private fun loadModel() {
        if (modelLoaded) {
            updateStatus("模型已加载")
            return
        }

        GlobalScope.launch(Dispatchers.Main) {
            btnLoadModel.isEnabled = false
            updateStatus("开始加载模型...")

            try {
                // 复制模型文件
                updateStatus("复制模型文件中...")
                copyModelFromAssetsAsync()

                // 加载模型
                updateStatus("初始化模型...")
                val modelDir = File(filesDir, "qwen3_model").absolutePath
                val success = withContext(Dispatchers.IO) {
                    loadQwenModel(modelDir)
                }

                if (success) {
                    modelLoaded = true
                    updateStatus("✅ 模型加载成功")
                    btnLoadModel.text = "模型已加载"
                    btnSend.isEnabled = true
                } else {
                    updateStatus("❌ 模型加载失败")
                    btnLoadModel.isEnabled = true
                }
            } catch (e: Exception) {
                updateStatus("❌ 加载失败: ${e.message}")
                Log.e("ModelLoad", "加载模型失败", e)
                btnLoadModel.isEnabled = true
            }
        }
    }

    private suspend fun copyModelFromAssetsAsync() = withContext(Dispatchers.IO) {
        val modelFiles = arrayOf(
            "llm.mnn",
            "llm.mnn.weight",
            "llm.mnn.json",
            "llm_config.json",
            "tokenizer.txt"
        )

        // 首先检查所有文件是否存在
        modelFiles.forEach { fileName ->
            try {
                assets.open("qwen3_model/$fileName").close()
                Log.d("FileCheck", "✅ 文件存在: qwen3_model/$fileName")
            } catch (e: Exception) {
                Log.e("FileCheck", "❌ 文件不存在: qwen3_model/$fileName", e)
                throw Exception("assets中找不到文件: qwen3_model/$fileName")
            }
        }

        val modelDir = File(filesDir, "qwen3_model")
        if (!modelDir.exists()) {
            modelDir.mkdirs()
        }

        modelFiles.forEach { fileName ->
            try {
                // ✅ 关键修复：添加 qwen3_model/ 子目录路径
                val inputStream = assets.open("qwen3_model/$fileName")
                val outputFile = File(modelDir, fileName)

                FileOutputStream(outputFile).use { output ->
                    inputStream.copyTo(output)
                }

                Log.d("ModelCopy", "✅ 复制成功: $fileName (${outputFile.length()} bytes)")
            } catch (e: Exception) {
                Log.e("ModelCopy", "❌ 复制文件失败: qwen3_model/$fileName", e)
                throw Exception("复制文件失败: qwen3_model/$fileName", e)
            }
        }
    }

    private fun generateResponse() {
        if (!modelLoaded) {
            updateStatus("请先加载模型")
            return
        }

        val inputText = etInput.text.toString().trim()
        if (inputText.isEmpty()) {
            updateStatus("请输入问题")
            return
        }

        GlobalScope.launch(Dispatchers.Main) {
            btnSend.isEnabled = false
            updateStatus("生成响应中...")

            try {
                val response = withContext(Dispatchers.IO) {
                    generateResponse(inputText)
                }

                tvResponse.text = "Qwen3回复: $response"
                updateStatus("✅ 响应生成完成")
            } catch (e: Exception) {
                updateStatus("❌ 生成响应失败")
                tvResponse.text = "错误: ${e.message}"
                Log.e("Response", "生成响应失败", e)
            } finally {
                btnSend.isEnabled = true
            }
        }
    }

    private fun cleanupModelResources() {
        GlobalScope.launch(Dispatchers.Main) {
            withContext(Dispatchers.IO) {
                cleanupModel()
            }
            modelLoaded = false
            btnLoadModel.text = "加载模型"
            btnLoadModel.isEnabled = true
            btnSend.isEnabled = false
            updateStatus("模型资源已清理")
        }
    }

    // 更新状态
    private fun updateStatus(message: String) {
        tvStatus.text = message
        Log.d("Status", message)
    }

    // 摧毁模型
    override fun onDestroy() {
        super.onDestroy()
        if (modelLoaded) {
            cleanupModelResources()
        }
    }
}