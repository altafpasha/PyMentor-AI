# Security Policy

## Supported Versions

Security fixes are applied to the latest release on the `main` branch (`v1.2.x`).

| Version | Supported |
| :--- | :--- |
| `1.2.x` | Yes |
| `< 1.2.0` | No (please upgrade to the latest release) |

## Reporting a Vulnerability

**Please do not report security vulnerabilities in public GitHub Issues or Pull Requests.**

To report a security issue privately:

1. Use **GitHub Private Vulnerability Reporting** via the **Security** tab at [https://github.com/altafpasha/PyMentor-AI/security/advisories/new](https://github.com/altafpasha/PyMentor-AI/security/advisories/new).
2. Include as much detail as possible:
   - Affected component or module (e.g., `:ai:voice`, `:ai:modelmanager`, `:python:sandbox`, `:app`)
   - Steps to reproduce or proof-of-concept
   - Potential impact and suggested remediation, if any

### What to Expect

- We aim to acknowledge new reports within **72 hours**.
- Confirmed vulnerabilities will be patched on a private branch and released with appropriate credit (if desired) once a fix is available.

## Security Scope Highlights

- **Model & Voice Downloads**: SHA-256 checksum verification, GGUF magic header checks, and zip/tar path-traversal protection (`canonicalFile` boundary enforcement).
- **Python Execution**: Sandboxed local execution in app-private storage (`:python:sandbox`).
- **Offline Privacy**: No user code, voice audio, or personal data is transmitted to external servers.
