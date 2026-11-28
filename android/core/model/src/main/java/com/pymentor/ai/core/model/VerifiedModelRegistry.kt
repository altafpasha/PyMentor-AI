package com.pymentor.ai.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ModelVerificationStatus {
    VERIFIED,
    UNVERIFIED,
    BROKEN
}

@Serializable
enum class ModelCategory {
    LLM_CHAT,
    REASONING,
    CODING,
    EMBEDDING,
    STT,
    TTS
}

@Serializable
data class VerifiedModelMetadata(
    val id: String,
    val name: String,
    val category: ModelCategory,
    val repository: String,
    val downloadUrl: String,
    val filename: String,
    val fileFormat: String,
    val quantization: String,
    val sizeBytes: Long,
    val sha256: String,
    val architecture: String,
    val compatibility: String,
    val requiredRamBytes: Long,
    val requiredStorageBytes: Long,
    val inferenceEngine: String,
    val version: String,
    val verificationStatus: ModelVerificationStatus
)

/**
 * Centralized, HTTP-verified registry of all supported local LLM models.
 * Every URL, byte size, and SHA-256 hash below has been verified against
 * Hugging Face LFS metadata.
 */
object VerifiedModelRegistry {

    val verifiedLlmEntries: List<VerifiedModelMetadata> = listOf(
        VerifiedModelMetadata(
            id = "smollm2-135m-instruct-q4",
            name = "SmolLM2 135M Instruct",
            category = ModelCategory.LLM_CHAT,
            repository = "bartowski/SmolLM2-135M-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/bartowski/SmolLM2-135M-Instruct-GGUF/resolve/main/SmolLM2-135M-Instruct-Q4_K_M.gguf",
            filename = "SmolLM2-135M-Instruct-Q4_K_M.gguf",
            fileFormat = "GGUF",
            quantization = "Q4_K_M",
            sizeBytes = 105_454_432L,
            sha256 = "2e8040ceae7815abe0dcb3540b9995eaa1fa0d2ca9e797d0a635ae4433c68c2d",
            architecture = "Llama / SmolLM2",
            compatibility = "ARM64 CPU (NEON)",
            requiredRamBytes = 1_500_000_000L,
            requiredStorageBytes = 150_000_000L,
            inferenceEngine = "llama.cpp",
            version = "1.0",
            verificationStatus = ModelVerificationStatus.VERIFIED
        ),
        VerifiedModelMetadata(
            id = "qwen3-0.6b-reasoning-q4",
            name = "Qwen3 0.6B (Reasoning)",
            category = ModelCategory.REASONING,
            repository = "unsloth/Qwen3-0.6B-GGUF",
            downloadUrl = "https://huggingface.co/unsloth/Qwen3-0.6B-GGUF/resolve/main/Qwen3-0.6B-Q4_K_M.gguf",
            filename = "Qwen3-0.6B-Q4_K_M.gguf",
            fileFormat = "GGUF",
            quantization = "Q4_K_M",
            sizeBytes = 396_705_472L,
            sha256 = "ac2d97712095a558e31573f62f466a3f9d93990898b0ec79d7c974c1780d524a",
            architecture = "Qwen3",
            compatibility = "ARM64 CPU / Vulkan",
            requiredRamBytes = 2_500_000_000L,
            requiredStorageBytes = 450_000_000L,
            inferenceEngine = "llama.cpp",
            version = "3.0",
            verificationStatus = ModelVerificationStatus.VERIFIED
        ),
        VerifiedModelMetadata(
            id = "deepseek-r1-distill-1.5b-q4",
            name = "DeepSeek R1 Distill 1.5B",
            category = ModelCategory.REASONING,
            repository = "unsloth/DeepSeek-R1-Distill-Qwen-1.5B-GGUF",
            downloadUrl = "https://huggingface.co/unsloth/DeepSeek-R1-Distill-Qwen-1.5B-GGUF/resolve/main/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
            filename = "DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
            fileFormat = "GGUF",
            quantization = "Q4_K_M",
            sizeBytes = 1_117_321_312L,
            sha256 = "f3bdf9cf31dee4b57ae4e455a1cb0d01b5c2c1b50d72d3112141c195506c2840",
            architecture = "Qwen2 / DeepSeek-R1",
            compatibility = "ARM64 CPU (4.5GB+ RAM)",
            requiredRamBytes = 4_500_000_000L,
            requiredStorageBytes = 1_250_000_000L,
            inferenceEngine = "llama.cpp",
            version = "1.0",
            verificationStatus = ModelVerificationStatus.VERIFIED
        ),
        VerifiedModelMetadata(
            id = "qwen2.5-coder-0.5b-q4",
            name = "Qwen 2.5 Coder 0.5B",
            category = ModelCategory.CODING,
            repository = "Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-0.5b-instruct-q4_k_m.gguf",
            filename = "qwen2.5-coder-0.5b-instruct-q4_k_m.gguf",
            fileFormat = "GGUF",
            quantization = "Q4_K_M",
            sizeBytes = 491_400_064L,
            sha256 = "1d9614638d18024d0fbb36575a15f1302a3adf044df10345688ec4f6e1c4ff32",
            architecture = "Qwen2.5",
            compatibility = "ARM64 CPU / Vulkan",
            requiredRamBytes = 2_500_000_000L,
            requiredStorageBytes = 550_000_000L,
            inferenceEngine = "llama.cpp",
            version = "2.5",
            verificationStatus = ModelVerificationStatus.VERIFIED
        ),
        VerifiedModelMetadata(
            id = "qwen2.5-coder-1.5b-q4",
            name = "Qwen 2.5 Coder 1.5B",
            category = ModelCategory.CODING,
            repository = "Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
            filename = "qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
            fileFormat = "GGUF",
            quantization = "Q4_K_M",
            sizeBytes = 1_117_320_768L,
            sha256 = "cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046",
            architecture = "Qwen2.5",
            compatibility = "ARM64 CPU / Vulkan (4.5GB+ RAM)",
            requiredRamBytes = 4_500_000_000L,
            requiredStorageBytes = 1_250_000_000L,
            inferenceEngine = "llama.cpp",
            version = "2.5",
            verificationStatus = ModelVerificationStatus.VERIFIED
        )
    )

