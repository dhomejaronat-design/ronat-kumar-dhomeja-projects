"""Plain Hugging Face `generate()` baseline for the same chat workload.

This is what serving looks like without an inference engine: static batches,
no paged KV cache, no continuous batching and no CUDA graphs. Compare its
tokens/sec with vLLM's at the same batch size / concurrency.

Usage:
  python -m bench.hf_baseline --model Qwen/Qwen2.5-1.5B-Instruct --out results/hf_baseline.json
"""

from __future__ import annotations

import argparse
import json
import time

import torch
from transformers import AutoModelForCausalLM, AutoTokenizer

from bench.prompts import WORKLOADS


@torch.inference_mode()
def run(model_id: str, batch_sizes: list[int], num_prompts: int) -> list[dict]:
    tok = AutoTokenizer.from_pretrained(model_id)
    tok.padding_side = "left"  # decoder-only models must be left-padded for batching
    if tok.pad_token is None:
        tok.pad_token = tok.eos_token
    model = AutoModelForCausalLM.from_pretrained(model_id, torch_dtype=torch.float16).cuda().eval()

    build, max_tokens, _ = WORKLOADS["chat"]
    prompts = build(num_prompts)
    rows = []
    for bs in batch_sizes:
        # warm-up
        x = tok(prompts[:bs], return_tensors="pt", padding=True).to("cuda")
        model.generate(**x, max_new_tokens=8, min_new_tokens=8, do_sample=False, pad_token_id=tok.pad_token_id)
        torch.cuda.synchronize()

        out_tokens = 0
        t0 = time.perf_counter()
        for i in range(0, num_prompts, bs):
            x = tok(prompts[i : i + bs], return_tensors="pt", padding=True).to("cuda")
            y = model.generate(
                **x,
                max_new_tokens=max_tokens,
                min_new_tokens=max_tokens,  # fixed length, same as vLLM's ignore_eos
                do_sample=False,
                pad_token_id=tok.pad_token_id,
            )
            out_tokens += (y.shape[1] - x["input_ids"].shape[1]) * y.shape[0]
        torch.cuda.synchronize()
        wall = time.perf_counter() - t0
        row = {
            "engine": "hf_generate",
            "batch_size": bs,
            "requests": num_prompts,
            "wall_s": wall,
            "output_throughput_tok_s": out_tokens / wall,
            "peak_mem_gb": torch.cuda.max_memory_allocated() / 1e9,
        }
        print(f"HF generate bs={bs}: {row['output_throughput_tok_s']:.0f} tok/s", flush=True)
        rows.append(row)
    return rows


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--model", default="Qwen/Qwen2.5-1.5B-Instruct")
    ap.add_argument("--batch-sizes", type=int, nargs="+", default=[1, 8])
    ap.add_argument("--num-prompts", type=int, default=32)
    ap.add_argument("--out", default="results/hf_baseline.json")
    args = ap.parse_args()
    rows = run(args.model, args.batch_sizes, args.num_prompts)
    with open(args.out, "w") as f:
        json.dump({"model": args.model, "rows": rows}, f, indent=2)


if __name__ == "__main__":
    main()
