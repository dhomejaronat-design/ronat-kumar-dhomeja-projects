"""Start vLLM with different engine settings and load-test each one.

Each config changes exactly one thing from the baseline, so any difference in
the numbers comes from that one setting:

  baseline         CUDA graphs on, prefix caching on, no speculative decoding
  no_cuda_graphs   --enforce-eager: every decode step launches its kernels one by one
  no_prefix_cache  the shared system prompt is re-computed for every request
  spec_ngram       n-gram (prompt lookup) speculative decoding, 4 draft tokens

Usage (on a GPU machine with vLLM installed):
  python -m bench.sweep --model Qwen/Qwen2.5-1.5B-Instruct --out-dir results
"""

from __future__ import annotations

import argparse
import asyncio
import json
import os
import re
import signal
import subprocess
import sys
import time
from pathlib import Path

import httpx

from bench.load_test import run_load, summarize, warmup
from bench.prompts import WORKLOADS

SPEC_NGRAM = {
    "method": "ngram",
    "num_speculative_tokens": 4,
    "prompt_lookup_min": 2,
    "prompt_lookup_max": 4,
}

CONFIGS: dict[str, list[str]] = {
    "baseline": ["--enable-prefix-caching"],
    "no_cuda_graphs": ["--enable-prefix-caching", "--enforce-eager"],
    "no_prefix_cache": ["--no-enable-prefix-caching"],
    "spec_ngram": ["--enable-prefix-caching", "--speculative-config", json.dumps(SPEC_NGRAM)],
}

# Which workloads and concurrency levels each config is tested on.
PLAN: dict[str, dict[str, list[int]]] = {
    "baseline": {"chat": [1, 8, 32], "code_edit": [1, 8]},
    "no_cuda_graphs": {"chat": [1, 8, 32]},
    "no_prefix_cache": {"chat": [1, 8, 32]},
    "spec_ngram": {"code_edit": [1, 8], "chat": [1]},
}

SPEC_METRICS = (
    "vllm:spec_decode_num_accepted_tokens_total",
    "vllm:spec_decode_num_draft_tokens_total",
    "vllm:prefix_cache_hits_total",
    "vllm:prefix_cache_queries_total",
)


def read_metrics(url: str) -> dict[str, float]:
    """Sum selected Prometheus counters from vLLM's /metrics endpoint."""
    try:
        text = httpx.get(f"{url}/metrics", timeout=10).text
    except httpx.HTTPError:
        return {}
    out: dict[str, float] = {}
    for line in text.splitlines():
        if line.startswith("#"):
            continue
        m = re.match(r"^([a-zA-Z_:]+)(\{[^}]*\})?\s+([0-9.eE+-]+)$", line)
        if m and m.group(1) in SPEC_METRICS:
            out[m.group(1)] = out.get(m.group(1), 0.0) + float(m.group(3))
    return out


def wait_ready(url: str, proc: subprocess.Popen, timeout_s: float = 900) -> None:
    t0 = time.time()
    while time.time() - t0 < timeout_s:
        if proc.poll() is not None:
            raise RuntimeError(f"vLLM exited early with code {proc.returncode}; see server log")
        try:
            if httpx.get(f"{url}/health", timeout=5).status_code == 200:
                return
        except httpx.HTTPError:
            pass
        time.sleep(5)
    raise TimeoutError("vLLM did not become ready in time")


def start_server(model: str, extra: list[str], port: int, log_path: Path, args) -> subprocess.Popen:
    cmd = [
        "vllm", "serve", model,
        "--port", str(port),
        "--dtype", args.dtype,
        "--max-model-len", str(args.max_model_len),
        "--gpu-memory-utilization", str(args.gpu_mem),
        "--seed", "0",
        *extra,
    ]
    log = open(log_path, "w")
    log.write(" ".join(cmd) + "\n\n")
    log.flush()
    # New process group so we can stop vLLM and all its worker processes together.
    return subprocess.Popen(cmd, stdout=log, stderr=subprocess.STDOUT, start_new_session=True)


