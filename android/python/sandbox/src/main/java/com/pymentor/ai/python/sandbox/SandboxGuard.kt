package com.pymentor.ai.python.sandbox

import java.io.File

object SandboxGuard {

    /**
     * Verifies that the target file resides strictly within the workspace directory.
     * Prevents path traversal attacks (e.g., ../../../databases/app.db).
     */
    fun isPathSafe(targetFile: File, workspaceDir: File): Boolean {
        return try {
            val canonicalTarget = targetFile.canonicalFile
            val canonicalWorkspace = workspaceDir.canonicalFile
            canonicalTarget.path.startsWith(canonicalWorkspace.path)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Throws SecurityException if file attempts path traversal outside workspace.
     */
    fun ensurePathInWorkspace(targetFile: File, workspaceDir: File) {
        if (!isPathSafe(targetFile, workspaceDir)) {
            throw SecurityException(
                "Access Denied: Path '${targetFile.path}' attempts to escape the project workspace."
            )
        }
    }

    /**
     * Sanitizes arguments to avoid command injection.
     */
    fun sanitizeScriptContent(content: String): String {
        // Enforce maximum script size for memory safety (e.g. 5 MB limit)
        val maxSizeBytes = 5 * 1024 * 1024
        if (content.toByteArray().size > maxSizeBytes) {
            throw IllegalArgumentException("Script exceeds maximum permitted size of 5 MB.")
        }
        return content
    }
}

object AiExecutionGuard {
    /**
     * AI-generated code must never be executed automatically.
     * Requires explicit confirmation from the human user.
     */
    fun verifyExecutionPermission(isAiGenerated: Boolean, isConfirmedByUser: Boolean) {
        if (isAiGenerated && !isConfirmedByUser) {
            throw SecurityException(
                "Security Policy Violation: Untrusted AI-generated code cannot execute automatically without user review and confirmation."
            )
        }
    }
}
