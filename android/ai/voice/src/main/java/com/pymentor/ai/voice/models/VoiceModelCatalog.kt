package com.pymentor.ai.voice.models

import com.pymentor.ai.voice.api.VoiceModelArchitecture
import com.pymentor.ai.voice.api.VoiceModelSpec
import com.pymentor.ai.voice.api.VoiceModelType

object VoiceModelCatalog {

    val sttModels: List<VoiceModelSpec> = listOf(
        VoiceModelSpec(
            id = "moonshine-tiny-en-quantized",
            name = "Moonshine Tiny EN (Quantized)",
            type = VoiceModelType.STT,
            architecture = VoiceModelArchitecture.MOONSHINE_V2,
            language = "en",
            downloadSizeBytes = 29_858_559L,
            estimatedInstalledSizeBytes = 36_000_000L,
            estimatedRamBytes = 140_000_000L,
            qualityLabel = "Fast • Recommended",
            license = "MIT / Moonshine Community",
            downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-moonshine-tiny-en-quantized-2026-02-27.tar.bz2",
            isDefaultRecommended = true,
            description = "Ultra-lightweight quantized English speech recognition optimized for mobile ARM64."
        ),
        VoiceModelSpec(
            id = "moonshine-tiny-en-int8",
            name = "Moonshine Tiny EN (Int8)",
            type = VoiceModelType.STT,
            architecture = VoiceModelArchitecture.MOONSHINE_V1,
            language = "en",
            downloadSizeBytes = 107_600_538L,
            estimatedInstalledSizeBytes = 125_000_000L,
            estimatedRamBytes = 220_000_000L,
            qualityLabel = "Balanced",
            license = "MIT",
            downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-moonshine-tiny-en-int8.tar.bz2",
            isDefaultRecommended = false,
            description = "Standard Moonshine Tiny v1 Int8 English ASR model."
        ),
        VoiceModelSpec(
            id = "whisper-tiny-en",
            name = "Whisper Tiny EN",
            type = VoiceModelType.STT,
            architecture = VoiceModelArchitecture.WHISPER,
            language = "en",
            downloadSizeBytes = 118_071_777L,
            estimatedInstalledSizeBytes = 155_000_000L,
            estimatedRamBytes = 280_000_000L,
            qualityLabel = "Accurate • Technical Terms",
            license = "MIT",
            downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-whisper-tiny.en.tar.bz2",
            isDefaultRecommended = false,
            description = "OpenAI Whisper Tiny English model; strong on programming terms and punctuation."
        )
    )

    val ttsModels: List<VoiceModelSpec> = listOf(
        VoiceModelSpec(
            id = "piper-lessac-low-int8",
            name = "Piper Lessac EN (Int8)",
            type = VoiceModelType.TTS,
            architecture = VoiceModelArchitecture.PIPER_VITS,
            language = "en-US",
            downloadSizeBytes = 21_070_568L,
            estimatedInstalledSizeBytes = 28_000_000L,
            estimatedRamBytes = 90_000_000L,
            qualityLabel = "Smallest • Fast",
            license = "MIT",
            downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_US-lessac-low-int8.tar.bz2",
            isDefaultRecommended = true,
            description = "Lightweight, ultra-fast offline English voice (~20 MB) ideal for low-RAM devices."
        ),
        VoiceModelSpec(
            id = "piper-amy-low-int8",
            name = "Piper Amy EN (Int8)",
            type = VoiceModelType.TTS,
            architecture = VoiceModelArchitecture.PIPER_VITS,
            language = "en-US",
            downloadSizeBytes = 21_099_246L,
            estimatedInstalledSizeBytes = 28_000_000L,
            estimatedRamBytes = 90_000_000L,
            qualityLabel = "Lightweight",
            license = "MIT",
            downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-en_US-amy-low-int8.tar.bz2",
            isDefaultRecommended = false,
            description = "Compact, clear female English voice (~20 MB)."
        ),
        VoiceModelSpec(
            id = "kitten-nano-en-v0_2",
            name = "Kitten Nano EN v0.2",
            type = VoiceModelType.TTS,
            architecture = VoiceModelArchitecture.KITTEN,
            language = "en-US",
            downloadSizeBytes = 26_586_708L,
            estimatedInstalledSizeBytes = 34_000_000L,
            estimatedRamBytes = 110_000_000L,
            qualityLabel = "Natural • Compact",
            license = "Apache-2.0",
            downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kitten-nano-en-v0_2-fp16.tar.bz2",
            isDefaultRecommended = false,
            description = "Kitten Nano neural TTS with natural prosody and compact footprint."
        ),
        VoiceModelSpec(
            id = "kitten-nano-en-v0_8-int8",
            name = "Kitten Nano EN v0.8 (Int8)",
            type = VoiceModelType.TTS,
            architecture = VoiceModelArchitecture.KITTEN,
            language = "en-US",
            downloadSizeBytes = 31_220_690L,
            estimatedInstalledSizeBytes = 40_000_000L,
            estimatedRamBytes = 120_000_000L,
            qualityLabel = "Natural • Expressive",
            license = "Apache-2.0",
            downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kitten-nano-en-v0_8-int8.tar.bz2",
            isDefaultRecommended = false,
            description = "Updated Kitten Nano v0.8 multi-voice neural TTS."
        ),
        VoiceModelSpec(
            id = "kokoro-int8-en-v0_19",
            name = "Kokoro EN v0.19 (Int8)",
            type = VoiceModelType.TTS,
            architecture = VoiceModelArchitecture.KOKORO,
            language = "en-US",
            downloadSizeBytes = 103_248_205L,
            estimatedInstalledSizeBytes = 135_000_000L,
            estimatedRamBytes = 260_000_000L,
            qualityLabel = "High Quality • Optional",
            license = "Apache-2.0",
            downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-int8-en-v0_19.tar.bz2",
            isDefaultRecommended = false,
            description = "High-fidelity 82M-parameter Kokoro neural voice for mid/high-RAM devices."
        )
    )

    val allModels: List<VoiceModelSpec> = sttModels + ttsModels

    fun findById(id: String?): VoiceModelSpec? = allModels.firstOrNull { it.id == id }
}
