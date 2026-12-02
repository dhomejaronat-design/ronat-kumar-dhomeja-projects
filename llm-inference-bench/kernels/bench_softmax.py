"""Benchmark the fused Triton softmax against PyTorch eager and torch.compile.

For each attention shape it reports time, effective memory bandwidth (bytes the
op must at least read + write, divided by time), and how many GPU kernels each
version launches (counted with torch.profiler).

Usage (GPU only):
  python -m kernels.bench_softmax --out results/softmax_bench.json
"""

from __future__ import annotations

import argparse
import json

import torch
import triton.testing
from torch.profiler import ProfilerActivity, profile

from kernels.softmax import eager_softmax, fused_softmax

# (batch, heads, q_len, k_len): prefill-like square shapes plus decode-like long keys
SHAPES = [
    (4, 16, 512, 512),
    (4, 16, 1024, 1024),
    (2, 16, 2048, 2048),
    (1, 16, 4096, 4096),
    (32, 16, 16, 2048),
]


def count_kernels(fn) -> int:
    fn()  # make sure compile/autotune happened before profiling
    torch.cuda.synchronize()
    with profile(activities=[ProfilerActivity.CUDA]) as prof:
        fn()
        torch.cuda.synchronize()
    return sum(e.count for e in prof.key_averages() if e.device_type.name == "CUDA")


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--dtype", default="float16", choices=["float16", "float32"])
    ap.add_argument("--out", default="results/softmax_bench.json")
    args = ap.parse_args()
    dtype = getattr(torch, args.dtype)
    compiled = torch.compile(eager_softmax)

    rows = []
    for b, h, q, k in SHAPES:
        x = torch.randn(b, h, q, k, device="cuda", dtype=dtype)
        scale = 1 / 8.0  # 1/sqrt(head_dim) for head_dim 64
        ref = eager_softmax(x, scale)
        out = fused_softmax(x, scale)
        max_err = (out.float() - ref.float()).abs().max().item()

        variants = {
            "torch_eager": lambda x=x: eager_softmax(x, scale),
            "torch_compile": lambda x=x: compiled(x, scale),
            "triton_fused": lambda x=x: fused_softmax(x, scale),
        }
        bytes_moved = 2 * x.numel() * x.element_size()  # one read + one write at minimum
        row = {"shape": [b, h, q, k], "dtype": args.dtype, "max_abs_err_vs_eager": max_err}
        for name, fn in variants.items():
            ms = triton.testing.do_bench(fn, warmup=25, rep=100)
            row[name] = {
                "ms": ms,
                "gb_s": bytes_moved / (ms * 1e-3) / 1e9,
                "kernels": count_kernels(fn),
            }
        row["speedup_vs_eager"] = row["torch_eager"]["ms"] / row["triton_fused"]["ms"]
        print(
            f"{[b, h, q, k]}: eager {row['torch_eager']['ms']:.3f} ms "
            f"({row['torch_eager']['kernels']} kernels), compile {row['torch_compile']['ms']:.3f} ms, "
            f"triton {row['triton_fused']['ms']:.3f} ms ({row['triton_fused']['gb_s']:.0f} GB/s), "
            f"{row['speedup_vs_eager']:.2f}x vs eager, max err {max_err:.1e}",
            flush=True,
        )
        rows.append(row)
        del x, ref, out, variants
        torch.cuda.empty_cache()

    gpu = torch.cuda.get_device_name()
    with open(args.out, "w") as f:
        json.dump({"gpu": gpu, "torch": torch.__version__, "triton": triton.__version__, "rows": rows}, f, indent=2)
    print(f"Saved {args.out}")


if __name__ == "__main__":
    main()
