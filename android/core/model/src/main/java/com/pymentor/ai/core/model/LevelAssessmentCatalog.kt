package com.pymentor.ai.core.model

object LevelAssessmentCatalog {

    fun getQuestions(level: CertificationLevel): List<AssessmentQuestion> = when (level) {
        CertificationLevel.PYTHON_BEGINNER -> listOf(
            AssessmentQuestion(
                id = "BEG_Q1",
                prompt = "What is the output of the following Python code?",
                codeSnippet = "x = 5\ny = 2\nprint(x // y)",
                options = listOf("2.5", "2", "3", "1"),
                correctIndex = 1
            ),
            AssessmentQuestion(
                id = "BEG_Q2",
                prompt = "Which data type stores True or False values in Python?",
                options = listOf("int", "str", "bool", "float"),
                correctIndex = 2
            ),
            AssessmentQuestion(
                id = "BEG_Q3",
                prompt = "What does range(3) produce when iterated in a for loop?",
                options = listOf("1, 2, 3", "0, 1, 2", "0, 1, 2, 3", "1, 2"),
                correctIndex = 1
            ),
            AssessmentQuestion(
                id = "BEG_Q4",
                prompt = "Which keyword is used to check an additional condition if the first if is False?",
                options = listOf("elseif", "else if", "elif", "otherwise"),
                correctIndex = 2
            ),
            AssessmentQuestion(
                id = "BEG_Q5",
                prompt = "What is the output of print(len(\"PyMentor\"))?",
                options = listOf("7", "8", "9", "Error"),
                correctIndex = 1
            )
        )

        CertificationLevel.PYTHON_INTERMEDIATE -> listOf(
            AssessmentQuestion(
                id = "INT_Q1",
                prompt = "What is the output of this list slice?",
                codeSnippet = "nums = [10, 20, 30, 40, 50]\nprint(nums[1:4])",
                options = listOf("[10, 20, 30]", "[20, 30, 40]", "[20, 30, 40, 50]", "[30, 40]"),
                correctIndex = 1
            ),
            AssessmentQuestion(
                id = "INT_Q2",
                prompt = "How do you safely retrieve a key from a dictionary without raising KeyError?",
                options = listOf("d[key]", "d.find(key)", "d.get(key)", "d.fetch(key)"),
                correctIndex = 2
            ),
            AssessmentQuestion(
                id = "INT_Q3",
                prompt = "What does a Python function return if it has no return statement?",
                options = listOf("0", "False", "None", "Empty string"),
                correctIndex = 2
            ),
            AssessmentQuestion(
                id = "INT_Q4",
                prompt = "What is the result of [x * 2 for x in range(3)]?",
                options = listOf("[0, 2, 4]", "[2, 4, 6]", "[0, 1, 2]", "[1, 2, 3]"),
                correctIndex = 0
            ),
            AssessmentQuestion(
                id = "INT_Q5",
                prompt = "Which collection guarantees unique elements and fast membership checks?",
                options = listOf("list", "tuple", "set", "str"),
                correctIndex = 2
            )
        )

        CertificationLevel.PYTHON_ADVANCED -> listOf(
            AssessmentQuestion(
                id = "ADV_Q1",
                prompt = "What is the purpose of __init__ in a Python class?",
                options = listOf(
                    "Destroys an object",
                    "Initializes a newly created instance",
                    "Imports module dependencies",
                    "Defines a static constant"
                ),
                correctIndex = 1
            ),
            AssessmentQuestion(
                id = "ADV_Q2",
                prompt = "Which block always executes in a try/except/finally statement?",
                options = listOf("try", "except", "finally", "else"),
                correctIndex = 2
            ),
            AssessmentQuestion(
                id = "ADV_Q3",
                prompt = "What keyword turns a function into a lazy generator?",
                options = listOf("return", "yield", "async", "emit"),
                correctIndex = 1
            ),
            AssessmentQuestion(
                id = "ADV_Q4",
                prompt = "What is the advantage of using 'with open(...) as f:'?",
                options = listOf(
                    "Automatically closes the file even if an exception occurs",
                    "Compresses the file automatically",
                    "Loads the file into GPU memory",
                    "Prevents syntax errors"
                ),
                correctIndex = 0
            ),
            AssessmentQuestion(
                id = "ADV_Q5",
                prompt = "What does @staticmethod indicate on a class method?",
                options = listOf(
                    "It receives self as first argument",
                    "It receives cls as first argument",
                    "It does not receive an implicit self or cls argument",
                    "It can only be called once"
                ),
                correctIndex = 2
            )
        )
    }

    fun scoreAssessment(level: CertificationLevel, selectedIndices: Map<String, Int>): Int {
        val questions = getQuestions(level)
        if (questions.isEmpty()) return 0
        val correct = questions.count { q -> selectedIndices[q.id] == q.correctIndex }
        return (correct * 100) / questions.size
    }
}