    val llmModels: List<ModelInfo> = listOf(
        ModelInfo(
            id = "smollm2-135m-instruct-q4",
            name = "SmolLM2 135M Instruct",
            family = "smollm2",
            publisher = "HuggingFaceTB / bartowski",
            description = "Compact 101 MB local model ideal for quick offline testing and low-RAM devices.",
            parameters = "135M",
            quantization = "Q4_K_M",
            format = "GGUF",
            size_bytes = 105_454_432L,
            estimated_ram_bytes = 280_000_000L,
            minimum_ram_bytes = 1_500_000_000L,
            recommended_ram_bytes = 2_000_000_000L,
            default_context_length = 2048,
            max_context_length = 8192,
            coding_capability_score = 7,
            speed_expectation = "40-65 tps",
            supported_backends = listOf("cpu_neon"),
            capabilities = listOf("python", "quick_chat"),
            license = "Apache-2.0",
            download_url = "https://huggingface.co/bartowski/SmolLM2-135M-Instruct-GGUF/resolve/main/SmolLM2-135M-Instruct-Q4_K_M.gguf",
            sha256 = "2e8040ceae7815abe0dcb3540b9995eaa1fa0d2ca9e797d0a635ae4433c68c2d"
        ),
        ModelInfo(
            id = "qwen3-0.6b-reasoning-q4",
            name = "Qwen3 0.6B (Reasoning)",
            family = "qwen3",
            publisher = "Alibaba Cloud / unsloth",
            description = "Compact mobile reasoning model with step-by-step <think> traces for Python logic & debugging.",
            parameters = "0.6B",
            quantization = "Q4_K_M",
            format = "GGUF",
            size_bytes = 396_705_472L,
            estimated_ram_bytes = 720_000_000L,
            minimum_ram_bytes = 2_500_000_000L,
            recommended_ram_bytes = 3_500_000_000L,
            default_context_length = 4096,
            max_context_length = 16384,
            coding_capability_score = 8,
            speed_expectation = "22-38 tps",
            supported_backends = listOf("cpu_neon", "vulkan"),
            capabilities = listOf("reasoning", "chain_of_thought", "python"),
            license = "Apache-2.0",
            download_url = "https://huggingface.co/unsloth/Qwen3-0.6B-GGUF/resolve/main/Qwen3-0.6B-Q4_K_M.gguf",
            sha256 = "ac2d97712095a558e31573f62f466a3f9d93990898b0ec79d7c974c1780d524a"
        ),
        ModelInfo(
            id = "deepseek-r1-distill-1.5b-q4",
            name = "DeepSeek R1 Distill 1.5B",
            family = "deepseek-r1",
            publisher = "DeepSeek / unsloth",
            description = "Chain-of-thought reasoning model specialized in decomposing algorithmic challenges and complex bugs.",
            parameters = "1.5B",
            quantization = "Q4_K_M",
            format = "GGUF",
            size_bytes = 1_117_321_312L,
            estimated_ram_bytes = 1_800_000_000L,
            minimum_ram_bytes = 4_500_000_000L,
            recommended_ram_bytes = 6_000_000_000L,
            default_context_length = 4096,
            max_context_length = 8192,
            coding_capability_score = 9,
            speed_expectation = "10-18 tps",
            supported_backends = listOf("cpu_neon"),
            capabilities = listOf("reasoning", "chain_of_thought", "debugging"),
            license = "MIT",
            download_url = "https://huggingface.co/unsloth/DeepSeek-R1-Distill-Qwen-1.5B-GGUF/resolve/main/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
            sha256 = "f3bdf9cf31dee4b57ae4e455a1cb0d01b5c2c1b50d72d3112141c195506c2840"
        ),
        ModelInfo(
            id = "qwen2.5-coder-0.5b-q4",
            name = "Qwen 2.5 Coder 0.5B",
            family = "qwen2.5-coder",
            publisher = "Qwen",
            description = "Ultra-lightweight Python coding model for fast local responses.",
            parameters = "0.5B",
            quantization = "Q4_K_M",
            format = "GGUF",
            size_bytes = 491_400_064L,
            estimated_ram_bytes = 700_000_000L,
            minimum_ram_bytes = 2_500_000_000L,
            recommended_ram_bytes = 3_500_000_000L,
            default_context_length = 2048,
            max_context_length = 8192,
            coding_capability_score = 7,
            speed_expectation = "25-45 tps",
            supported_backends = listOf("cpu_neon", "vulkan"),
            capabilities = listOf("python", "syntax_help"),
            license = "Apache-2.0",
            download_url = "https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-0.5b-instruct-q4_k_m.gguf",
            sha256 = "1d9614638d18024d0fbb36575a15f1302a3adf044df10345688ec4f6e1c4ff32"
        ),
        ModelInfo(
            id = "qwen2.5-coder-1.5b-q4",
            name = "Qwen 2.5 Coder 1.5B",
            family = "qwen2.5-coder",
            publisher = "Qwen",
            description = "Balanced mobile Python tutor for debugging, explanations, and code generation.",
            parameters = "1.5B",
            quantization = "Q4_K_M",
            format = "GGUF",
            size_bytes = 1_117_320_768L,
            estimated_ram_bytes = 1_600_000_000L,
            minimum_ram_bytes = 4_500_000_000L,
            recommended_ram_bytes = 6_000_000_000L,
            default_context_length = 4096,
            max_context_length = 16384,
            coding_capability_score = 9,
            speed_expectation = "14-24 tps",
            supported_backends = listOf("cpu_neon", "vulkan"),
            capabilities = listOf("python", "debugging", "unit_tests"),
            license = "Apache-2.0",
            download_url = "https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
            sha256 = "cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046"
        )
    )

    fun findMetadata(id: String): VerifiedModelMetadata? =
        verifiedLlmEntries.firstOrNull { it.id == id }
}
