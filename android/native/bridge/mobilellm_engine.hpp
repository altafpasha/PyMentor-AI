#pragma once

#include <string>
#include <atomic>
#include <functional>
#include <vector>

enum class EngineBackend {
    CPU_NEON,
    VULKAN
};

struct EngineConfig {
    int cpuThreads = 4;
    int contextLength = 2048;
    EngineBackend backend = EngineBackend::CPU_NEON;
};

struct GenerationParams {
    int maxTokens = 512;
    float temperature = 0.7f;
    float topP = 0.9f;
};

struct NativeMetrics {
    double loadDurationMs = 0.0;
    double timeToFirstTokenMs = 0.0;
    double tokensPerSecond = 0.0;
    int totalGeneratedTokens = 0;
};

using TokenCallback = std::function<void(const std::string& token, bool isFinished)>;

class MobileLlmEngine {
public:
    static MobileLlmEngine& instance();

    bool initialize(const EngineConfig& config);
    bool loadModel(const std::string& modelPath, int contextLength);
    void unloadModel();

    bool generate(
        const std::string& prompt,
        const GenerationParams& params,
        TokenCallback callback
    );

    void requestStop();
    bool isGenerating() const;
    NativeMetrics getMetrics() const;

private:
    MobileLlmEngine() = default;
    ~MobileLlmEngine();

    std::atomic<bool> initialized_{false};
    std::atomic<bool> modelLoaded_{false};
    std::atomic<bool> isGenerating_{false};
    std::atomic<bool> stopRequested_{false};

    EngineConfig config_;
    std::string currentModelPath_;
    NativeMetrics lastMetrics_;
};
