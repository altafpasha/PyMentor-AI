import builtins
import io
import os
import sys
import traceback

MAX_OUTPUT_CHARS = 262144


class _ExecutionCancelled(BaseException):
    pass


class _ExecutionTimeout(BaseException):
    pass


class _OutputLimitExceeded(RuntimeError):
    pass


class _StreamingWriter:
    def __init__(self, emit_fn, bridge):
        self._emit = emit_fn
        self._bridge = bridge
        self._written = 0

    def write(self, s):
        if self._bridge.isCancelled():
            raise _ExecutionCancelled("Execution stopped by user.")
        if self._bridge.isTimedOut():
            raise _ExecutionTimeout("Execution timed out.")
        if not s:
            return 0
        text = str(s)
        if self._written + len(text) > MAX_OUTPUT_CHARS:
            remaining = MAX_OUTPUT_CHARS - self._written
            if remaining > 0:
                self._emit(text[:remaining])
                self._written += remaining
            raise _OutputLimitExceeded("Output limit exceeded (256 KB).")
        self._written += len(text)
        self._emit(text)
        return len(text)

    def flush(self):
        pass

    def isatty(self):
        return False


class _InteractiveStdin:
    def __init__(self, bridge):
        self._bridge = bridge
        self._eof = False

    def readline(self, size=-1):
        if self._eof:
            return ""
        if self._bridge.isCancelled():
            raise _ExecutionCancelled("Execution stopped by user.")
        if self._bridge.isTimedOut():
            raise _ExecutionTimeout("Execution timed out.")
        line = self._bridge.requestInput("")
        if self._bridge.isCancelled():
            raise _ExecutionCancelled("Execution stopped by user.")
        if self._bridge.isTimedOut():
            raise _ExecutionTimeout("Execution timed out.")
        if line is None:
            self._eof = True
            return ""
        result = str(line) + "\n"
        if size is not None and size >= 0:
            return result[:size]
        return result

    def read(self, size=-1):
        if size is None or size < 0:
            chunks = []
            while True:
                line = self.readline()
                if not line:
                    break
                chunks.append(line)
            return "".join(chunks)
        return self.readline(size)

    def __iter__(self):
        return self

    def __next__(self):
        line = self.readline()
        if not line:
            raise StopIteration
        return line

    def isatty(self):
        return True


def run_code_interactive(code: str, workspace_dir: str, bridge):
    """Execute user Python code with real-time streaming stdout/stderr and interactive stdin."""
    if workspace_dir and os.path.isdir(workspace_dir):
        os.chdir(workspace_dir)

    old_stdin, old_stdout, old_stderr = sys.stdin, sys.stdout, sys.stderr
    old_trace = sys.gettrace()

    stream_out = _StreamingWriter(bridge.onStdout, bridge)
    stream_err = _StreamingWriter(bridge.onStderr, bridge)
    interactive_stdin = _InteractiveStdin(bridge)

    sys.stdout = stream_out
    sys.stderr = stream_err
    sys.stdin = interactive_stdin

    def _interactive_input(prompt=""):
        if prompt is not None and str(prompt) != "":
            stream_out.write(str(prompt))
        if bridge.isCancelled():
            raise _ExecutionCancelled("Execution stopped by user.")
        if bridge.isTimedOut():
            raise _ExecutionTimeout("Execution timed out.")
        line = bridge.requestInput("" if prompt is None else str(prompt))
        if bridge.isCancelled():
            raise _ExecutionCancelled("Execution stopped by user.")
        if bridge.isTimedOut():
            raise _ExecutionTimeout("Execution timed out.")
        if line is None:
            raise EOFError("EOF when reading a line")
        return str(line)

    trace_counter = 0

    def _trace(frame, event, arg):
        nonlocal trace_counter
        trace_counter += 1
        if (trace_counter & 63) == 0:
            if bridge.isCancelled():
                raise _ExecutionCancelled("Execution stopped by user.")
            if bridge.isTimedOut():
                raise _ExecutionTimeout("Execution timed out.")
        return _trace

    safe_builtins = dict(builtins.__dict__)
    safe_builtins["input"] = _interactive_input
    exec_globals = {
        "__name__": "__main__",
        "__builtins__": safe_builtins,
    }

    exit_code = 0
    try:
        compiled = compile(code, "main.py", "exec")
        sys.settrace(_trace)
        exec(compiled, exec_globals)
    except (_ExecutionCancelled, _ExecutionTimeout):
        exit_code = 130
    except SystemExit as se:
        exit_code = se.code if isinstance(se.code, int) else 0
    except BaseException:
        traceback.print_exc(file=stream_err)
        exit_code = 1
    finally:
        sys.settrace(old_trace)
        sys.stdin = old_stdin
        sys.stdout = old_stdout
        sys.stderr = old_stderr

    return exit_code


def run_code(code: str, workspace_dir: str):
    """Legacy non-interactive execution helper."""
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
