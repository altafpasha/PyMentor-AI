import io
import os
import sys
import traceback


def run_code(code: str, workspace_dir: str):
    """Execute user Python code inside the sandboxed workspace directory."""
    if workspace_dir and os.path.isdir(workspace_dir):
        os.chdir(workspace_dir)

    stdout_buf = io.StringIO()
    stderr_buf = io.StringIO()
    old_stdout, old_stderr = sys.stdout, sys.stderr
    sys.stdout, sys.stderr = stdout_buf, stderr_buf

    exit_code = 0
    try:
        exec_globals = {"__name__": "__main__"}
        compiled = compile(code, "main.py", "exec")
        exec(compiled, exec_globals)
    except SystemExit as se:
        exit_code = se.code if isinstance(se.code, int) else 0
    except BaseException:
        traceback.print_exc(file=stderr_buf)
        exit_code = 1
    finally:
        sys.stdout, sys.stderr = old_stdout, old_stderr

    return stdout_buf.getvalue(), stderr_buf.getvalue(), exit_code
