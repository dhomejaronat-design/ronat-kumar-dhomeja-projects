"""Turn the JSON results into results/SUMMARY.md and a few charts.

Usage:
  python -m bench.report --results results
"""

from __future__ import annotations

import argparse
import json
from pathlib import Path

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt  # noqa: E402


def _load(path: Path):
    return json.loads(path.read_text()) if path.exists() else None


def _get(rows, config, workload, c):
    for r in rows:
        if r.get("config") == config and r.get("workload") == workload and r.get("concurrency") == c:
            return r
    return None


def _pct(new: float, old: float) -> str:
    return f"{(new / old - 1) * 100:+.0f}%" if old else "n/a"


def vllm_section(sweep: dict, out: Path) -> list[str]:
    rows = [r for r in sweep["rows"] if "error" not in r]
    lines = [
        "## vLLM engine settings",
        "",
        f"Model `{sweep['model']}` on {sweep['env'].get('gpu')} with vLLM {sweep['env'].get('vllm')}.",
        "",
        "| Config | Workload | Concurrency | Output tok/s | TTFT p50 (ms) | TTFT p95 (ms) | TPOT p50 (ms) | E2E p95 (ms) | Failed | Extra |",
        "|---|---|---:|---:|---:|---:|---:|---:|---:|---|",
    ]
    for r in rows:
        extra = []
        if "spec_acceptance_rate" in r:
            extra.append(f"spec acceptance {r['spec_acceptance_rate']:.0%}")
        if "prefix_cache_hit_rate" in r:
            extra.append(f"prefix hit {r['prefix_cache_hit_rate']:.0%}")
        lines.append(
            f"| {r['config']} | {r['workload']} | {r['concurrency']} | {r['output_throughput_tok_s']:.0f} | "
            f"{r['ttft_ms']['p50']:.0f} | {r['ttft_ms']['p95']:.0f} | {r['tpot_ms']['p50']:.1f} | "
            f"{r['e2e_ms']['p95']:.0f} | {r['failed']} | {', '.join(extra)} |"
        )
    for r in sweep["rows"]:
        if "error" in r:
            lines.append(f"\n**{r['config']} failed:** {r['error']}")

    # Headline comparisons against the baseline, one per setting.
    lines += ["", "### What each setting changed (vs baseline)", ""]
    checks = [
        ("no_cuda_graphs", "chat", 1, "tpot_ms", "Turning CUDA graphs OFF changes decode time per token (TPOT p50) by"),
        ("no_prefix_cache", "chat", 8, "ttft_ms", "Turning prefix caching OFF changes time to first token (TTFT p50) by"),
        ("spec_ngram", "code_edit", 1, "tpot_ms", "N-gram speculative decoding changes TPOT p50 on code edits by"),
        ("spec_ngram", "code_edit", 8, "output_throughput_tok_s", "N-gram speculative decoding changes throughput at concurrency 8 by"),
    ]
    for cfg, wl, c, metric, text in checks:
        base, other = _get(rows, "baseline", wl, c), _get(rows, cfg, wl, c)
        if not (base and other):
            continue
        b = base[metric]["p50"] if isinstance(base[metric], dict) else base[metric]
        o = other[metric]["p50"] if isinstance(other[metric], dict) else other[metric]
        lines.append(f"- {text} **{_pct(o, b)}** ({b:.1f} -> {o:.1f}).")

    # Chart: throughput vs concurrency on the chat workload.
    fig, ax = plt.subplots(1, 2, figsize=(10, 3.8))
    for cfg in ["baseline", "no_cuda_graphs", "no_prefix_cache"]:
        pts = sorted((r["concurrency"], r) for r in rows if r["config"] == cfg and r["workload"] == "chat")
        if pts:
            ax[0].plot([c for c, _ in pts], [r["output_throughput_tok_s"] for _, r in pts], marker="o", label=cfg)
            ax[1].plot([c for c, _ in pts], [r["ttft_ms"]["p50"] for _, r in pts], marker="o", label=cfg)
    ax[0].set(title="Chat: output throughput", xlabel="concurrent requests", ylabel="tokens/s")
    ax[1].set(title="Chat: time to first token (p50)", xlabel="concurrent requests", ylabel="ms")
    for a in ax:
        a.set_xscale("log", base=2)
        a.grid(alpha=0.3)
        a.legend()
    fig.tight_layout()
    fig.savefig(out / "chat_sweep.png", dpi=150)
    lines += ["", "![chat sweep](chat_sweep.png)"]
    return lines


def hf_section(hf: dict, sweep: dict | None) -> list[str]:
    lines = ["", "## vLLM vs plain Hugging Face generate()", "", "| Engine | Batch / concurrency | Output tok/s |", "|---|---:|---:|"]
    for r in hf["rows"]:
        lines.append(f"| HF generate | {r['batch_size']} | {r['output_throughput_tok_s']:.0f} |")
        if sweep:
            v = _get(sweep["rows"], "baseline", "chat", r["batch_size"])
            if v:
                lines.append(
                    f"| vLLM | {r['batch_size']} | {v['output_throughput_tok_s']:.0f} "
                    f"(**{v['output_throughput_tok_s'] / r['output_throughput_tok_s']:.1f}x**) |"
                )
    return lines


def softmax_section(sm: dict, out: Path) -> list[str]:
    lines = [
        "",
        f"## Fused softmax kernel (Triton) on {sm['gpu']}",
        "",
        "| Shape [B, H, Q, K] | Eager ms (kernels) | torch.compile ms | Triton ms (kernels) | Triton GB/s | Speedup vs eager | Max error |",
        "|---|---:|---:|---:|---:|---:|---:|",
    ]
    for r in sm["rows"]:
        lines.append(
            f"| {r['shape']} | {r['torch_eager']['ms']:.3f} ({r['torch_eager']['kernels']}) | "
            f"{r['torch_compile']['ms']:.3f} | {r['triton_fused']['ms']:.3f} ({r['triton_fused']['kernels']}) | "
            f"{r['triton_fused']['gb_s']:.0f} | {r['speedup_vs_eager']:.2f}x | {r['max_abs_err_vs_eager']:.1e} |"
        )
    fig, ax = plt.subplots(figsize=(7, 3.5))
    labels = ["x".join(map(str, r["shape"])) for r in sm["rows"]]
    xs = range(len(labels))
    for i, name in enumerate(["torch_eager", "torch_compile", "triton_fused"]):
        ax.bar([x + (i - 1) * 0.27 for x in xs], [r[name]["gb_s"] for r in sm["rows"]], width=0.27, label=name)
    ax.set_xticks(list(xs), labels, rotation=20, fontsize=8)
    ax.set(ylabel="effective GB/s (higher is better)", title="Scale + causal mask + softmax")
    ax.legend()
    ax.grid(axis="y", alpha=0.3)
    fig.tight_layout()
    fig.savefig(out / "softmax_bandwidth.png", dpi=150)
    lines += ["", "![softmax bandwidth](softmax_bandwidth.png)"]
    return lines


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--results", default="results")
    args = ap.parse_args()
    out = Path(args.results)
    sweep = _load(out / "vllm_sweep.json")
    hf = _load(out / "hf_baseline.json")
    sm = _load(out / "softmax_bench.json")

    lines = ["# Results", ""]
    if sweep:
        lines += vllm_section(sweep, out)
    if hf:
        lines += hf_section(hf, sweep)
    if sm:
        lines += softmax_section(sm, out)
    (out / "SUMMARY.md").write_text("\n".join(lines) + "\n")
    print("\n".join(lines))


if __name__ == "__main__":
    main()
