package com.pymentor.ai.feature.projects

import com.pymentor.ai.python.sandbox.SandboxGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class ProjectManager(
    private val projectsRootDir: File
) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    init {
        if (!projectsRootDir.exists()) projectsRootDir.mkdirs()
    }

    suspend fun createProject(
        name: String,
        template: ProjectTemplate = ProjectTemplate.HELLO_WORLD,
        description: String = ""
    ): ProjectItem = withContext(Dispatchers.IO) {
        val projectId = UUID.randomUUID().toString()
        val projectDir = File(projectsRootDir, projectId)
        if (!projectDir.exists()) projectDir.mkdirs()

        val metadata = ProjectMetadata(
            id = projectId,
            name = name.ifBlank { "Untitled Project" },
            description = description,
            template = template,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )

        // Write project metadata file
        val metaFile = File(projectDir, "project.json")
        metaFile.writeText(json.encodeToString(ProjectMetadata.serializer(), metadata))

        // Populate template files
        populateTemplate(projectDir, template)

        getProject(projectId) ?: throw IllegalStateException("Failed to load newly created project")
    }

    suspend fun listProjects(): List<ProjectItem> = withContext(Dispatchers.IO) {
        val dirs = projectsRootDir.listFiles { file -> file.isDirectory } ?: emptyArray()
        dirs.mapNotNull { dir ->
            val metaFile = File(dir, "project.json")
            if (metaFile.exists()) {
                try {
                    val meta = json.decodeFromString(ProjectMetadata.serializer(), metaFile.readText())
                    val files = dir.walkTopDown().filter { it.isFile && it.name != "project.json" }.toList()
                    val totalSize = files.sumOf { it.length() }
                    ProjectItem(meta, dir, files.size, totalSize)
                } catch (_: Exception) {
                    null
                }
            } else null
        }.sortedByDescending { it.metadata.updatedAt }
    }

    suspend fun getProject(projectId: String): ProjectItem? = withContext(Dispatchers.IO) {
        val dir = File(projectsRootDir, projectId)
        val metaFile = File(dir, "project.json")
        if (!metaFile.exists()) return@withContext null
        try {
            val meta = json.decodeFromString(ProjectMetadata.serializer(), metaFile.readText())
            val files = dir.walkTopDown().filter { it.isFile && it.name != "project.json" }.toList()
            val totalSize = files.sumOf { it.length() }
            ProjectItem(meta, dir, files.size, totalSize)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun deleteProject(projectId: String): Boolean = withContext(Dispatchers.IO) {
        val dir = File(projectsRootDir, projectId)
        if (dir.exists() && dir.isDirectory) {
            dir.deleteRecursively()
        } else false
    }

    suspend fun writeFile(projectId: String, relativePath: String, content: String): File = withContext(Dispatchers.IO) {
        val projectDir = File(projectsRootDir, projectId)
        val target = File(projectDir, relativePath)
        SandboxGuard.ensurePathInWorkspace(target, projectDir)

        target.parentFile?.mkdirs()
        target.writeText(content)

        // Touch project updated timestamp
        touchProjectTimestamp(projectDir)
        target
    }

    private fun touchProjectTimestamp(projectDir: File) {
        val metaFile = File(projectDir, "project.json")
        if (metaFile.exists()) {
            try {
                val current = json.decodeFromString(ProjectMetadata.serializer(), metaFile.readText())
                metaFile.writeText(json.encodeToString(ProjectMetadata.serializer(), current.copy(updatedAt = System.currentTimeMillis())))
            } catch (_: Exception) {}
        }
    }

    private fun populateTemplate(projectDir: File, template: ProjectTemplate) {
        val mainPy = File(projectDir, "main.py")
        val readme = File(projectDir, "README.md")

        when (template) {
            ProjectTemplate.EMPTY -> {
                mainPy.writeText("# Empty Python Project\n")
            }
            ProjectTemplate.HELLO_WORLD -> {
                mainPy.writeText("""def main():
    print("Hello from PyMentor AI!")
    user = input("Enter your name: ") if False else "Student"
    print(f"Welcome to offline Python programming, {user}!")

if __name__ == "__main__":
    main()
""")
                readme.writeText("# Hello World Project\nA simple starter project in Python.")
            }
            ProjectTemplate.CALCULATOR -> {
                mainPy.writeText("""def add(a, b): return a + b
def sub(a, b): return a - b
def mul(a, b): return a * b
def div(a, b): return a / b if b != 0 else 'Error: Division by zero'

print("PyMentor Calculator")
print("10 + 5 =", add(10, 5))
print("20 - 8 =", sub(20, 8))
print("6 * 7  =", mul(6, 7))
print("100 / 4 =", div(100, 4))
""")
                readme.writeText("# Calculator\nDemonstrates function definition and basic arithmetic.")
            }
            ProjectTemplate.TODO -> {
                mainPy.writeText("""todos = ["Install PyMentor", "Learn for loops", "Build a project"]

def show_todos():
    print("--- My Tasks ---")
    for i, task in enumerate(todos, 1):
        print(f"{i}. [ ] {task}")

show_todos()
""")
            }
            ProjectTemplate.GUESSING_GAME -> {
                mainPy.writeText("""secret = 42
guess = 42

print("Guess the number between 1 and 100")
if guess == secret:
    print(f"Correct! The secret number was {secret}.")
elif guess < secret:
    print("Too low!")
else:
    print("Too high!")
""")
            }
            ProjectTemplate.QUIZ -> {
                mainPy.writeText("""questions = {
    "What keyword defines a function?": "def",
    "What symbol starts a comment?": "#",
    "Is Python indentation sensitive? (yes/no)": "yes"
}

score = 0
for q, ans in questions.items():
    print(f"Q: {q}")
    print(f"A: {ans}")
    score += 1

print(f"Final Score: {score}/{len(questions)}")
""")
            }
        }
    }
}
