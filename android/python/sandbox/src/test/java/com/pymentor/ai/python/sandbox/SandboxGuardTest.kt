package com.pymentor.ai.python.sandbox

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SandboxGuardTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `test path inside workspace is recognized as safe`() {
        val workspace = tempFolder.newFolder("workspace")
        val fileInside = File(workspace, "script.py")
        fileInside.writeText("print(1)")

        assertTrue(SandboxGuard.isPathSafe(fileInside, workspace))
    }

    @Test
    fun `test nested subdirectory inside workspace is safe`() {
        val workspace = tempFolder.newFolder("workspace_nested")
        val subDir = File(workspace, "sub")
        subDir.mkdirs()
        val fileInSub = File(subDir, "helper.py")
        fileInSub.writeText("x = 10")

        assertTrue(SandboxGuard.isPathSafe(fileInSub, workspace))
    }

    @Test
    fun `test path traversal escaping workspace is rejected`() {
        val workspace = tempFolder.newFolder("workspace_traversal")
        val outsideFile = tempFolder.newFile("secret_db.sqlite")

        val maliciousPath = File(workspace, "../secret_db.sqlite")

        assertFalse(SandboxGuard.isPathSafe(maliciousPath, workspace))
    }

    @Test(expected = SecurityException::class)
    fun `test ensurePathInWorkspace throws SecurityException on path traversal`() {
        val workspace = tempFolder.newFolder("workspace_throw")
        val outsideFile = tempFolder.newFile("private.txt")

        val maliciousPath = File(workspace, "../private.txt")
        SandboxGuard.ensurePathInWorkspace(maliciousPath, workspace)
    }

    @Test(expected = SecurityException::class)
    fun `test AiExecutionGuard rejects unconfirmed AI code`() {
        AiExecutionGuard.verifyExecutionPermission(isAiGenerated = true, isConfirmedByUser = false)
    }

    @Test
    fun `test AiExecutionGuard allows confirmed AI code`() {
        AiExecutionGuard.verifyExecutionPermission(isAiGenerated = true, isConfirmedByUser = true)
        // Passes without exception
    }
}
