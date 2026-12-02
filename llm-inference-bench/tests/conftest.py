import os
import sys
from pathlib import Path

# Run Triton kernels on the CPU with Triton's interpreter, so the tests need no GPU.
# Must be set before triton is imported anywhere.
os.environ.setdefault("TRITON_INTERPRET", "1")
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
