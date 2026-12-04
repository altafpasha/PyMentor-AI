package com.pymentor.ai.core.model

object OfflineCurriculum {

    private fun lesson(
        id: String,
        title: String,
        concept: String,
        whyItMatters: String,
        syntax: String,
        codeExample: String,
        expectedOutput: String,
        explanation: String,
        commonMistakes: String,
        practicePrompt: String,
        quizQuestion: String,
        quizOptions: List<String>,
        quizAnswerIndex: Int
    ) = Lesson(
        id = id,
        title = title,
        content = concept,
        codeExample = codeExample,
        whyItMatters = whyItMatters,
        syntax = syntax,
        expectedOutput = expectedOutput,
        explanation = explanation,
        commonMistakes = commonMistakes,
        practicePrompt = practicePrompt,
        quizQuestion = quizQuestion,
        quizOptions = quizOptions,
        quizAnswerIndex = quizAnswerIndex
    )

    val levels: List<CurriculumLevel> = listOf(
        CurriculumLevel(
            level = 1,
            title = "Python Fundamentals",
            topic = "fundamentals",
            description = "Variables, data types, strings, numbers, input, and operators.",
            difficultyTier = "Beginner",
            lessons = listOf(
                lesson(
                    id = "L01",
                    title = "1. What is Python?",
                    concept = "Python is a readable, high-level programming language used for apps, automation, data science, and AI.",
                    whyItMatters = "Clean syntax lets you focus on solving problems instead of fighting punctuation.",
                    syntax = "print(\"message\")",
                    codeExample = "print(\"Hello, PyMentor!\")\n# Comments start with #",
                    expectedOutput = "Hello, PyMentor!",
                    explanation = "Line 1 calls print() to show text. Line 2 is a comment ignored by Python.",
                    commonMistakes = "Forgetting quotes around text causes a NameError or SyntaxError.",
                    practicePrompt = "Print your own greeting message using print().",
                    quizQuestion = "Which symbol starts a single-line comment in Python?",
                    quizOptions = listOf("//", "#", "/*"),
                    quizAnswerIndex = 1
                ),
                lesson(
                    id = "L02",
                    title = "2. Built-in Python Environment",
                    concept = "PyMentor includes an offline Python 3.12 runtime directly on your Android device.",
                    whyItMatters = "You can write, run, and test real Python scripts anywhere without internet.",
                    syntax = "import sys\nprint(sys.version)",
                    codeExample = "name = \"PyMentor\"\nprint(\"Running\", name, \"offline!\")",
                    expectedOutput = "Running PyMentor offline!",
                    explanation = "Tap RUN in the IDE or RUN TESTS in Tasks to execute your script locally.",
                    commonMistakes = "Using Print() with a capital P fails because Python is case-sensitive.",
                    practicePrompt = "Run a script that prints two words separated by a comma in print().",
                    quizQuestion = "Is Python case-sensitive for function names like print()?",
                    quizOptions = listOf("Yes, print != Print", "No", "Only on Windows"),
                    quizAnswerIndex = 0
                ),
                lesson(
                    id = "L03",
                    title = "3. Variables",
                    concept = "A variable is a named label that stores a value in memory.",
                    whyItMatters = "Variables let your program remember user data, scores, and intermediate results.",
                    syntax = "variable_name = value",
                    codeExample = "score = 100\nplayer = \"Altaf\"\nprint(player, score)",
                    expectedOutput = "Altaf 100",
                    explanation = "score stores the integer 100; player stores the string \"Altaf\".",
                    commonMistakes = "Starting a variable name with a number (like 1score) causes a SyntaxError.",
                    practicePrompt = "Create a variable called city and print it.",
                    quizQuestion = "Which variable name is valid in Python?",
                    quizOptions = listOf("2fast", "user_age", "my-name"),
                    quizAnswerIndex = 1
                ),
                lesson(
                    id = "L04",
                    title = "4. Data Types",
                    concept = "Every value in Python has a type: str (text), int (whole number), float (decimal), or bool (True/False).",
                    whyItMatters = "Knowing types prevents bugs when combining numbers and text.",
                    syntax = "type(value)",
                    codeExample = "age = 21\npi = 3.14\nis_ready = True\nprint(type(age), type(is_ready))",
                    expectedOutput = "<class 'int'> <class 'bool'>",
                    explanation = "type() inspects the data type of any variable at runtime.",
                    commonMistakes = "Writing true instead of True (capital T) causes a NameError.",
                    practicePrompt = "Create one int, one float, and one bool variable and print their types.",
                    quizQuestion = "What is the type of 3.14 in Python?",
                    quizOptions = listOf("int", "float", "str"),
                    quizAnswerIndex = 1
                ),
                lesson(
                    id = "L05",
                    title = "5. Strings",
                    concept = "Strings hold text wrapped in single ('...') or double (\"...\") quotes.",
                    whyItMatters = "Almost every app displays messages, names, or formatted output using strings.",
                    syntax = "f\"Hello, {name}!\"",
                    codeExample = "lang = \"Python\"\nprint(f\"Learning {lang}!\")\nprint(lang.upper())",
                    expectedOutput = "Learning Python!\nPYTHON",
                    explanation = "f-strings embed variables inside {}. .upper() returns an uppercase copy.",
                    commonMistakes = "Mixing opening ' with closing \" causes an unterminated string error.",
                    practicePrompt = "Use an f-string to print your name and favorite topic.",
                    quizQuestion = "What prefix creates a formatted f-string?",
                    quizOptions = listOf("s\"...\"", "f\"...\"", "p\"...\""),
                    quizAnswerIndex = 1
                ),
                lesson(
                    id = "L06",
                    title = "6. Numbers",
                    concept = "Python supports integers (int) and decimals (float) with built-in math operations.",
                    whyItMatters = "Scores, prices, timers, and physics calculations all rely on numbers.",
                    syntax = "a + b, a - b, a * b, a / b, a // b, a % b",
                    codeExample = "x = 7\ny = 2\nprint(x / y)\nprint(x // y)\nprint(x % y)",
                    expectedOutput = "3.5\n3\n1",
                    explanation = "/ gives float division, // gives integer floor division, % gives remainder.",
                    commonMistakes = "Dividing by zero raises ZeroDivisionError.",
                    practicePrompt = "Compute the remainder of 17 divided by 5 using %.",
                    quizQuestion = "What does 7 // 2 evaluate to in Python?",
                    quizOptions = listOf("3.5", "3", "1"),
                    quizAnswerIndex = 1
                ),
                lesson(
                    id = "L07",
                    title = "7. Type Conversion",
                    concept = "Convert between types explicitly using int(), float(), str(), and bool().",
                    whyItMatters = "Text from users or files must be converted to int/float before math.",
                    syntax = "int(\"42\"), str(100), float(\"3.5\")",
                    codeExample = "num_text = \"15\"\ntotal = int(num_text) + 5\nprint(\"Total: \" + str(total))",
                    expectedOutput = "Total: 20",
                    explanation = "int(\"15\") turns text into 15; str(20) turns 20 back into text for +.",
                    commonMistakes = "Doing \"Age: \" + 20 without str() raises TypeError.",
                    practicePrompt = "Convert \"25\" to an int and add 10 to it.",
                    quizQuestion = "What happens if you run \"5\" + 2 in Python?",
                    quizOptions = listOf("7", "\"52\"", "TypeError"),
                    quizAnswerIndex = 2
                ),
                lesson(
                    id = "L08",
                    title = "8. User Input",
                    concept = "input() reads a line of text from the user as a string.",
                    whyItMatters = "Interactive CLI tools and quizzes rely on user input.",
                    syntax = "name = input(\"Enter name: \")",
                    codeExample = "raw_age = \"18\"  # simulated input\nage = int(raw_age)\nprint(f\"Next year: {age + 1}\")",
                    expectedOutput = "Next year: 19",
                    explanation = "input() always returns a str, so wrap it in int() when expecting a number.",
                    commonMistakes = "Forgetting int(input()) when doing arithmetic.",
                    practicePrompt = "Convert a string number into int and double it.",
                    quizQuestion = "What data type does input() always return?",
                    quizOptions = listOf("int", "str", "bool"),
                    quizAnswerIndex = 1
                ),
                lesson(
                    id = "L09",
                    title = "9. Operators",
                    concept = "Operators combine values: arithmetic (+, -, *), assignment (+=), and logical (and, or, not).",
                    whyItMatters = "Operators form the building blocks of every calculation and condition.",
                    syntax = "x += 5",
                    codeExample = "xp = 10\nxp += 15\nprint(xp)\nprint(xp > 20 and xp < 50)",
                    expectedOutput = "25\nTrue",
                    explanation = "xp += 15 is shorthand for xp = xp + 15. and checks both conditions.",
                    commonMistakes = "Confusing = (assignment) with == (equality check).",
                    practicePrompt = "Start with count = 1, use += 4, and print count.",
                    quizQuestion = "Which operator checks if two values are equal?",
                    quizOptions = listOf("=", "==", ":="),
                    quizAnswerIndex = 1
                )
            ),
            tasks = listOf(
                TaskChallenge(
                    id = "TASK 001",
                    title = "Your First Output",
                    topic = "fundamentals",
                    difficulty = "Easy",
                    instructions = "Write a Python program that prints exactly `Hello, PyMentor!`.",
                    starterCode = "# Print Hello, PyMentor! below\n",
                    expectedOutput = "Hello, PyMentor!",
                    hints = listOf("Use print(\"Hello, PyMentor!\")"),
                    xp = 10,
                    lessonId = "L01"
                ),
                TaskChallenge(
                    id = "TASK 002",
                    title = "Offline Python Environment",
                    topic = "fundamentals",
                    difficulty = "Easy",
                    instructions = "Use the built-in Python environment to print `Running PyMentor offline!`.",
                    starterCode = "# Print Running PyMentor offline!\n",
                    expectedOutput = "Running PyMentor offline!",
                    hints = listOf("Use print(\"Running PyMentor offline!\")"),
                    xp = 10,
                    lessonId = "L02"
                ),
                TaskChallenge(
                    id = "TASK 003",
                    title = "Variables & F-Strings",
                    topic = "fundamentals",
                    difficulty = "Easy",
                    instructions = "Create a variable `name = \"Python\"` and print `Learning Python`.",
                    starterCode = "name = \"Python\"\n# Print Learning Python using name\n",
                    expectedOutput = "Learning Python",
                    hints = listOf("Use print(f\"Learning {name}\")"),
                    xp = 15,
                    lessonId = "L03"
                ),
                TaskChallenge(
                    id = "TASK 004",
                    title = "Inspect Data Types",
                    topic = "fundamentals",
                    difficulty = "Easy",
                    instructions = "Given `score = 42`, print `int` by checking `type(score).__name__`.",
                    starterCode = "score = 42\n# Print the type name of score\n",
                    expectedOutput = "int",
                    hints = listOf("Use print(type(score).__name__)"),
                    xp = 15,
                    lessonId = "L04"
                ),
                TaskChallenge(
                    id = "TASK 005",
                    title = "String Uppercase",
                    topic = "fundamentals",
                    difficulty = "Easy",
                    instructions = "Convert `word = \"pymentor\"` to uppercase and print `PYMENTOR`.",
                    starterCode = "word = \"pymentor\"\n# Print word in uppercase\n",
                    expectedOutput = "PYMENTOR",
                    hints = listOf("Use print(word.upper())"),
                    xp = 15,
                    lessonId = "L05"
                ),
                TaskChallenge(
                    id = "TASK 006",
                    title = "Sum Two Numbers",
                    topic = "fundamentals",
                    difficulty = "Easy",
                    instructions = "Add `a = 12` and `b = 8` and print the result `20`.",
                    starterCode = "a = 12\nb = 8\n# Print the sum\n",
                    expectedOutput = "20",
                    hints = listOf("Use print(a + b)"),
                    xp = 15,
                    lessonId = "L06"
                ),
                TaskChallenge(
                    id = "TASK 007",
                    title = "Convert String to Int",
                    topic = "fundamentals",
                    difficulty = "Easy",
                    instructions = "Convert `raw = \"25\"` to an integer, add `5`, and print `30`.",
                    starterCode = "raw = \"25\"\n# Convert raw to int and add 5\n",
                    expectedOutput = "30",
                    hints = listOf("Use print(int(raw) + 5)"),
                    xp = 15,
                    lessonId = "L07"
                ),
                TaskChallenge(
                    id = "TASK 008",
                    title = "Simulated User Greeting",
                    topic = "fundamentals",
                    difficulty = "Easy",
                    instructions = "Given `user_name = \"Alex\"` (simulating input), print `Welcome, Alex!`.",
                    starterCode = "user_name = \"Alex\"\n# Print Welcome, Alex!\n",
                    expectedOutput = "Welcome, Alex!",
                    hints = listOf("Use print(f\"Welcome, {user_name}!\")"),
                    xp = 15,
                    lessonId = "L08"
                ),
                TaskChallenge(
                    id = "TASK 009",
                    title = "Modulo Remainder",
                    topic = "fundamentals",
                    difficulty = "Easy",
                    instructions = "Compute the remainder of `17` divided by `5` using `%` and print `2`.",
                    starterCode = "# Print 17 % 5\n",
                    expectedOutput = "2",
                    hints = listOf("Use print(17 % 5)"),
                    xp = 15,
                    lessonId = "L09"
                )
            )
        ),
        CurriculumLevel(
            level = 2,
            title = "Decision Making",
            topic = "decisions",
            description = "Booleans, comparison operators, if, else, elif, and nested conditions.",
            difficultyTier = "Beginner",
            lessons = listOf(
                lesson("L10", "10. Boolean Values", "Booleans represent truth values: True or False.", "Decisions in code depend on True/False checks.", "flag = True", "is_active = True\nprint(is_active, not is_active)", "True False", "not flips True to False.", "Using lowercase true/false.", "Print the result of not False.", "What are the two boolean literals?", listOf("yes/no", "True/False", "1/0 only"), 1),
                lesson("L11", "11. Comparison Operators", "Compare values using ==, !=, >, <, >=, <=.", "Used in passwords, scores, and thresholds.", "a >= b", "score = 85\nprint(score >= 80)\nprint(score == 100)", "True\nFalse", "Comparisons always evaluate to a bool.", "Using = instead of == inside conditions.", "Check if 10 != 5 and print the result.", "Which operator means 'not equal'?", listOf("!=", "<>", "=="), 0),
                lesson("L12", "12. If Statements", "Run an indented block only when a condition is True.", "Lets your program react to different inputs.", "if condition:\n    action()", "temp = 32\nif temp > 30:\n    print(\"Warm day\")", "Warm day", "The colon : starts the block and 4 spaces indent the body.", "Forgetting the : or indentation.", "Write an if check for age >= 18.", "What ends an if header line?", listOf(";", ":", "{"), 1),
                lesson("L13", "13. If / Else", "else provides an alternative block when the if condition is False.", "Handles both outcomes cleanly.", "if cond:\n    ...\nelse:\n    ...", "age = 15\nif age >= 18:\n    print(\"Adult\")\nelse:\n    print(\"Minor\")", "Minor", "Since 15 >= 18 is False, the else branch executes.", "Putting a condition after else (else takes no condition).", "Test age = 20 with if/else.", "Does else take a condition?", listOf("Yes", "No", "Sometimes"), 1),
                lesson("L14", "14. Elif Chains", "elif checks multiple conditions in order.", "Great for grading scales or menus.", "if c1:\n    ...\nelif c2:\n    ...\nelse:\n    ...", "score = 75\nif score >= 90:\n    print(\"A\")\nelif score >= 70:\n    print(\"B\")\nelse:\n    print(\"C\")", "B", "Python stops at the first True branch.", "Ordering smaller thresholds before larger ones.", "Add an elif for score >= 80.", "What keyword means 'else if' in Python?", listOf("elseif", "elif", "if else"), 1),
                lesson("L15", "15. Nested Conditions", "You can place an if statement inside another if block.", "Useful when a second check depends on the first.", "if a:\n    if b:\n        ...", "logged_in = True\nis_admin = False\nif logged_in:\n    if is_admin:\n        print(\"Admin\")\n    else:\n        print(\"User\")", "User", "Inner if runs only if outer logged_in is True.", "Deep nesting makes code hard to read; prefer and when simple.", "Combine two checks using and.", "How many spaces is standard Python indentation?", listOf("2", "4", "8"), 1)
            ),
            tasks = listOf(
                TaskChallenge(
                    id = "TASK 010",
                    title = "Boolean Negation",
                    topic = "decisions",
                    difficulty = "Easy",
                    instructions = "Print the result of `not False`.",
                    starterCode = "# Print not False\n",
                    expectedOutput = "True",
                    hints = listOf("Use print(not False)"),
                    xp = 15,
                    lessonId = "L10"
                ),
                TaskChallenge(
                    id = "TASK 011",
                    title = "Comparison Check",
                    topic = "decisions",
                    difficulty = "Easy",
                    instructions = "Check if `10 != 5` and print the boolean result.",
                    starterCode = "# Print 10 != 5\n",
                    expectedOutput = "True",
                    hints = listOf("Use print(10 != 5)"),
                    xp = 15,
                    lessonId = "L11"
                ),
                TaskChallenge(
                    id = "TASK 012",
                    title = "If Statement Check",
                    topic = "decisions",
                    difficulty = "Easy",
                    instructions = "Given `age = 21`, use `if` to print `Adult` when `age >= 18`.",
                    starterCode = "age = 21\n# Write if statement below\n",
                    expectedOutput = "Adult",
                    hints = listOf("if age >= 18:\n    print(\"Adult\")"),
                    xp = 20,
                    lessonId = "L12"
                ),
                TaskChallenge(
                    id = "TASK 013",
                    title = "Pass or Fail Check",
                    topic = "decisions",
                    difficulty = "Easy",
                    instructions = "Given `score = 85`, print `Pass` if `score >= 60`, otherwise `Fail`.",
                    starterCode = "score = 85\n# Write if/else below\n",
                    expectedOutput = "Pass",
                    hints = listOf("Use if score >= 60: print(\"Pass\") else: print(\"Fail\")"),
                    xp = 20,
                    lessonId = "L13"
                ),
                TaskChallenge(
                    id = "TASK 014",
                    title = "Grade Classifier",
                    topic = "decisions",
                    difficulty = "Medium",
                    instructions = "Given `marks = 92`, print `A` if `marks >= 90`, `B` if `marks >= 75`, else `C`.",
                    starterCode = "marks = 92\n# Write if/elif/else below\n",
                    expectedOutput = "A",
                    hints = listOf("Start with if marks >= 90:"),
                    xp = 25,
                    lessonId = "L14"
                ),
                TaskChallenge(
                    id = "TASK 015",
                    title = "Nested Access Check",
                    topic = "decisions",
                    difficulty = "Medium",
                    instructions = "Given `logged_in = True` and `is_admin = True`, use nested `if` statements to print `Admin`.",
                    starterCode = "logged_in = True\nis_admin = True\n# Write nested if below\n",
                    expectedOutput = "Admin",
                    hints = listOf("if logged_in:\n    if is_admin:\n        print(\"Admin\")"),
                    xp = 25,
                    lessonId = "L15"
                )
            )
        ),
        CurriculumLevel(
            level = 3,
            title = "Loops & Iteration",
            topic = "loops",
            description = "For loops, while loops, range(), break, and continue.",
            difficultyTier = "Beginner",
            lessons = listOf(
                lesson("L16", "16. For Loops", "for loops iterate over each item in a sequence.", "Automates repetitive work cleanly.", "for item in sequence:\n    print(item)", "for ch in \"Py\":\n    print(ch)", "P\ny", "Each character of \"Py\" is assigned to ch one by one.", "Forgetting : after the for header.", "Loop over \"AI\" and print each letter.", "What does a for loop iterate over?", listOf("A sequence", "Only integers", "Only booleans"), 0),
                lesson("L17", "17. While Loops", "while loops repeat as long as a condition stays True.", "Great when you don't know the exact iteration count up front.", "while condition:\n    ...", "n = 1\nwhile n <= 3:\n    print(n)\n    n += 1", "1\n2\n3", "n += 1 updates n each step so the loop eventually stops.", "Forgetting to update the loop variable causes an infinite loop.", "Count down from 3 to 1 with while.", "What causes an infinite while loop?", listOf("Condition never becomes False", "Using break", "Using range()"), 0),
                lesson("L18", "18. Range", "range(start, stop, step) generates a sequence of integers.", "Cleanest way to repeat code N times.", "for i in range(n):", "for i in range(1, 4):\n    print(i)", "1\n2\n3", "range(1, 4) starts at 1 and stops before 4.", "Expecting range(5) to include 5 (it yields 0..4).", "Print numbers 0 to 4 using range(5).", "What does range(3) produce?", listOf("1, 2, 3", "0, 1, 2", "0, 1, 2, 3"), 1),
                lesson("L19", "19. Break", "break exits the nearest loop immediately.", "Saves time when you find what you're searching for.", "if found:\n    break", "for n in range(1, 10):\n    if n == 3:\n        break\n    print(n)", "1\n2", "When n reaches 3, break stops the loop immediately.", "Using break outside a loop raises SyntaxError.", "Stop a loop when i == 4.", "What does break do?", listOf("Skips one iteration", "Exits the loop", "Restarts the loop"), 1),
                lesson("L20", "20. Continue", "continue skips the rest of the current iteration and jumps to the next.", "Ideal for filtering out unwanted items.", "if skip:\n    continue", "for n in range(1, 5):\n    if n == 2:\n        continue\n    print(n)", "1\n3\n4", "When n is 2, print(n) is skipped and the loop moves to 3.", "Confusing continue (skip iteration) with break (exit loop).", "Print 1..5 skipping 3 using continue.", "What does continue do?", listOf("Exits the loop", "Skips to next iteration", "Stops Python"), 1)
            ),
            tasks = listOf(
                TaskChallenge(
                    id = "TASK 016",
                    title = "For Loop Characters",
                    topic = "loops",
                    difficulty = "Easy",
                    instructions = "Use a `for` loop to iterate over `\"AI\"` and print each character on its own line.",
                    starterCode = "# Loop over \"AI\" and print each letter\n",
                    expectedOutput = "A\nI",
                    hints = listOf("for ch in \"AI\":\n    print(ch)"),
                    xp = 20,
                    lessonId = "L16"
                ),
                TaskChallenge(
                    id = "TASK 017",
                    title = "While Countdown",
                    topic = "loops",
                    difficulty = "Easy",
                    instructions = "Use a `while` loop to count down from `3` to `1`, printing each number.",
                    starterCode = "n = 3\n# Loop while n >= 1\n",
                    expectedOutput = "3\n2\n1",
                    hints = listOf("while n >= 1:\n    print(n)\n    n -= 1"),
                    xp = 20,
                    lessonId = "L17"
                ),
                TaskChallenge(
                    id = "TASK 018",
                    title = "Loop Sum 1 to 5",
                    topic = "loops",
                    difficulty = "Medium",
                    instructions = "Use a `for` loop with `range(1, 6)` to compute the sum of 1..5 and print `15`.",
                    starterCode = "total = 0\n# Add 1..5 to total and print total\n",
                    expectedOutput = "15",
                    hints = listOf("for i in range(1, 6): total += i"),
                    xp = 25,
                    lessonId = "L18"
                ),
                TaskChallenge(
                    id = "TASK 019",
                    title = "Stop Early with Break",
                    topic = "loops",
                    difficulty = "Medium",
                    instructions = "Loop over `range(1, 10)`, `break` when `n == 3`, and print numbers before breaking (`1` and `2`).",
                    starterCode = "# Print 1 and 2, break at 3\n",
                    expectedOutput = "1\n2",
                    hints = listOf("if n == 3: break"),
                    xp = 25,
                    lessonId = "L19"
                ),
                TaskChallenge(
                    id = "TASK 020",
                    title = "Skip with Continue",
                    topic = "loops",
                    difficulty = "Medium",
                    instructions = "Loop `range(1, 4)` and print numbers, skipping `2`, so output is `1` and `3`.",
                    starterCode = "# Print 1 and 3 using continue\n",
                    expectedOutput = "1\n3",
                    hints = listOf("if i == 2: continue"),
                    xp = 25,
                    lessonId = "L20"
                )
            )
        ),
        CurriculumLevel(
            level = 4,
            title = "Data Structures",
            topic = "data_structures",
            description = "Lists, tuples, sets, dictionaries, list methods, and iteration.",
            difficultyTier = "Intermediate",
            lessons = listOf(
                lesson("L21", "21. Lists", "Lists are ordered, mutable collections written with square brackets [].", "Store and reorder collections of items.", "items = [1, 2, 3]", "nums = [10, 20, 30]\nprint(nums[0], len(nums))", "10 3", "Index 0 is the first item; len() returns the item count.", "IndexError when accessing an index >= len(list).", "Create a list of 3 fruits and print the first.", "What index is the first item in a Python list?", listOf("1", "0", "-1"), 1),
                lesson("L22", "22. Tuples", "Tuples are ordered, immutable collections written with parentheses ().", "Protect fixed data like coordinates from accidental changes.", "point = (x, y)", "coords = (4, 9)\nprint(coords[1])", "9", "Tuples support indexing like lists but cannot be modified.", "Trying coords[0] = 5 raises TypeError.", "Create a 2-item tuple and print it.", "Can you modify a tuple element after creation?", listOf("Yes", "No", "Only numbers"), 1),
                lesson("L23", "23. Sets", "Sets store unique, unordered values using curly braces {}.", "Instantly removes duplicates and supports fast membership checks.", "unique = {1, 2, 3}", "tags = {\"py\", \"ai\", \"py\"}\nprint(len(tags))", "2", "Duplicate \"py\" is automatically ignored.", "Writing {} creates an empty dict, not an empty set (use set()).", "Create a set from [1, 1, 2] using set().", "How do you create an empty set?", listOf("{}", "set()", "[]"), 1),
                lesson("L24", "24. Dictionaries", "Dictionaries store key-value pairs {key: value}.", "Fast lookup by name, ID, or config key.", "user = {\"name\": \"Ada\"}", "user = {\"name\": \"Ada\", \"xp\": 50}\nprint(user[\"name\"])", "Ada", "Access values by key using user[\"name\"].", "KeyError if a key doesn't exist (use user.get(\"key\")).", "Create a dict with key 'lang' = 'Python'.", "Which method safely reads a dict key with a default?", listOf(".get()", ".find()", ".pop()"), 0),
                lesson("L25", "25. List Methods", "Common list methods: .append(), .pop(), .sort(), .remove().", "Lets you grow, shrink, and sort lists in place.", "items.append(x)", "nums = [3, 1]\nnums.append(2)\nnums.sort()\nprint(nums)", "[1, 2, 3]", "append adds to the end; sort() orders ascending.", "Assigning x = nums.sort() (sort() returns None!).", "Append 99 to a list and print it.", "What does list.sort() return?", listOf("A new sorted list", "None (sorts in place)", "True"), 1),
                lesson("L26", "26. Iterating Collections", "Loop directly over lists, sets, or dict.items().", "Cleanest way to process datasets.", "for k, v in d.items():", "scores = {\"A\": 10, \"B\": 20}\nfor k, v in scores.items():\n    print(k, v)", "A 10\nB 20", ".items() yields each key and value pair.", "Looping over a dict directly yields keys only.", "Iterate over [2, 4, 6] and print each doubled.", "What does dict.items() yield?", listOf("Only keys", "Only values", "(key, value) pairs"), 2)
            ),
            tasks = listOf(
                TaskChallenge(
                    id = "TASK 021",
                    title = "List Indexing",
                    topic = "data_structures",
                    difficulty = "Easy",
                    instructions = "Given `fruits = [\"apple\", \"banana\", \"cherry\"]`, print the first item.",
                    starterCode = "fruits = [\"apple\", \"banana\", \"cherry\"]\n# Print the first item\n",
                    expectedOutput = "apple",
                    hints = listOf("Use print(fruits[0])"),
                    xp = 20,
                    lessonId = "L21"
                ),
                TaskChallenge(
                    id = "TASK 022",
                    title = "Tuple Coordinates",
                    topic = "data_structures",
                    difficulty = "Easy",
                    instructions = "Given `point = (7, 12)`, print the second coordinate (`12`).",
                    starterCode = "point = (7, 12)\n# Print second coordinate\n",
                    expectedOutput = "12",
                    hints = listOf("Use print(point[1])"),
                    xp = 20,
                    lessonId = "L22"
                ),
                TaskChallenge(
                    id = "TASK 023",
                    title = "Unique Set Count",
                    topic = "data_structures",
                    difficulty = "Medium",
                    instructions = "Convert `[1, 1, 2, 3, 3]` to a `set` and print its length (`3`).",
                    starterCode = "nums = [1, 1, 2, 3, 3]\n# Print len(set(nums))\n",
                    expectedOutput = "3",
                    hints = listOf("Use print(len(set(nums)))"),
                    xp = 25,
                    lessonId = "L23"
                ),
                TaskChallenge(
                    id = "TASK 024",
                    title = "Dictionary Lookup",
                    topic = "data_structures",
                    difficulty = "Medium",
                    instructions = "Given `cfg = {\"mode\": \"offline\"}`, print the value for `\"mode\"`.",
                    starterCode = "cfg = {\"mode\": \"offline\"}\n# Print mode value\n",
                    expectedOutput = "offline",
                    hints = listOf("print(cfg[\"mode\"])"),
                    xp = 30,
                    lessonId = "L24"
                ),
                TaskChallenge(
                    id = "TASK 025",
                    title = "List Append & Sum",
                    topic = "data_structures",
                    difficulty = "Medium",
                    instructions = "Start with `nums = [2, 4]`, append `6`, and print `sum(nums)` (`12`).",
                    starterCode = "nums = [2, 4]\n# Append 6 and print sum(nums)\n",
                    expectedOutput = "12",
                    hints = listOf("nums.append(6)\nprint(sum(nums))"),
                    xp = 30,
                    lessonId = "L25"
                ),
                TaskChallenge(
                    id = "TASK 026",
                    title = "Iterate & Double",
                    topic = "data_structures",
                    difficulty = "Medium",
                    instructions = "Iterate over `[2, 4, 6]` and print each doubled (`4`, `8`, `12`).",
                    starterCode = "nums = [2, 4, 6]\n# Print each item * 2\n",
                    expectedOutput = "4\n8\n12",
                    hints = listOf("for n in nums:\n    print(n * 2)"),
                    xp = 30,
                    lessonId = "L26"
                )
            )
        ),
        CurriculumLevel(
            level = 5,
            title = "Functions",
            topic = "functions",
            description = "Defining functions, parameters, return values, defaults, scope, and lambdas.",
            difficultyTier = "Intermediate",
            lessons = listOf(
                lesson("L27", "27. Defining Functions", "Functions bundle reusable code using def.", "Eliminates duplicate code and organizes logic.", "def name():\n    ...", "def greet():\n    print(\"Hi!\")\n\ngreet()", "Hi!", "Defining a function doesn't run it until you call greet().", "Forgetting parentheses () when calling a function.", "Define say_hi() and call it.", "Which keyword defines a function?", listOf("func", "def", "fn"), 1),
                lesson("L28", "28. Parameters", "Parameters let you pass data into a function.", "Makes one function work for many inputs.", "def greet(name):", "def greet(name):\n    print(f\"Hello, {name}\")\n\ngreet(\"PyMentor\")", "Hello, PyMentor", "name receives \"PyMentor\" when called.", "Passing the wrong number of arguments raises TypeError.", "Write a function double(n) that prints n * 2.", "What are inputs defined in def f(x): called?", listOf("Parameters", "Returns", "Modules"), 0),
                lesson("L29", "29. Return Values", "return sends a computed value back to the caller.", "Lets functions feed results into other expressions.", "def add(a, b):\n    return a + b", "def square(n):\n    return n * n\n\nres = square(5)\nprint(res)", "25", "square(5) evaluates to 25 and is stored in res.", "Using print() instead of return when the caller needs the value.", "Write add(a, b) that returns a + b.", "What does a function return if there is no return statement?", listOf("0", "None", "False"), 1),
                lesson("L30", "30. Default Parameters", "Parameters can have default values used when omitted.", "Makes APIs ergonomic while staying flexible.", "def greet(name=\"Guest\"):", "def power(base, exp=2):\n    return base ** exp\n\nprint(power(3), power(3, 3))", "9 27", "power(3) uses exp=2; power(3, 3) overrides it.", "Putting a default parameter before a non-default one causes SyntaxError.", "Write greet(name=\"User\") and call greet().", "Where must default parameters appear?", listOf("Before non-defaults", "After non-defaults", "Anywhere"), 1),
                lesson("L31", "31. Variable Scope", "Variables created inside a function are local to that function.", "Prevents accidental name collisions across your app.", "local vs global", "x = 10\ndef show():\n    x = 5\n    print(x)\nshow()\nprint(x)", "5\n10", "The inner x = 5 does not overwrite the outer x = 10.", "Expecting a local variable to exist outside its function.", "Verify local vs global variable values.", "Where is a variable defined inside def f(): accessible?", listOf("Inside f() only", "Everywhere", "Only in other files"), 0),
                lesson("L32", "32. Lambda Basics", "lambda creates small one-line anonymous functions.", "Handy for sorting keys or quick transforms.", "lambda args: expr", "square = lambda n: n * n\nprint(square(6))", "36", "lambda n: n * n takes n and returns n * n.", "Using statements like return inside a lambda (only expressions allowed).", "Write a lambda that adds 10 to x.", "Can a lambda contain multiple statements?", listOf("Yes", "No, single expression", "Only with def"), 1)
            ),
            tasks = listOf(
                TaskChallenge(
                    id = "TASK 027",
                    title = "Define & Call Function",
                    topic = "functions",
                    difficulty = "Easy",
                    instructions = "Define `def say_hi():` that prints `Hi!`, then call `say_hi()`.",
                    starterCode = "# Define say_hi() and call it\n",
                    expectedOutput = "Hi!",
                    hints = listOf("def say_hi():\n    print(\"Hi!\")\nsay_hi()"),
                    xp = 25,
                    lessonId = "L27"
                ),
                TaskChallenge(
                    id = "TASK 028",
                    title = "Function Parameter Double",
                    topic = "functions",
                    difficulty = "Easy",
                    instructions = "Define `def double(n):` that prints `n * 2`, and call `double(7)` (`14`).",
                    starterCode = "# Define double(n) and call double(7)\n",
                    expectedOutput = "14",
                    hints = listOf("def double(n):\n    print(n * 2)\ndouble(7)"),
                    xp = 30,
                    lessonId = "L28"
                ),
                TaskChallenge(
                    id = "TASK 029",
                    title = "Square Function",
                    topic = "functions",
                    difficulty = "Medium",
                    instructions = "Define `def square(n):` returning `n * n`, then print `square(6)` (`36`).",
                    starterCode = "# Define square(n) and print square(6)\n",
                    expectedOutput = "36",
                    hints = listOf("def square(n):\n    return n * n\nprint(square(6))"),
                    xp = 35,
                    lessonId = "L29"
                ),
                TaskChallenge(
                    id = "TASK 030",
                    title = "Default Greeting",
                    topic = "functions",
                    difficulty = "Medium",
                    instructions = "Define `def greet(name=\"PyMentor\"):` returning `f\"Hi, {name}\"`, and print `greet()`.",
                    starterCode = "# Define greet with default parameter\n",
                    expectedOutput = "Hi, PyMentor",
                    hints = listOf("def greet(name=\"PyMentor\"):\n    return f\"Hi, {name}\"\nprint(greet())"),
                    xp = 35,
                    lessonId = "L30"
                ),
                TaskChallenge(
                    id = "TASK 031",
                    title = "Local vs Global Scope",
                    topic = "functions",
                    difficulty = "Medium",
                    instructions = "Keep `x = 10` outside, define `show()` with local `x = 5` printing `5`, call `show()`, then print outer `x` (`10`).",
                    starterCode = "x = 10\n# Define show() and print local then global x\n",
                    expectedOutput = "5\n10",
                    hints = listOf("def show():\n    x = 5\n    print(x)\nshow()\nprint(x)"),
                    xp = 35,
                    lessonId = "L31"
                ),
                TaskChallenge(
                    id = "TASK 032",
                    title = "Lambda Add Ten",
                    topic = "functions",
                    difficulty = "Medium",
                    instructions = "Create `add_ten = lambda x: x + 10` and print `add_ten(5)` (`15`).",
                    starterCode = "# Define add_ten lambda and print add_ten(5)\n",
                    expectedOutput = "15",
                    hints = listOf("add_ten = lambda x: x + 10\nprint(add_ten(5))"),
                    xp = 35,
                    lessonId = "L32"
                )
            )
        ),
        CurriculumLevel(
            level = 6,
            title = "Advanced Beginner",
            topic = "oop_and_io",
            description = "Exception handling, file handling, modules, classes, and basic OOP.",
            difficultyTier = "Advanced",
            lessons = listOf(
                lesson("L33", "33. Exception Handling", "try / except catches runtime errors gracefully without crashing.", "Keeps apps resilient when inputs or files fail.", "try:\n    ...\nexcept ValueError:\n    ...", "try:\n    n = int(\"abc\")\nexcept ValueError:\n    print(\"Invalid number\")", "Invalid number", "int(\"abc\") raises ValueError, which except catches cleanly.", "Using bare except: hides unexpected bugs; catch specific errors.", "Catch ZeroDivisionError for 10 / 0.", "Which block runs when no error occurs?", listOf("except", "try", "finally only"), 1),
                lesson("L34", "34. File Handling", "Use with open(path, mode) to read and write files safely.", "Automatically closes the file even if an error happens.", "with open(\"a.txt\", \"w\") as f:\n    f.write(\"hi\")", "with open(\"note.txt\", \"w\") as f:\n    f.write(\"PyMentor\")\nwith open(\"note.txt\", \"r\") as f:\n    print(f.read())", "PyMentor", "with ensures the file handle is closed cleanly.", "Forgetting 'r' vs 'w' ('w' overwrites existing content).", "Write and read back a short text file.", "Why use 'with open(...)'?", listOf("Faster CPU", "Auto-closes file", "Encrypts text"), 1),
                lesson("L35", "35. Modules", "import brings functions and classes from standard or local modules.", "Lets you reuse math, random, json, and datetime.", "import math", "import math\nprint(int(math.sqrt(49)))", "7", "math.sqrt(49) computes the square root using the stdlib.", "Naming your own file math.py shadows the standard library!", "Import math and print math.pi.", "Which keyword loads a Python module?", listOf("include", "import", "require"), 1),
                lesson("L36", "36. Classes & Objects", "A class is a blueprint; an object is an instance created from it.", "Models real-world entities cleanly.", "class Dog:\n    def __init__(self, name):", "class User:\n    def __init__(self, name):\n        self.name = name\n\nu = User(\"Altaf\")\nprint(u.name)", "Altaf", "__init__ runs when User(\"Altaf\") is created; self refers to the instance.", "Forgetting self as the first parameter of methods.", "Create a Book class with a title attribute.", "What is __init__ in a Python class?", listOf("Destructor", "Constructor/initializer", "Loop"), 1),
                lesson("L37", "37. Basic OOP", "Classes combine state (attributes) and behavior (methods).", "Scales cleanly as projects grow.", "class Counter:\n    def inc(self):", "class Counter:\n    def __init__(self):\n        self.count = 0\n    def inc(self):\n        self.count += 1\n\nc = Counter()\nc.inc()\nprint(c.count)", "1", "c.inc() updates c.count from 0 to 1.", "Mutating class-level mutable attributes shared across instances.", "Add a reset() method to Counter.", "What does self represent inside a method?", listOf("The class only", "The current instance", "Global scope"), 1)
            ),
            tasks = listOf(
                TaskChallenge(
                    id = "TASK 033",
                    title = "Safe Division",
                    topic = "oop_and_io",
                    difficulty = "Hard",
                    instructions = "Use `try` / `except ZeroDivisionError` around `10 / 0` and print `Cannot divide by zero`.",
                    starterCode = "# Handle ZeroDivisionError below\n",
                    expectedOutput = "Cannot divide by zero",
                    hints = listOf("try:\n    x = 10 / 0\nexcept ZeroDivisionError:\n    print(\"Cannot divide by zero\")"),
                    xp = 50,
                    lessonId = "L33"
                ),
                TaskChallenge(
                    id = "TASK 034",
                    title = "File Write & Read",
                    topic = "oop_and_io",
                    difficulty = "Hard",
                    instructions = "Write `PyMentor` to `note.txt` using `with open(...)`, read it back, and print its content.",
                    starterCode = "# Write and read note.txt\n",
                    expectedOutput = "PyMentor",
                    hints = listOf("with open(\"note.txt\", \"w\") as f:\n    f.write(\"PyMentor\")\nwith open(\"note.txt\", \"r\") as f:\n    print(f.read())"),
                    xp = 50,
                    lessonId = "L34"
                ),
                TaskChallenge(
                    id = "TASK 035",
                    title = "Math Module Sqrt",
                    topic = "oop_and_io",
                    difficulty = "Medium",
                    instructions = "Import `math` and print `int(math.sqrt(64))` (`8`).",
                    starterCode = "# Import math and print int(math.sqrt(64))\n",
                    expectedOutput = "8",
                    hints = listOf("import math\nprint(int(math.sqrt(64)))"),
                    xp = 40,
                    lessonId = "L35"
                ),
                TaskChallenge(
                    id = "TASK 036",
                    title = "Book Class Attribute",
                    topic = "oop_and_io",
                    difficulty = "Hard",
                    instructions = "Define `class Book:` with `__init__(self, title)`, instantiate `Book(\"Python\")`, and print its `title`.",
                    starterCode = "# Define Book class and print title\n",
                    expectedOutput = "Python",
                    hints = listOf("class Book:\n    def __init__(self, title):\n        self.title = title\nprint(Book(\"Python\").title)"),
                    xp = 50,
                    lessonId = "L36"
                ),
                TaskChallenge(
                    id = "TASK 037",
                    title = "Counter Class Method",
                    topic = "oop_and_io",
                    difficulty = "Hard",
                    instructions = "Define `Counter` starting at `count = 0` with `inc()` incrementing by `1`. Call `inc()` twice and print `count` (`2`).",
                    starterCode = "# Define Counter class, call inc() twice, print count\n",
                    expectedOutput = "2",
                    hints = listOf("c = Counter()\nc.inc()\nc.inc()\nprint(c.count)"),
                    xp = 60,
                    lessonId = "L37"
                )
            )
        )
    )

    val allLessons: List<Lesson> = levels.flatMap { it.lessons }
    val allTasks: List<TaskChallenge> = levels.flatMap { it.tasks }
}
