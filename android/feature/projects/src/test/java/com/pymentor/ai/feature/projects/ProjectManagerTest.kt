package com.pymentor.ai.feature.projects

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ProjectManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var projectManager: ProjectManager
    private lateinit var rootDir: File

    @Before
    fun setup() {
        rootDir = tempFolder.newFolder("projects_root")
        projectManager = ProjectManager(rootDir)
    }

    @Test
    fun `test createProject creates template files and metadata`() = runTest {
        val project = projectManager.createProject("Calculator App", ProjectTemplate.CALCULATOR)

        assertEquals("Calculator App", project.metadata.name)
        assertEquals(ProjectTemplate.CALCULATOR, project.metadata.template)
        assertTrue(project.rootDir.exists())

        val mainPy = File(project.rootDir, "main.py")
        assertTrue(mainPy.exists())
        assertTrue(mainPy.readText().contains("PyMentor Calculator"))
    }

    @Test
    fun `test listProjects retrieves all created projects`() = runTest {
        projectManager.createProject("P1", ProjectTemplate.EMPTY)
        projectManager.createProject("P2", ProjectTemplate.HELLO_WORLD)

        val list = projectManager.listProjects()
        assertEquals(2, list.size)
    }

    @Test
    fun `test writeFile safely creates files inside project`() = runTest {
        val project = projectManager.createProject("P1", ProjectTemplate.EMPTY)
        val file = projectManager.writeFile(project.metadata.id, "utils/helper.py", "def help(): pass")

        assertTrue(file.exists())
        assertEquals("def help(): pass", file.readText())
    }

    @Test(expected = SecurityException::class)
    fun `test writeFile rejects path traversal attempt outside project`() = runTest {
        val project = projectManager.createProject("P1", ProjectTemplate.EMPTY)
        projectManager.writeFile(project.metadata.id, "../escape.py", "print('hacked')")
    }

    @Test
    fun `test deleteProject removes project directory completely`() = runTest {
        val project = projectManager.createProject("P_Del", ProjectTemplate.EMPTY)
        assertTrue(project.rootDir.exists())

        val deleted = projectManager.deleteProject(project.metadata.id)
        assertTrue(deleted)
        assertFalse(project.rootDir.exists())
    }
}