def stop_server(proc: subprocess.Popen) -> None:
    if proc.poll() is None:
        os.killpg(proc.pid, signal.SIGTERM)
        try:
            proc.wait(timeout=60)
        except subprocess.TimeoutExpired:
            os.killpg(proc.pid, signal.SIGKILL)
            proc.wait()
    time.sleep(10)  # let the GPU memory be released before the next server starts


def environment() -> dict:
    env = {"python": sys.version.split()[0]}
    try:
        import vllm  # noqa: PLC0415

        env["vllm"] = vllm.__version__
    except Exception as e:  # noqa: BLE001
        env["vllm"] = f"not importable: {e}"
    try:
        env["gpu"] = subprocess.run(
            ["nvidia-smi", "--query-gpu=name,memory.total,driver_version", "--format=csv,noheader"],
            capture_output=True, text=True, check=True,
        ).stdout.strip()
    except Exception:  # noqa: BLE001
        env["gpu"] = "unknown"
    return env


def run_config(name: str, args, out_dir: Path) -> list[dict]:
    url = f"http://localhost:{args.port}"
    proc = start_server(args.model, CONFIGS[name], args.port, out_dir / f"server_{name}.log", args)
    rows = []
    try:
        wait_ready(url, proc)
        asyncio.run(warmup(url, args.model))
        for workload, levels in PLAN[name].items():
            build, max_tokens, ignore_eos = WORKLOADS[workload]
            for c in levels:
                n = max(args.min_prompts, c * args.prompts_per_slot)
                before = read_metrics(url)
                results, wall = asyncio.run(
                    run_load(url, args.model, build(n), max_tokens, ignore_eos, c)
                )
                after = read_metrics(url)
                s = summarize(results, wall)
                delta = {k: after.get(k, 0.0) - before.get(k, 0.0) for k in after}
                drafted = delta.get("vllm:spec_decode_num_draft_tokens_total", 0.0)
                if drafted:
                    s["spec_acceptance_rate"] = (
                        delta.get("vllm:spec_decode_num_accepted_tokens_total", 0.0) / drafted
                    )
                queries = delta.get("vllm:prefix_cache_queries_total", 0.0)
                if queries:
                    s["prefix_cache_hit_rate"] = delta.get("vllm:prefix_cache_hits_total", 0.0) / queries
                s.update(config=name, workload=workload, concurrency=c)
                rows.append(s)
                print(
                    f"[{name}] {workload} c={c}: {s['output_throughput_tok_s']:.0f} tok/s, "
                    f"TTFT p50 {s['ttft_ms']['p50']:.0f} ms, TPOT p50 {s['tpot_ms']['p50']:.1f} ms, "
                    f"failed {s['failed']}",
                    flush=True,
                )
    finally:
        stop_server(proc)
    return rows


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--model", default="Qwen/Qwen2.5-1.5B-Instruct")
    ap.add_argument("--configs", nargs="+", default=list(CONFIGS), choices=list(CONFIGS))
    ap.add_argument("--out-dir", default="results")
    ap.add_argument("--port", type=int, default=8000)
    ap.add_argument("--dtype", default="half", help="half for T4 (no bfloat16 support)")
    ap.add_argument("--max-model-len", type=int, default=4096)
    ap.add_argument("--gpu-mem", type=float, default=0.85)
    ap.add_argument("--prompts-per-slot", type=int, default=4, help="requests per concurrency slot")
    ap.add_argument("--min-prompts", type=int, default=16)
    args = ap.parse_args()

    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)
    all_rows: list[dict] = []
    for name in args.configs:
        try:
            all_rows += run_config(name, args, out_dir)
        except Exception as e:  # noqa: BLE001  keep going so one bad config doesn't lose the rest
            print(f"[{name}] FAILED: {e}", flush=True)
            all_rows.append({"config": name, "error": str(e)})
        # Save after every config so a Colab disconnect keeps finished results.
        (out_dir / "vllm_sweep.json").write_text(
            json.dumps({"env": environment(), "model": args.model, "rows": all_rows}, indent=2)
        )
    print(f"Saved {out_dir / 'vllm_sweep.json'}")


if __name__ == "__main__":
    main()
